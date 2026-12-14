package com.smbbrowser.app.data.plugin

import android.content.Context
import android.net.Uri
import com.smbbrowser.app.BuildConfig
import com.smbbrowser.app.data.crypto.PluginSignatureVerifier
import com.smbbrowser.app.data.crypto.PluginVerifyResult
import com.smbbrowser.app.data.crypto.Sha256Verifier
import com.smbbrowser.app.data.crypto.Sha256VerifyResult
import com.smbbrowser.app.data.update.AppUpdateManager
import com.smbbrowser.app.data.update.UpdateMirrorRoute
import com.smbbrowser.plugin.sdk.ArchivePluginService
import com.smbbrowser.plugin.sdk.OfficePluginService
import com.smbbrowser.plugin.sdk.QingzhouPluginIds
import dalvik.system.DexClassLoader
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.BufferedInputStream
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL

data class PluginSpec(
    val id: String,
    val implClassName: String,
    val assetFileName: String,
    val title: String,
    val subtitle: String,
    val supportedFormats: String,
    val estimatedSizeLabel: String,
)

enum class PluginDownloadStatus {
    IDLE,
    FETCHING_META,
    DOWNLOADING,
    ERROR,
}

data class PluginDownloadState(
    val status: PluginDownloadStatus = PluginDownloadStatus.IDLE,
    val downloadedBytes: Long = 0L,
    val totalBytes: Long = -1L,
    val speedBytesPerSec: Long = 0L,
    val activeRouteLabel: String = "",
    val errorMessage: String? = null,
) {
    val progressFraction: Float
        get() = if (totalBytes > 0L) (downloadedBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f) else 0f
}

data class PluginItemState(
    val spec: PluginSpec,
    val installedVersion: String? = null,
    val installedSizeBytes: Long = 0L,
    val download: PluginDownloadState = PluginDownloadState(),
) {
    val isInstalled: Boolean get() = installedVersion != null
}

@Serializable
private data class PluginReleaseDto(
    @SerialName("tag_name") val tagName: String = "",
    val body: String = "",
    val assets: List<PluginAssetDto> = emptyList(),
)

@Serializable
private data class PluginAssetDto(
    val name: String = "",
    val size: Long = 0L,
    @SerialName("browser_download_url") val downloadUrl: String = "",
    val digest: String? = null,
)

private data class ResolvedPluginAsset(
    val asset: PluginAssetDto,
    val expectedSha256: String,
)

/**
 * In-process read-only .dex.jar plugin manager (zero separate APKs, zero page jumps).
 * Complies with Android 14+ dynamic code loading security rules by setting plugin files
 * strictly read-only before instantiating DexClassLoader.
 */
