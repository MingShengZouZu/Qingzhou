package com.smbbrowser.app.data.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import com.smbbrowser.app.BuildConfig
import com.smbbrowser.app.data.storage.AppSettingsRepository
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
import com.smbbrowser.app.data.crypto.Sha256Verifier
import com.smbbrowser.app.data.crypto.Sha256VerifyResult
import java.util.Locale

data class ReleaseInfo(
    val versionName: String,
    val tagName: String,
    val releaseNotes: String,
    val apkUrl: String,
    val apkName: String,
    val apkSizeBytes: Long,
    val htmlUrl: String,
    val expectedSha256: String? = null,
    val checksumsUrl: String? = null,
)

data class UpdateMirrorRoute(
    val id: String,
    val label: String,
    val wrapUrl: (String) -> String,
)

enum class UpdateStage {
    IDLE,
    CHECKING,
    UP_TO_DATE,
    AVAILABLE,
    DOWNLOADING,
    READY_TO_INSTALL,
    ERROR,
}

data class UpdateUiState(
    val stage: UpdateStage = UpdateStage.IDLE,
    val release: ReleaseInfo? = null,
    val showDialog: Boolean = false,
    val hasAvailableBadge: Boolean = false,
    val activeRouteIndex: Int = 0,
    val downloadedBytes: Long = 0L,
    val totalBytes: Long = -1L,
    val speedBytesPerSec: Long = 0L,
    val downloadedApkFile: File? = null,
    val needsInstallPermission: Boolean = false,
    val errorMessage: String? = null,
) {
    val progressFraction: Float
        get() = if (totalBytes > 0L) {
            (downloadedBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)
        } else {
            0f
        }
}

enum class InstallLaunchResult {
    LAUNCHED,
    NEEDS_PERMISSION,
    FAILED,
}

object VersionComparator {
    private val PRE_RELEASE_REGEX = Regex("(?i)-(alpha|beta|rc|dev|preview)")

    fun normalize(raw: String): String = raw.trim().removePrefix("v").removePrefix("V")

    fun isPreRelease(raw: String): Boolean = PRE_RELEASE_REGEX.containsMatchIn(raw)

    /**
     * Returns true iff [remoteRaw] is strictly newer than [currentRaw] using numeric dot segments.
     */
    fun isNewer(remoteRaw: String, currentRaw: String): Boolean {
        val remoteParts = parseNumericParts(remoteRaw)
        val currentParts = parseNumericParts(currentRaw)
        val maxLen = maxOf(remoteParts.size, currentParts.size)
        for (i in 0 until maxLen) {
            val r = remoteParts.getOrElse(i) { 0 }
            val c = currentParts.getOrElse(i) { 0 }
            if (r != c) return r > c
        }
        return false
    }

    private fun parseNumericParts(raw: String): List<Int> {
        val core = normalize(raw).substringBefore('-').substringBefore('+')
        return core.split('.').mapNotNull { it.trim().toIntOrNull() }
    }
}

@Serializable
private data class GitHubReleaseDto(
    @SerialName("tag_name") val tagName: String = "",
    val name: String = "",
    val body: String = "",
    val prerelease: Boolean = false,
    val draft: Boolean = false,
    @SerialName("html_url") val htmlUrl: String = "",
    val assets: List<GitHubAssetDto> = emptyList(),
)

@Serializable
private data class GitHubAssetDto(
    val name: String = "",
    val size: Long = 0L,
    @SerialName("browser_download_url") val downloadUrl: String = "",
    val digest: String? = null,
)

/**
 * Self-contained in-app updater backed by GitHub Releases (MingShengZouZu/Qingzhou)
 * with domestic mirror fallback, real-time progress, SHA-256 verification and seamless APK install.
 */
class AppUpdateManager(
    private val context: Context,
    private val settingsRepository: AppSettingsRepository,
    private val releaseApiUrls: List<String> = DEFAULT_RELEASE_API_URLS,
    val downloadRoutes: List<UpdateMirrorRoute> = DEFAULT_DOWNLOAD_ROUTES,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val json = Json { ignoreUnknownKeys = true }

    private val _state = MutableStateFlow(UpdateUiState())
    val state: StateFlow<UpdateUiState> = _state.asStateFlow()

    private var downloadJob: Job? = null

    fun cleanupOldApks() {
        scope.launch {
            runCatching {
                val dir = File(context.cacheDir, UPDATES_DIR)
                if (!dir.exists()) return@runCatching
                val currentTag = "Qingzhou-${VersionComparator.normalize(BuildConfig.VERSION_NAME)}.apk"
                dir.listFiles()?.forEach { f ->
                    if (f.name.endsWith(".part") || f.name == currentTag || System.currentTimeMillis() - f.lastModified() > OLD_APK_TTL_MS) {
                        f.delete()
                    }
                }
            }
        }
    }

    fun checkIfDueOnStartup() {
        val settings = settingsRepository.settings.value
        if (!settings.autoCheckUpdate) return
        val elapsed = System.currentTimeMillis() - settings.lastUpdateCheckMillis
        if (elapsed < AUTO_CHECK_COOLDOWN_MS) return
        checkForUpdate(manual = false)
    }

    fun checkForUpdate(manual: Boolean) {
        if (_state.value.stage == UpdateStage.CHECKING || _state.value.stage == UpdateStage.DOWNLOADING) {
            if (manual) {
                _state.update { it.copy(showDialog = true) }
            }
            return
        }
        scope.launch {
            _state.update {
                it.copy(
                    stage = UpdateStage.CHECKING,
                    showDialog = if (manual) true else it.showDialog,
                    errorMessage = null,
                )
            }
            val result = fetchLatestRelease()
            settingsRepository.setLastUpdateCheckMillis(System.currentTimeMillis())

            result.onSuccess { release ->
                if (release == null) {
                    _state.update {
                        it.copy(
                            stage = UpdateStage.UP_TO_DATE,
                            release = null,
                            hasAvailableBadge = false,
                            showDialog = manual,
                        )
                    }
                    return@onSuccess
                }
                val currentVersion = BuildConfig.VERSION_NAME
                val isNew = VersionComparator.isNewer(release.versionName, currentVersion)
                if (!isNew) {
                    _state.update {
                        it.copy(
                            stage = UpdateStage.UP_TO_DATE,
                            release = null,
                            hasAvailableBadge = false,
                            showDialog = manual,
                        )
                    }
                    return@onSuccess
                }
                val ignored = settingsRepository.settings.value.ignoredUpdateVersion
                val isIgnored = !manual && ignored.equals(release.versionName, ignoreCase = true)
                val existingApk = cachedApkFile(release)
                val alreadyDownloaded = if (existingApk.isFile) {
                    val verifyCached = Sha256Verifier.verifyFile(existingApk, release.expectedSha256)
                    if (verifyCached is Sha256VerifyResult.Valid) {
                        true
                    } else {
                        existingApk.delete()
                        false
                    }
                } else {
                    false
                }

                _state.update {
                    it.copy(
                        stage = if (alreadyDownloaded) UpdateStage.READY_TO_INSTALL else UpdateStage.AVAILABLE,
                        release = release,
                        hasAvailableBadge = !isIgnored,
                        showDialog = manual || !isIgnored,
                        downloadedApkFile = if (alreadyDownloaded) existingApk else null,
                        downloadedBytes = if (alreadyDownloaded) existingApk.length() else 0L,
                        totalBytes = release.apkSizeBytes,
                        errorMessage = null,
                    )
                }
            }.onFailure { err ->
                if (manual) {
                    _state.update {
                        it.copy(
                            stage = UpdateStage.ERROR,
                            showDialog = true,
                            errorMessage = err.localizedMessage ?: "检查更新失败，请检查网络后重试",
                        )
                    }
                } else {
                    // Silent auto-check never bothers the user on transient network failure
                    _state.update { it.copy(stage = UpdateStage.IDLE) }
                }
            }
        }
    }

    fun openDialog() {
        val current = _state.value
        if (current.release != null) {
            _state.update { it.copy(showDialog = true) }
        } else {
            checkForUpdate(manual = true)
        }
    }

    fun dismissDialogLater() {
        _state.update {
            it.copy(
                showDialog = false,
                hasAvailableBadge = it.release != null,
                needsInstallPermission = false,
            )
        }
    }

    fun ignoreCurrentRelease() {
        val ver = _state.value.release?.versionName ?: return
        settingsRepository.setIgnoredUpdateVersion(ver)
        _state.update {
            it.copy(
                showDialog = false,
                hasAvailableBadge = false,
            )
        }
    }

    fun startDownload(routeIndex: Int = _state.value.activeRouteIndex) {
        val release = _state.value.release ?: return
        downloadJob?.cancel()
        val safeRouteIdx = routeIndex.coerceIn(0, downloadRoutes.lastIndex)
        downloadJob = scope.launch {
            _state.update {
                it.copy(
                    stage = UpdateStage.DOWNLOADING,
                    activeRouteIndex = safeRouteIdx,
                    downloadedBytes = 0L,
                    totalBytes = release.apkSizeBytes,
                    speedBytesPerSec = 0L,
                    errorMessage = null,
                    needsInstallPermission = false,
                )
            }
            val targetApk = cachedApkFile(release)
            val partFile = File(targetApk.parentFile, "${targetApk.name}.part")
            targetApk.parentFile?.mkdirs()

            // Fail-closed: require a verified official 64-char SHA-256 before downloading/installing
            val resolvedSha = Sha256Verifier.normalizeSha256(release.expectedSha256)
                ?: release.checksumsUrl?.let { fetchChecksumFromSumsUrl(it, release.apkName) }
            if (resolvedSha == null) {
                _state.update {
                    it.copy(
                        stage = UpdateStage.ERROR,
                        errorMessage = "该版本缺少官方 SHA-256 校验码，为保障安全已阻止自动安装",
                        speedBytesPerSec = 0L,
                    )
                }
                return@launch
            }
            // N09 fix: persist resolvedSha back into state.release so launchInstall() re-verification sees it
            if (release.expectedSha256 != resolvedSha) {
                _state.update { st ->
                    st.copy(release = st.release?.copy(expectedSha256 = resolvedSha))
                }
            }

            // Try starting from safeRouteIdx, automatically falling back through remaining routes
            val orderedIndices = (0 until downloadRoutes.size).map { (safeRouteIdx + it) % downloadRoutes.size }
            var lastError: Throwable? = null

            for (idx in orderedIndices) {
                coroutineContext.ensureActive()
                val route = downloadRoutes[idx]
                _state.update { it.copy(activeRouteIndex = idx, downloadedBytes = 0L, speedBytesPerSec = 0L) }
                val attempt = runCatching {
                    downloadFromUrl(
                        urlString = route.wrapUrl(release.apkUrl),
                        partFile = partFile,
                        expectedSize = release.apkSizeBytes,
                    )
                }
                if (attempt.isSuccess) {
                    when (Sha256Verifier.verifyFile(partFile, resolvedSha)) {
                        is Sha256VerifyResult.Valid -> Unit
                        Sha256VerifyResult.MissingChecksum,
                        is Sha256VerifyResult.Mismatch,
                        -> {
                            partFile.delete()
                            lastError = IllegalStateException("安装包 SHA-256 完整性校验失败，可能已被篡改，已阻止安装")
                            continue
                        }
                    }
                    if (targetApk.exists()) targetApk.delete()
                    if (!partFile.renameTo(targetApk)) {
                        partFile.copyTo(targetApk, overwrite = true)
                        partFile.delete()
                    }
                    _state.update {
                        it.copy(
                            stage = UpdateStage.READY_TO_INSTALL,
                            downloadedApkFile = targetApk,
                            downloadedBytes = targetApk.length(),
                            totalBytes = targetApk.length(),
                            speedBytesPerSec = 0L,
                            errorMessage = null,
                        )
                    }
                    return@launch
                } else {
                    val err = attempt.exceptionOrNull()
                    if (err is CancellationException) {
                        partFile.delete()
                        _state.update {
                            it.copy(
                                stage = UpdateStage.AVAILABLE,
                                downloadedBytes = 0L,
                                speedBytesPerSec = 0L,
                            )
                        }
                        throw err
                    }
                    lastError = err
                    partFile.delete()
                }
            }

            _state.update {
                it.copy(
                    stage = UpdateStage.ERROR,
                    errorMessage = lastError?.localizedMessage ?: "所有下载线路均失败，可切换线路重试或前往浏览器下载",
                    speedBytesPerSec = 0L,
                )
            }
        }
    }

    fun switchToNextRouteAndRetry() {
        val next = (_state.value.activeRouteIndex + 1) % downloadRoutes.size
        startDownload(next)
    }

    fun cancelDownload() {
        downloadJob?.cancel()
        downloadJob = null
        _state.update {
            it.copy(
                stage = if (it.release != null) UpdateStage.AVAILABLE else UpdateStage.IDLE,
                downloadedBytes = 0L,
                speedBytesPerSec = 0L,
            )
        }
    }

    fun launchInstall(activityContext: Context): InstallLaunchResult {
        val apk = _state.value.downloadedApkFile ?: return InstallLaunchResult.FAILED
        if (!apk.isFile) {
            _state.update { it.copy(stage = UpdateStage.AVAILABLE, downloadedApkFile = null) }
            return InstallLaunchResult.FAILED
        }
        // Fail-closed: re-verify SHA-256 right before launching installer (covers cached APK & permission resume)
        val expectedSha = _state.value.release?.expectedSha256
        if (Sha256Verifier.verifyFile(apk, expectedSha) !is Sha256VerifyResult.Valid) {
            apk.delete()
            _state.update {
                it.copy(
                    stage = UpdateStage.ERROR,
                    downloadedApkFile = null,
                    needsInstallPermission = false,
                    errorMessage = "安装包 SHA-256 完整性校验失败，请重新下载官方安装包",
                )
            }
            return InstallLaunchResult.FAILED
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            !activityContext.packageManager.canRequestPackageInstalls()
        ) {
            _state.update { it.copy(needsInstallPermission = true) }
            return InstallLaunchResult.NEEDS_PERMISSION
        }
        _state.update { it.copy(needsInstallPermission = false) }
        return runCatching {
            val contentUri = FileProvider.getUriForFile(
                activityContext,
                "${activityContext.packageName}.fileprovider",
                apk,
            )
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(contentUri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            activityContext.startActivity(intent)
            InstallLaunchResult.LAUNCHED
        }.getOrElse {
            _state.update { st ->
                st.copy(
                    stage = UpdateStage.ERROR,
                    errorMessage = "无法拉起系统安装器：${it.localizedMessage ?: "未知错误"}",
                )
            }
            InstallLaunchResult.FAILED
        }
    }

    fun buildInstallPermissionIntent(context: Context): Intent {
        return Intent(
            Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
            Uri.parse("package:${context.packageName}"),
        ).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    private suspend fun fetchLatestRelease(): Result<ReleaseInfo?> = withContext(Dispatchers.IO) {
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
                    return@withContext Result.success(null)
                }
                if (code !in 200..299) {
                    conn.disconnect()
                    lastError = IllegalStateException("服务器返回状态码 $code")
                    continue
                }
                val body = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                conn.disconnect()
                val dto = json.decodeFromString<GitHubReleaseDto>(body)
                return@withContext Result.success(parseReleaseInfo(dto))
            } catch (t: Throwable) {
                if (t is CancellationException) throw t
                lastError = t
            }
        }
        Result.failure(lastError ?: IllegalStateException("网络连接超时"))
    }

    private fun parseReleaseInfo(dto: GitHubReleaseDto): ReleaseInfo? {
        if (dto.draft || dto.prerelease || VersionComparator.isPreRelease(dto.tagName)) {
            return null
        }
        val apkAsset = dto.assets.firstOrNull {
            it.name.endsWith(".apk", ignoreCase = true) && it.name.contains("Qingzhou", ignoreCase = true)
        } ?: dto.assets.firstOrNull {
            it.name.endsWith(".apk", ignoreCase = true)
        } ?: return null

        val checksumsAsset = dto.assets.firstOrNull {
            it.name.equals(CHECKSUMS_ASSET_NAME, ignoreCase = true)
        }
        val expectedSha = Sha256Verifier.normalizeSha256(apkAsset.digest)
            ?: checksumsAsset?.downloadUrl?.let { fetchChecksumFromSumsUrl(it, apkAsset.name) }
            ?: Sha256Verifier.extractSha256ForFile(dto.body, apkAsset.name)

        val ver = VersionComparator.normalize(dto.tagName.ifBlank { dto.name })
        return ReleaseInfo(
            versionName = ver,
            tagName = dto.tagName.ifBlank { "v$ver" },
            releaseNotes = dto.body.trim().ifBlank { "包含体验优化与问题修复。" },
            apkUrl = apkAsset.downloadUrl,
            apkName = apkAsset.name,
            apkSizeBytes = apkAsset.size,
            htmlUrl = dto.htmlUrl.ifBlank { GITHUB_RELEASES_PAGE },
            expectedSha256 = expectedSha,
            checksumsUrl = checksumsAsset?.downloadUrl,
        )
    }

    private suspend fun downloadFromUrl(
        urlString: String,
        partFile: File,
        expectedSize: Long,
    ) = withContext(Dispatchers.IO) {
        val conn = (URL(urlString).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            instanceFollowRedirects = true
            connectTimeout = 10000
            readTimeout = 20000
            setRequestProperty("User-Agent", "Qingzhou-Android/${BuildConfig.VERSION_NAME}")
        }
        try {
            val code = conn.responseCode
            if (code !in 200..299) {
                throw IllegalStateException("下载通道返回状态码 $code")
            }
            val total = conn.contentLengthLong.takeIf { it > 0L } ?: expectedSize
            var downloaded = 0L
            var lastSpeedTs = System.currentTimeMillis()
            var lastSpeedBytes = 0L
            var smoothedSpeed = 0L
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
                        val dt = now - lastSpeedTs
                        if (dt >= 250L) {
                            val instant = ((downloaded - lastSpeedBytes) * 1000L) / dt.coerceAtLeast(1L)
                            smoothedSpeed = if (smoothedSpeed == 0L) {
                                instant
                            } else {
                                (smoothedSpeed * 65L + instant * 35L) / 100L
                            }
                            lastSpeedBytes = downloaded
                            lastSpeedTs = now
                            _state.update {
                                it.copy(
                                    downloadedBytes = downloaded,
                                    totalBytes = total,
                                    speedBytesPerSec = smoothedSpeed,
                                )
                            }
                        }
                    }
                    output.flush()
                }
            }
            if (expectedSize > 0L && downloaded < expectedSize) {
                throw IllegalStateException("安装包下载不完整（已下 $downloaded / $expectedSize 字节）")
            }
        } finally {
            conn.disconnect()
        }
    }

    private fun cachedApkFile(release: ReleaseInfo): File {
        val safeVer = VersionComparator.normalize(release.versionName).replace(Regex("[^0-9A-Za-z._-]"), "_")
        return File(File(context.cacheDir, UPDATES_DIR), "Qingzhou-$safeVer.apk")
    }

    private fun fetchChecksumFromSumsUrl(sumsUrl: String, targetFileName: String): String? {
        for (route in downloadRoutes) {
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

    companion object {
        const val GITHUB_REPO = "MingShengZouZu/Qingzhou"
        const val GITHUB_LATEST_API = "https://api.github.com/repos/$GITHUB_REPO/releases/latest"
        const val GITHUB_RELEASES_PAGE = "https://github.com/$GITHUB_REPO/releases"
        const val CHECKSUMS_ASSET_NAME = "SHA256SUMS.txt"
        private const val UPDATES_DIR = "updates"
        private const val AUTO_CHECK_COOLDOWN_MS = 24L * 60L * 60L * 1000L
        private const val OLD_APK_TTL_MS = 7L * 24L * 60L * 60L * 1000L

        private val DEFAULT_RELEASE_API_URLS: List<String> = listOf(
            GITHUB_LATEST_API,
            "https://gh-proxy.com/$GITHUB_LATEST_API",
        )
        private val DEFAULT_DOWNLOAD_ROUTES: List<UpdateMirrorRoute> = listOf(
            UpdateMirrorRoute(
                id = "ghproxy",
                label = "国内镜像 1",
                wrapUrl = { raw -> "https://gh-proxy.com/$raw" },
            ),
            UpdateMirrorRoute(
                id = "ghfast",
                label = "国内镜像 2",
                wrapUrl = { raw -> "https://ghfast.top/$raw" },
            ),
            UpdateMirrorRoute(
                id = "direct",
                label = "GitHub 直连",
                wrapUrl = { raw -> raw },
            ),
        )
    }
}