class PluginManager(
    private val context: Context,
    private val releaseApiUrls: List<String> = DEFAULT_RELEASE_API_URLS,
    private val routes: List<UpdateMirrorRoute> = DEFAULT_ROUTES,
    private val requireOfficialSignature: Boolean = !BuildConfig.DEBUG,
    autoInitRefresh: Boolean = true,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val json = Json { ignoreUnknownKeys = true }
    private val activeJobs = mutableMapOf<String, Job>()

    private val pluginsDir: File = File(context.filesDir, "plugins").apply { mkdirs() }
    private val dexCacheDir: File = File(context.codeCacheDir, "plugin_dex_opt").apply { mkdirs() }

    @Volatile
    private var cachedOfficeService: OfficePluginService? = null

    @Volatile
    private var cachedArchiveService: ArchivePluginService? = null

    val catalog: List<PluginSpec> = listOf(
        PluginSpec(
            id = QingzhouPluginIds.OFFICE,
            implClassName = QingzhouPluginIds.OFFICE_IMPL_CLASS,
            assetFileName = QingzhouPluginIds.OFFICE_ASSET_NAME,
            title = "Office 办公文档预览",
            subtitle = "在轻舟页内离线高还原预览 Word / Excel / PPT，支持双指缩放、表内搜索与大纲视图",
            supportedFormats = "DOCX · XLSX · PPTX · CSV · TSV",
            estimatedSizeLabel = "约 50 KB",
        ),
        PluginSpec(
            id = QingzhouPluginIds.ARCHIVE,
            implClassName = QingzhouPluginIds.ARCHIVE_IMPL_CLASS,
            assetFileName = QingzhouPluginIds.ARCHIVE_ASSET_NAME,
            title = "多格式压缩包扩展",
            subtitle = "在轻舟原压缩包界面中无缝解锁 7Z / TAR / RAR 目录浏览、单文件提取与全部解压",
            supportedFormats = "7Z · TAR · TGZ · TBZ2 · TXZ · RAR",
            estimatedSizeLabel = "约 1.3 MB",
        ),
    )

    private val _plugins = MutableStateFlow(catalog.map { PluginItemState(spec = it) })
    val plugins: StateFlow<List<PluginItemState>> = _plugins.asStateFlow()

    init {
        if (autoInitRefresh) {
            scope.launch {
                refreshInstalledStates()
            }
        }
    }

    fun specFor(pluginId: String): PluginSpec? = catalog.firstOrNull { it.id == pluginId }

    fun pluginFileFor(spec: PluginSpec): File = File(pluginsDir, spec.assetFileName)

    fun refreshInstalledStates() {
        val currentDownloads = _plugins.value.associate { it.spec.id to it.download }
        _plugins.value = buildStates(currentDownloads)
    }

    @Synchronized
    private fun recoverBackupIfNeeded(spec: PluginSpec) {
        val target = pluginFileFor(spec)
        val backup = File(pluginsDir, "${spec.assetFileName}.bak")
        if (target.isFile && target.length() > 0L) return
        if (!backup.isFile || backup.length() <= 0L) return
        val verified = PluginSignatureVerifier.verifyPluginJar(
            file = backup,
            requireSignature = requireOfficialSignature,
        )
        if (verified is PluginVerifyResult.Verified) {
            backup.setWritable(true)
            if (!backup.renameTo(target)) {
                backup.copyTo(target, overwrite = true)
                backup.delete()
            }
            target.setReadOnly()
            target.setWritable(false, false)
        }
    }

    private fun buildStates(
        currentDownloads: Map<String, PluginDownloadState>,
    ): List<PluginItemState> {
        return catalog.map { spec ->
            recoverBackupIfNeeded(spec)
            val file = pluginFileFor(spec)
            val version = if (file.isFile && file.length() > 0L) {
                probeVersion(spec, file)
            } else {
                null
            }
            PluginItemState(
                spec = spec,
                installedVersion = version,
                installedSizeBytes = if (version != null) file.length() else 0L,
                download = currentDownloads[spec.id] ?: PluginDownloadState(),
            )
        }
    }

    private fun probeVersion(spec: PluginSpec, file: File): String? {
        return when (spec.id) {
            QingzhouPluginIds.OFFICE -> loadOfficeService()?.pluginVersion
            QingzhouPluginIds.ARCHIVE -> loadArchiveService()?.pluginVersion
            else -> null
        }
    }

    @Synchronized
    fun loadOfficeService(): OfficePluginService? {
        cachedOfficeService?.let { return it }
        val spec = specFor(QingzhouPluginIds.OFFICE) ?: return null
        val file = pluginFileFor(spec)
        if (!file.isFile) return null
        val loaded = loadServiceFromDex<OfficePluginService>(file, spec.implClassName)
        cachedOfficeService = loaded
        return loaded
    }

    @Synchronized
    fun loadArchiveService(): ArchivePluginService? {
        cachedArchiveService?.let { return it }
        val spec = specFor(QingzhouPluginIds.ARCHIVE) ?: return null
        val file = pluginFileFor(spec)
        if (!file.isFile) return null
        val loaded = loadServiceFromDex<ArchivePluginService>(file, spec.implClassName)
        cachedArchiveService = loaded
        return loaded
    }

    fun isInstalled(pluginId: String): Boolean = when (pluginId) {
        QingzhouPluginIds.OFFICE -> loadOfficeService() != null
        QingzhouPluginIds.ARCHIVE -> loadArchiveService() != null
        else -> false
    }

    private inline fun <reified T> loadServiceFromDex(dexJar: File, implClassName: String): T? {
        val verified = PluginSignatureVerifier.verifyPluginJar(
            file = dexJar,
            requireSignature = requireOfficialSignature,
        )
        if (verified !is PluginVerifyResult.Verified) return null
        return runCatching {
            // Android 14+ (API 34+) strictly requires dynamically loaded DEX files to be read-only
            if (dexJar.canWrite()) {
                dexJar.setReadOnly()
                dexJar.setWritable(false, false)
            }
            val loader = DexClassLoader(
                dexJar.absolutePath,
                dexCacheDir.absolutePath,
                null,
                javaClass.classLoader,
            )
            val clazz = loader.loadClass(implClassName)
            clazz.getDeclaredConstructor().newInstance() as T
        }.getOrNull()
    }

    fun downloadAndInstallPlugin(pluginId: String) {
        val spec = specFor(pluginId) ?: return
        activeJobs[pluginId]?.cancel()
        activeJobs[pluginId] = scope.launch {
            updateDownload(pluginId) {
                PluginDownloadState(status = PluginDownloadStatus.FETCHING_META)
            }
            val resolved = fetchPluginAsset(spec).getOrElse { err ->
                updateDownload(pluginId) {
                    PluginDownloadState(
                        status = PluginDownloadStatus.ERROR,
                        errorMessage = err.localizedMessage ?: "未找到远程插件包",
                    )
                }
                return@launch
            }
            val asset = resolved.asset

            val partFile = File(pluginsDir, "${spec.assetFileName}.part")
            var lastError: Throwable? = null

            for (route in routes) {
                coroutineContext.ensureActive()
                updateDownload(pluginId) {
                    PluginDownloadState(
                        status = PluginDownloadStatus.DOWNLOADING,
                        totalBytes = asset.size,
                        activeRouteLabel = route.label,
                    )
                }
                val attempt = runCatching {
                    downloadToFile(route.wrapUrl(asset.downloadUrl), partFile, asset.size, pluginId, route.label)
                }
                if (attempt.isSuccess) {
                    val verifyErr = verifyDownloadedPlugin(partFile, resolved.expectedSha256)
                    if (verifyErr != null) {
                        partFile.delete()
                        lastError = verifyErr
                    } else {
                        val installRes = commitDexJar(spec, partFile)
                        if (installRes.isSuccess) {
                            updateDownload(pluginId) { PluginDownloadState() }
                            refreshInstalledStates()
                            return@launch
                        } else {
                            lastError = installRes.exceptionOrNull()
                        }
                    }
                } else {
                    val err = attempt.exceptionOrNull()
                    partFile.delete()
                    if (err is CancellationException) {
                        updateDownload(pluginId) { PluginDownloadState() }
                        throw err
                    }
                    lastError = err
                }
            }

            updateDownload(pluginId) {
                PluginDownloadState(
                    status = PluginDownloadStatus.ERROR,
                    errorMessage = lastError?.localizedMessage ?: "插件下载失败，请稍后重试",
                )
            }
        }
    }

    private fun verifyDownloadedPlugin(partFile: File, expectedSha256: String): Throwable? {
        if (Sha256Verifier.verifyFile(partFile, expectedSha256) !is Sha256VerifyResult.Valid) {
            return IllegalStateException("插件包 SHA-256 完整性校验失败，可能已被篡改，已拒绝加载")
        }
        val sigResult = PluginSignatureVerifier.verifyPluginJar(
            file = partFile,
            requireSignature = requireOfficialSignature,
        )
        return if (sigResult is PluginVerifyResult.Rejected) {
            IllegalStateException(sigResult.reason)
        } else {
            null
        }
    }

    /**
     * Imports a local .dex.jar plugin file picked by the user (offline install / local testing).
     * Automatically detects which official Qingzhou plugin the file provides.
     */
    suspend fun importLocalDexPlugin(uri: Uri): Result<PluginSpec> = withContext(Dispatchers.IO) {
        runCatching {
            val tempFile = File(pluginsDir, "import_${System.currentTimeMillis()}.part")
            try {
                context.contentResolver.openInputStream(uri)?.use { input ->
                    FileOutputStream(tempFile).use { output -> input.copyTo(output, 64 * 1024) }
                } ?: throw IllegalStateException("无法读取所选插件文件")

                // 1. Static signature & manifest verification BEFORE any DexClassLoader execution
                val verifyResult = PluginSignatureVerifier.verifyPluginJar(
                    file = tempFile,
                    requireSignature = requireOfficialSignature,
                )
                val verified = when (verifyResult) {
                    is PluginVerifyResult.Verified -> verifyResult
                    is PluginVerifyResult.Rejected -> throw IllegalStateException(verifyResult.reason)
                }

                // 2. Identify plugin statically from verified manifest first; fallback only after trust is established
                val matchedSpec = verified.pluginId?.let { specFor(it) }
                    ?: run {
                        tempFile.setReadOnly()
                        tempFile.setWritable(false, false)
                        catalog.firstOrNull { spec ->
                            runCatching {
                                val loader = DexClassLoader(
                                    tempFile.absolutePath,
                                    dexCacheDir.absolutePath,
                                    null,
                                    javaClass.classLoader,
                                )
                                val instance = loader.loadClass(spec.implClassName)
                                    .getDeclaredConstructor().newInstance()
                                when (spec.id) {
                                    QingzhouPluginIds.OFFICE -> instance is OfficePluginService
                                    QingzhouPluginIds.ARCHIVE -> instance is ArchivePluginService
                                    else -> false
                                }
                            }.getOrDefault(false)
                        }
                    } ?: throw IllegalStateException("未识别为有效的轻舟 .dex.jar 插件包")

                commitDexJar(matchedSpec, tempFile).getOrThrow()
                activeJobs.remove(matchedSpec.id)?.cancel()
                updateDownload(matchedSpec.id) { PluginDownloadState() }
                refreshInstalledStates()
                matchedSpec
            } finally {
                if (tempFile.exists()) {
                    tempFile.setWritable(true)
                    tempFile.delete()
                }
            }
        }
    }

    /**
     * Transactional plugin replacement with automatic rollback to the previous
     * working plugin binary if verification or class loading fails.
     */
    @Synchronized
    private fun commitDexJar(spec: PluginSpec, sourceTemp: File): Result<Unit> = runCatching {
        val target = pluginFileFor(spec)
        val backup = File(pluginsDir, "${spec.assetFileName}.bak")
        clearCacheFor(spec.id)

        // Stage 1: preserve existing working plugin as backup
        var hasBackup = false
        if (backup.exists()) {
            backup.setWritable(true)
            backup.delete()
        }
        if (target.exists()) {
            target.setWritable(true)
            if (!target.renameTo(backup)) {
                target.copyTo(backup, overwrite = true)
                target.delete()
            }
            hasBackup = backup.isFile
        }

        // Stage 2: move new verified plugin into place and lock read-only
        try {
            sourceTemp.setWritable(true)
            if (!sourceTemp.renameTo(target)) {
                sourceTemp.copyTo(target, overwrite = true)
                sourceTemp.delete()
            }
            target.setReadOnly()
            target.setWritable(false, false)

            val loaded = when (spec.id) {
                QingzhouPluginIds.OFFICE -> loadOfficeService() != null
                QingzhouPluginIds.ARCHIVE -> loadArchiveService() != null
                else -> false
            }
            if (!loaded) {
                throw IllegalStateException("插件包校验失败，无法加载入口类")
            }

            // Stage 3: commit succeeded, remove backup
            if (hasBackup && backup.exists()) {
                backup.setWritable(true)
                backup.delete()
            }
        } catch (t: Throwable) {
            // Rollback: remove broken new file and restore previous working plugin
            clearCacheFor(spec.id)
            if (target.exists()) {
                target.setWritable(true)
                target.delete()
            }
            if (hasBackup && backup.isFile) {
                backup.setWritable(true)
                if (!backup.renameTo(target)) {
                    backup.copyTo(target, overwrite = true)
                    backup.delete()
                }
                target.setReadOnly()
                target.setWritable(false, false)
            }
            throw t
        }
    }

    fun cancelDownload(pluginId: String) {
        activeJobs.remove(pluginId)?.cancel()
        updateDownload(pluginId) { PluginDownloadState() }
    }

    @Synchronized
    fun uninstallPlugin(pluginId: String) {
        activeJobs.remove(pluginId)?.cancel()
        clearCacheFor(pluginId)
        val spec = specFor(pluginId) ?: return
        val file = pluginFileFor(spec)
        if (file.exists()) {
            file.setWritable(true)
            file.delete()
        }
        updateDownload(pluginId) { PluginDownloadState() }
        refreshInstalledStates()
    }

    private fun clearCacheFor(pluginId: String) {
        when (pluginId) {
            QingzhouPluginIds.OFFICE -> cachedOfficeService = null
            QingzhouPluginIds.ARCHIVE -> cachedArchiveService = null
        }
    }

    private suspend fun fetchPluginAsset(spec: PluginSpec): Result<ResolvedPluginAsset> = withContext(Dispatchers.IO) {
        var lastError: Throwable? = null
        for (url in releaseApiUrls) {
            try {
                val conn = (URL(url).openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 8000
                    readTimeout = 10000
                    setRequestProperty("Accept", "application/vnd.github+json")
                    setRequestProperty("User-Agent", "Qingzhou-Android/${BuildConfig.VERSION_NAME}")
                }
                val code = conn.responseCode
                if (code == 404) {
                    conn.disconnect()
                    return@withContext Result.failure(IllegalStateException("远程仓库尚未发布此插件，开源发版后可在线安装，目前支持下方「导入本地插件包」"))
                }
                if (code !in 200..299) {
                    conn.disconnect()
                    lastError = IllegalStateException("远程接口返回状态码 $code")
                    continue
                }
                val body = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                conn.disconnect()
                val dto = json.decodeFromString<PluginReleaseDto>(body)
                val matched = dto.assets.firstOrNull {
                    it.name.equals(spec.assetFileName, ignoreCase = true)
                } ?: dto.assets.firstOrNull {
                    it.name.contains(spec.id, ignoreCase = true) && it.name.endsWith(".dex.jar", ignoreCase = true)
                }
                if (matched == null) {
                    return@withContext Result.failure(IllegalStateException("最新 Release 中未附带 ${spec.assetFileName}"))
                }
                val checksumsAsset = dto.assets.firstOrNull {
                    it.name.equals(AppUpdateManager.CHECKSUMS_ASSET_NAME, ignoreCase = true)
                }
                val expectedSha = Sha256Verifier.normalizeSha256(matched.digest)
                    ?: checksumsAsset?.downloadUrl?.let { fetchChecksumFromSumsUrl(it, matched.name) }
                    ?: Sha256Verifier.extractSha256ForFile(dto.body, matched.name)
                return@withContext if (expectedSha != null) {
                    Result.success(ResolvedPluginAsset(asset = matched, expectedSha256 = expectedSha))
                } else {
                    Result.failure(IllegalStateException("官方 Release 缺少 ${matched.name} 的 SHA-256 校验码，为保障安全已拒绝在线安装"))
                }
            } catch (t: Throwable) {
                if (t is CancellationException) throw t
                lastError = t
            }
        }
        Result.failure(lastError ?: IllegalStateException("网络连接超时"))
    }

    private fun fetchChecksumFromSumsUrl(sumsUrl: String, targetFileName: String): String? {
        for (route in routes) {
            val content = runCatching {
                val conn = (URL(route.wrapUrl(sumsUrl)).openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    instanceFollowRedirects = true
                    connectTimeout = 8000
                    readTimeout = 10000
                    setRequestProperty("User-Agent", "Qingzhou-Android/${BuildConfig.VERSION_NAME}")
                }
                try {
                    if (conn.responseCode !in 200..299) return@runCatching null
                    conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                } finally {
                    conn.disconnect()
                }
            }.getOrNull()
            if (!content.isNullOrBlank()) {
                val matched = Sha256Verifier.lookupChecksum(Sha256Verifier.parseSha256Sums(content), targetFileName)
                if (matched != null) return matched
            }
        }
        return null
    }

    private suspend fun downloadToFile(
        urlString: String,
        partFile: File,
        expectedSize: Long,
        pluginId: String,
        routeLabel: String,
    ) = withContext(Dispatchers.IO) {
        val conn = (URL(urlString).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            instanceFollowRedirects = true
            connectTimeout = 10000
            readTimeout = 20000
            setRequestProperty("User-Agent", "Qingzhou-Android/${BuildConfig.VERSION_NAME}")
        }
        try {
            if (conn.responseCode !in 200..299) {
                throw IllegalStateException("通道返回状态码 ${conn.responseCode}")
            }
            val total = conn.contentLengthLong.takeIf { it > 0L } ?: expectedSize
            var downloaded = 0L
            var lastTs = System.currentTimeMillis()
            var lastBytes = 0L
            var speed = 0L
            val buf = ByteArray(64 * 1024)
            BufferedInputStream(conn.inputStream, 64 * 1024).use { input ->
                FileOutputStream(partFile).use { output ->
                    while (true) {
                        coroutineContext.ensureActive()
                        val read = input.read(buf)
                        if (read <= 0) break
                        output.write(buf, 0, read)
                        downloaded += read
                        val now = System.currentTimeMillis()
                        val dt = now - lastTs
                        if (dt >= 250L) {
                            val inst = ((downloaded - lastBytes) * 1000L) / dt.coerceAtLeast(1L)
                            speed = if (speed == 0L) inst else (speed * 65L + inst * 35L) / 100L
                            lastBytes = downloaded
                            lastTs = now
                            updateDownload(pluginId) {
                                it.copy(
                                    status = PluginDownloadStatus.DOWNLOADING,
                                    downloadedBytes = downloaded,
                                    totalBytes = total,
                                    speedBytesPerSec = speed,
                                    activeRouteLabel = routeLabel,
                                )
                            }
                        }
                    }
                    output.flush()
                }
            }
        } finally {
            conn.disconnect()
        }
    }

    private fun updateDownload(pluginId: String, transform: (PluginDownloadState) -> PluginDownloadState) {
        _plugins.update { list ->
            list.map { item ->
                if (item.spec.id == pluginId) item.copy(download = transform(item.download)) else item
            }
        }
    }

    companion object {
        private val DEFAULT_RELEASE_API_URLS: List<String> = listOf(
            AppUpdateManager.GITHUB_LATEST_API,
            "https://gh-proxy.com/${AppUpdateManager.GITHUB_LATEST_API}",
        )
        private val DEFAULT_ROUTES: List<UpdateMirrorRoute> = listOf(
            UpdateMirrorRoute("ghproxy", "国内镜像 1") { raw -> "https://gh-proxy.com/$raw" },
            UpdateMirrorRoute("ghfast", "国内镜像 2") { raw -> "https://ghfast.top/$raw" },
            UpdateMirrorRoute("direct", "GitHub 直连") { raw -> raw },
        )
    }
}
