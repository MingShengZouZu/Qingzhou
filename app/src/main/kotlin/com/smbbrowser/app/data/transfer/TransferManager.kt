package com.smbbrowser.app.data.transfer

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.smbbrowser.app.data.model.SmbFileItem
import com.smbbrowser.app.data.model.SmbServer
import com.smbbrowser.app.data.model.TransferDirection
import com.smbbrowser.app.data.model.TransferStatus
import com.smbbrowser.app.data.model.TransferTask
import com.smbbrowser.app.data.smb.SmbClientManager
import com.smbbrowser.app.data.smb.SmbPathUtils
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
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.coroutines.coroutineContext

class TransferManager(
    private val context: Context,
    private val smbClient: SmbClientManager,
    private val settingsRepository: AppSettingsRepository,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val activeJobs = ConcurrentHashMap<String, Job>()
    private val cancelCallbacks = ConcurrentHashMap<String, () -> Unit>()
    private val resumeLocks = ConcurrentHashMap<String, Mutex>()
    private val transferSemaphore = Semaphore(MAX_CONCURRENT_TRANSFERS)
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private val _tasks = MutableStateFlow<List<TransferTask>>(loadHistory())
    val tasks: StateFlow<List<TransferTask>> = _tasks.asStateFlow()

    fun enqueueDownload(server: SmbServer, item: SmbFileItem): String {
        val currentSettings = settingsRepository.settings.value
        val task = TransferTask(
            fileName = item.name,
            direction = TransferDirection.DOWNLOAD,
            serverName = server.name,
            remotePath = item.path,
            destinationLabel = currentSettings.effectiveDownloadLabel,
            totalBytes = item.size,
            status = TransferStatus.QUEUED,
        )
        addTask(task)
        val job = scope.launch {
            transferSemaphore.withPermit {
                runDownload(task.id, server, item)
            }
        }
        activeJobs[task.id] = job
        return task.id
    }

    fun enqueueUpload(
        server: SmbServer,
        remoteDirPath: String,
        localUri: Uri,
        onCompleted: () -> Unit = {},
    ): String {
        val meta = queryUriMeta(localUri)
        val targetPath = SmbPathUtils.join(remoteDirPath, meta.name)
        val task = TransferTask(
            fileName = meta.name,
            direction = TransferDirection.UPLOAD,
            serverName = server.name,
            remotePath = targetPath,
            destinationLabel = "${server.name}/${targetPath.replace('\\', '/')}",
            totalBytes = meta.size,
            status = TransferStatus.QUEUED,
        )
        addTask(task)
        val job = scope.launch {
            val ok = transferSemaphore.withPermit {
                runUpload(task.id, server, remoteDirPath, meta.name, localUri)
            }
            if (ok) onCompleted()
        }
        activeJobs[task.id] = job
        return task.id
    }

    suspend fun downloadToCacheForOpen(
        server: SmbServer,
        item: SmbFileItem,
        onProgress: ((downloadedBytes: Long, totalBytes: Long, speedBytesPerSec: Long) -> Unit)? = null,
    ): Result<File> = withContext(Dispatchers.IO) {
        val previewDir = File(context.cacheDir, "preview").apply { mkdirs() }
        // N05 fix: query live remote identity so equal-length overwrites never serve stale cached content
        val liveIdentity = smbClient.statRemoteFile(server, item.path).getOrNull()
        val effectiveSize = liveIdentity?.size?.takeIf { it >= 0L } ?: item.size
        val effectiveMtime = liveIdentity?.lastModifiedMillis?.takeIf { it > 0L } ?: item.lastModifiedMillis
        val safeName = TransferTaskListPolicy.buildVersionedPreviewFileName(
            serverId = server.id,
            host = server.host,
            shareName = server.shareName,
            remotePath = item.path,
            size = effectiveSize,
            lastModifiedMillis = effectiveMtime,
            displayName = item.name,
        )
        val outFile = File(previewDir, safeName)

        if (outFile.isFile && effectiveSize > 0L && outFile.length() == effectiveSize) {
            onProgress?.invoke(effectiveSize, effectiveSize, 0L)
            return@withContext Result.success(outFile)
        }

        val task = TransferTask(
            fileName = item.name,
            direction = TransferDirection.DOWNLOAD,
            serverName = server.name,
            remotePath = item.path,
            destinationLabel = "本地缓存预览",
            totalBytes = effectiveSize,
            status = TransferStatus.RUNNING,
            isTransientPreview = false,
        )
        addTask(task)
        // A12 fix: bind preview download to cancelCallbacks & coroutine Job so cancel halts immediately
        val cancelled = AtomicBoolean(false)
        val callerJob = coroutineContext[Job]
        cancelCallbacks[task.id] = {
            cancelled.set(true)
            callerJob?.cancel(CancellationException("已取消预览下载"))
        }

        val startedAt = System.currentTimeMillis()
        var lastBytes = 0L
        var lastTs = startedAt
        var smoothedSpeed = 0L
        val uniquePart = File(previewDir, "$safeName.${UUID.randomUUID().toString().take(8)}.part")

        val result = try {
            runCatching {
                FileOutputStream(uniquePart).use { fos ->
                    smbClient.downloadToStream(server, item.path, fos) { transferred ->
                        if (cancelled.get()) throw CancellationException("已取消预览下载")
                        val now = System.currentTimeMillis()
                        val dt = (now - lastTs).coerceAtLeast(1L)
                        if (dt >= SPEED_SAMPLE_MS || smoothedSpeed == 0L) {
                            val instant = ((transferred - lastBytes) * 1000L) / dt
                            smoothedSpeed = if (smoothedSpeed == 0L) {
                                instant.coerceAtLeast(0L)
                            } else {
                                ((smoothedSpeed * 65L + instant.coerceAtLeast(0L) * 35L) / 100L)
                            }
                            lastBytes = transferred
                            lastTs = now
                        }
                        onProgress?.invoke(transferred, effectiveSize, smoothedSpeed)
                        updateTask(task.id) {
                            it.copy(
                                bytesTransferred = transferred,
                                speedBytesPerSec = smoothedSpeed,
                                status = TransferStatus.RUNNING,
                            )
                        }
                    }.getOrThrow()
                }
                if (cancelled.get()) throw CancellationException("已取消预览下载")
                check(effectiveSize < 0L || uniquePart.length() == effectiveSize) {
                    "预览文件下载不完整（实际 ${uniquePart.length()} 字节，预期 $effectiveSize 字节）"
                }
                if (!uniquePart.renameTo(outFile)) {
                    uniquePart.copyTo(outFile, overwrite = true)
                    uniquePart.delete()
                }
                outFile
            }.onFailure {
                uniquePart.delete()
            }
        } finally {
            cancelCallbacks.remove(task.id)
        }

        val finalResult = if (cancelled.get() && result.isSuccess) {
            Result.failure(CancellationException("已取消预览下载"))
        } else {
            result
        }
        finalizePreviewTask(task.id, finalResult, effectiveSize, startedAt, cancelled.get())
        persistHistoryAsync()
        finalResult
    }

    private fun finalizePreviewTask(
        taskId: String,
        finalResult: Result<File>,
        effectiveSize: Long,
        startedAt: Long,
        wasCancelled: Boolean,
    ) {
        val completedAt = System.currentTimeMillis()
        val elapsedMs = (completedAt - startedAt).coerceAtLeast(1L)
        finalResult.onSuccess {
            updateTask(taskId) {
                val finalBytes = if (effectiveSize >= 0L) effectiveSize else it.bytesTransferred
                it.copy(
                    bytesTransferred = finalBytes,
                    speedBytesPerSec = 0L,
                    averageSpeedBytesPerSec = (finalBytes * 1000L) / elapsedMs,
                    completedAt = completedAt,
                    status = TransferStatus.COMPLETED,
                )
            }
        }.onFailure { err ->
            val isCancel = wasCancelled || err is CancellationException
            updateTask(taskId) {
                it.copy(
                    speedBytesPerSec = 0L,
                    completedAt = completedAt,
                    status = if (isCancel) TransferStatus.CANCELLED else TransferStatus.FAILED,
                    errorMessage = if (isCancel) null else (err.localizedMessage ?: "缓存下载失败"),
                )
            }
        }
    }

    inner class ExternalTransferTracker internal constructor(
        val taskId: String,
    ) {
        private val startedAt = System.currentTimeMillis()
        private var lastBytes = 0L
        private var lastTs = startedAt
        private var smoothedSpeed = 0L
        private val cancelledFlag = AtomicBoolean(false)

        val isCancelled: Boolean get() = cancelledFlag.get()

        internal fun markCancelled() {
            cancelledFlag.set(true)
        }

        fun reportProgress(bytesTransferred: Long) {
            if (cancelledFlag.get()) return
            val now = System.currentTimeMillis()
            val dt = (now - lastTs).coerceAtLeast(1L)
            if (dt >= SPEED_SAMPLE_MS || smoothedSpeed == 0L) {
                val instant = ((bytesTransferred - lastBytes) * 1000L) / dt
                smoothedSpeed = if (smoothedSpeed == 0L) {
                    instant.coerceAtLeast(0L)
                } else {
                    ((smoothedSpeed * 65L + instant.coerceAtLeast(0L) * 35L) / 100L)
                }
                lastBytes = bytesTransferred
                lastTs = now
            }
            updateTask(taskId) {
                if (!it.isActive) {
                    it
                } else {
                    it.copy(
                        bytesTransferred = bytesTransferred,
                        speedBytesPerSec = smoothedSpeed,
                        status = TransferStatus.RUNNING,
                    )
                }
            }
        }

        fun complete(finalBytes: Long) {
            cancelCallbacks.remove(taskId)
            if (cancelledFlag.get()) return
            val completedAt = System.currentTimeMillis()
            val elapsedMs = (completedAt - startedAt).coerceAtLeast(1L)
            updateTask(taskId) {
                val bytes = when {
                    finalBytes > 0L -> finalBytes
                    it.totalBytes > 0L -> it.totalBytes
                    else -> it.bytesTransferred
                }
                it.copy(
                    bytesTransferred = bytes,
                    totalBytes = if (it.totalBytes > 0L) it.totalBytes else bytes,
                    speedBytesPerSec = 0L,
                    averageSpeedBytesPerSec = (bytes * 1000L) / elapsedMs,
                    completedAt = completedAt,
                    status = TransferStatus.COMPLETED,
                )
            }
            persistHistoryAsync()
        }

        fun fail(errorMessage: String?, cancelled: Boolean = false) {
            cancelCallbacks.remove(taskId)
            val isCancel = cancelled || cancelledFlag.get()
            updateTask(taskId) {
                it.copy(
                    speedBytesPerSec = 0L,
                    completedAt = System.currentTimeMillis(),
                    status = if (isCancel) TransferStatus.CANCELLED else TransferStatus.FAILED,
                    errorMessage = if (isCancel) null else (errorMessage ?: "传输失败"),
                )
            }
            persistHistoryAsync()
        }
    }

    fun startTrackedDownload(
        fileName: String,
        serverName: String,
        remotePath: String,
        destinationLabel: String,
        totalBytes: Long,
        onCancel: () -> Unit = {},
    ): ExternalTransferTracker {
        val task = TransferTask(
            fileName = fileName,
            direction = TransferDirection.DOWNLOAD,
            serverName = serverName,
            remotePath = remotePath,
            destinationLabel = destinationLabel,
            totalBytes = totalBytes,
            status = TransferStatus.RUNNING,
            isTransientPreview = false,
        )
        addTask(task)
        val tracker = ExternalTransferTracker(task.id)
        cancelCallbacks[task.id] = {
            tracker.markCancelled()
            onCancel()
        }
        return tracker
    }

    fun cancel(taskId: String) {
        activeJobs.remove(taskId)?.cancel()
        cancelCallbacks.remove(taskId)?.invoke()
        updateTask(taskId) {
            if (it.isActive) {
                it.copy(
                    status = TransferStatus.CANCELLED,
                    speedBytesPerSec = 0L,
                    completedAt = System.currentTimeMillis(),
                )
            } else {
                it
            }
        }
        persistHistoryAsync()
    }

    fun removeTask(taskId: String) {
        activeJobs.remove(taskId)?.cancel()
        cancelCallbacks.remove(taskId)?.invoke()
        _tasks.update { list -> list.filterNot { it.id == taskId } }
        persistHistoryAsync()
    }

    fun clearFinished() {
        _tasks.update { list -> list.filter { it.isActive } }
        persistHistoryAsync()
    }

    private fun resumePartFile(server: SmbServer, item: SmbFileItem, identity: RemoteFileIdentity): File {
        val dir = File(context.cacheDir, "resume_parts").apply { mkdirs() }
        // Evict stale partial files older than 7 days
        val expireCutoff = System.currentTimeMillis() - 7L * 24L * 3600L * 1000L
        dir.listFiles()?.forEach { f ->
            if (f.isFile && f.lastModified() < expireCutoff) {
                runCatching { f.delete() }
            }
        }
        val rawKey = "${server.id}|${server.shareName}|${item.path}|${identity.size}|${identity.lastModifiedMillis}"
        val digest = java.security.MessageDigest.getInstance("SHA-256")
            .digest(rawKey.toByteArray())
            .joinToString("") { "%02x".format(it) }
            .take(24)
        return File(dir, "$digest.part")
    }

    private data class PreparedDownload(
        val partFile: File,
        val resumeOffset: Long,
        val liveIdentity: RemoteFileIdentity?,
        val activeIdentity: RemoteFileIdentity,
    )

    private suspend fun prepareResumeDownload(server: SmbServer, item: SmbFileItem): PreparedDownload {
        val cachedIdentity = RemoteFileIdentity(size = item.size, lastModifiedMillis = item.lastModifiedMillis)
        val liveIdentity = smbClient.statRemoteFile(server, item.path).getOrNull()
        val activeIdentity = liveIdentity ?: cachedIdentity
        val partFile = resumePartFile(server, item, activeIdentity)
        val decision = ResumeIntegrityValidator.decideResumeOffset(
            cachedIdentity = cachedIdentity,
            liveIdentity = liveIdentity,
            partLength = if (partFile.isFile) partFile.length() else 0L,
        )
        val resumeOffset = when (decision) {
            is ResumeDecision.ResumeFrom -> decision.offset
            is ResumeDecision.RestartFromZero -> {
                if (partFile.exists()) partFile.delete()
                0L
            }
        }
        return PreparedDownload(
            partFile = partFile,
            resumeOffset = resumeOffset,
            liveIdentity = liveIdentity,
            activeIdentity = activeIdentity,
        )
    }

    private suspend fun runDownload(taskId: String, server: SmbServer, item: SmbFileItem) {
        // A16 fix: serialize resumable downloads for the same remote file to prevent concurrent .part clobbering
        val lockKey = "${server.id}|${server.shareName}|${item.path}"
        val mutex = resumeLocks.computeIfAbsent(lockKey) { Mutex() }
        mutex.withLock {
            runDownloadExclusive(taskId, server, item)
        }
    }

    private suspend fun runDownloadExclusive(taskId: String, server: SmbServer, item: SmbFileItem) {
        val startedAt = System.currentTimeMillis()
        val prepared = prepareResumeDownload(server, item)
        val partFile = prepared.partFile
        val resumeOffset = prepared.resumeOffset
        val cachedIdentity = RemoteFileIdentity(size = item.size, lastModifiedMillis = item.lastModifiedMillis)

        updateTask(taskId) {
            it.copy(
                status = TransferStatus.RUNNING,
                totalBytes = prepared.activeIdentity.size.takeIf { s -> s > 0L } ?: it.totalBytes,
                bytesTransferred = resumeOffset,
            )
        }
        var lastBytes = resumeOffset
        var lastTs = startedAt
        var smoothedSpeed = 0L
        var destination: DownloadDestination? = null

        try {
            val downloadedBytes = FileOutputStream(partFile, resumeOffset > 0L).use { partOut ->
                smbClient.downloadToStream(
                    server = server,
                    remotePath = item.path,
                    outputStream = partOut,
                    startOffset = resumeOffset,
                ) { transferred ->
                    val now = System.currentTimeMillis()
                    val dt = (now - lastTs).coerceAtLeast(1L)
                    if (dt >= SPEED_SAMPLE_MS || smoothedSpeed == 0L) {
                        val instant = ((transferred - lastBytes) * 1000L) / dt
                        smoothedSpeed = if (smoothedSpeed == 0L) {
                            instant.coerceAtLeast(0L)
                        } else {
                            ((smoothedSpeed * 65L + instant.coerceAtLeast(0L) * 35L) / 100L)
                        }
                        lastBytes = transferred
                        lastTs = now
                    }
                    updateTask(taskId) {
                        it.copy(
                            bytesTransferred = transferred,
                            speedBytesPerSec = smoothedSpeed,
                            status = TransferStatus.RUNNING,
                        )
                    }
                }.getOrThrow()
            }

            // Re-verify final part size & remote file identity before committing to user storage
            val postIdentity = smbClient.statRemoteFile(server, item.path).getOrNull()
            val check = ResumeIntegrityValidator.verifyCompletedPart(
                actualPartLength = partFile.length(),
                initialIdentity = prepared.liveIdentity ?: cachedIdentity.takeIf { it.size > 0L },
                postDownloadIdentity = postIdentity,
            )
            if (check is CompletionCheckResult.Corrupted) {
                partFile.delete()
                throw IllegalStateException(check.reason)
            }

            // N06 fix: unified atomic commit & rollback across SAF, MediaStore, and legacy File
            val destHandle = DownloadDestinationFactory.open(
                context = context,
                customTreeUri = settingsRepository.settings.value.customDownloadTreeUri,
                fileName = item.name,
            )
            destination = destHandle
            copyPartToDestination(partFile, destHandle)
            destination = null
            partFile.delete()

            val completedAt = System.currentTimeMillis()
            val elapsedMs = (completedAt - startedAt).coerceAtLeast(1L)
            val sessionBytes = (downloadedBytes - resumeOffset).coerceAtLeast(0L)
            updateTask(taskId) {
                val finalBytes = when {
                    downloadedBytes > 0L -> downloadedBytes
                    it.totalBytes > 0L -> it.totalBytes
                    else -> it.bytesTransferred
                }
                it.copy(
                    bytesTransferred = finalBytes,
                    totalBytes = if (it.totalBytes > 0L) it.totalBytes else finalBytes,
                    speedBytesPerSec = 0L,
                    averageSpeedBytesPerSec = (sessionBytes * 1000L) / elapsedMs,
                    completedAt = completedAt,
                    status = TransferStatus.COMPLETED,
                )
            }
        } catch (e: CancellationException) {
            destination?.rollback()
            updateTask(taskId) {
                it.copy(
                    status = TransferStatus.CANCELLED,
                    speedBytesPerSec = 0L,
                    completedAt = System.currentTimeMillis(),
                )
            }
        } catch (e: Throwable) {
            destination?.rollback()
            updateTask(taskId) {
                it.copy(
                    status = TransferStatus.FAILED,
                    speedBytesPerSec = 0L,
                    completedAt = System.currentTimeMillis(),
                    errorMessage = e.localizedMessage ?: "下载失败",
                )
            }
        } finally {
            activeJobs.remove(taskId)
            persistHistoryAsync()
        }
    }

    private suspend fun runUpload(
        taskId: String,
        server: SmbServer,
        remoteDirPath: String,
        fileName: String,
        localUri: Uri,
    ): Boolean {
        val startedAt = System.currentTimeMillis()
        updateTask(taskId) { it.copy(status = TransferStatus.RUNNING) }
        var lastBytes = 0L
        var lastTs = startedAt
        var smoothedSpeed = 0L

        return try {
            val expectedSize = _tasks.value.firstOrNull { it.id == taskId }?.totalBytes ?: -1L
            val inputStream = context.contentResolver.openInputStream(localUri)
                ?: throw IllegalStateException("无法读取所选本地文件")
            val uploadedBytes = inputStream.use { input ->
                smbClient.uploadFromStream(
                    server = server,
                    remoteDirPath = remoteDirPath,
                    fileName = fileName,
                    inputStream = input,
                    expectedSizeBytes = expectedSize,
                ) { transferred ->
                    val now = System.currentTimeMillis()
                    val dt = (now - lastTs).coerceAtLeast(1L)
                    if (dt >= SPEED_SAMPLE_MS || smoothedSpeed == 0L) {
                        val instant = ((transferred - lastBytes) * 1000L) / dt
                        smoothedSpeed = if (smoothedSpeed == 0L) {
                            instant.coerceAtLeast(0L)
                        } else {
                            ((smoothedSpeed * 65L + instant.coerceAtLeast(0L) * 35L) / 100L)
                        }
                        lastBytes = transferred
                        lastTs = now
                    }
                    updateTask(taskId) {
                        it.copy(
                            bytesTransferred = transferred,
                            speedBytesPerSec = smoothedSpeed,
                            status = TransferStatus.RUNNING,
                        )
                    }
                }.getOrThrow()
            }
            val completedAt = System.currentTimeMillis()
            val elapsedMs = (completedAt - startedAt).coerceAtLeast(1L)
            updateTask(taskId) {
                it.copy(
                    bytesTransferred = uploadedBytes,
                    totalBytes = if (it.totalBytes >= 0L) it.totalBytes else uploadedBytes,
                    speedBytesPerSec = 0L,
                    averageSpeedBytesPerSec = (uploadedBytes * 1000L) / elapsedMs,
                    completedAt = completedAt,
                    status = TransferStatus.COMPLETED,
                )
            }
            true
        } catch (e: CancellationException) {
            updateTask(taskId) {
                it.copy(
                    status = TransferStatus.CANCELLED,
                    speedBytesPerSec = 0L,
                    completedAt = System.currentTimeMillis(),
                )
            }
            false
        } catch (e: Throwable) {
            updateTask(taskId) {
                it.copy(
                    status = TransferStatus.FAILED,
                    speedBytesPerSec = 0L,
                    completedAt = System.currentTimeMillis(),
                    errorMessage = e.localizedMessage ?: "上传失败",
                )
            }
            false
        } finally {
            activeJobs.remove(taskId)
            persistHistoryAsync()
        }
    }

    private suspend fun copyPartToDestination(partFile: File, destHandle: DownloadDestination) {
        destHandle.outputStream.use { dest ->
            partFile.inputStream().use { src ->
                val buf = ByteArray(256 * 1024)
                while (true) {
                    coroutineContext.ensureActive()
                    val read = src.read(buf)
                    if (read <= 0) break
                    dest.write(buf, 0, read)
                }
            }
            dest.flush()
        }
        destHandle.commit()
    }

    private data class LocalFileMeta(val name: String, val size: Long)

    private fun queryUriMeta(uri: Uri): LocalFileMeta {
        var name = "upload_${System.currentTimeMillis()}"
        var size = -1L
        context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                if (nameIdx >= 0) {
                    cursor.getString(nameIdx)?.takeIf { it.isNotBlank() }?.let { name = it }
                }
                if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) {
                    size = cursor.getLong(sizeIdx)
                }
            }
        }
        return LocalFileMeta(name, size)
    }

    private fun addTask(task: TransferTask) {
        _tasks.update { current ->
            TransferTaskListPolicy.prependTask(current, task, MAX_HISTORY_ITEMS)
        }
    }

    private fun updateTask(taskId: String, transform: (TransferTask) -> TransferTask) {
        _tasks.update { list ->
            list.map { if (it.id == taskId) TransferTaskListPolicy.applyUpdate(it, transform) else it }
        }
    }

    private fun loadHistory(): List<TransferTask> {
        val raw = prefs.getString(KEY_HISTORY, null) ?: return emptyList()
        return runCatching {
            json.decodeFromString<List<TransferTask>>(raw)
                .filter { !it.isActive && !it.isTransientPreview }
                .take(MAX_HISTORY_ITEMS)
        }.getOrDefault(emptyList())
    }

    private fun persistHistoryAsync() {
        val snapshot = _tasks.value
            .filter { !it.isActive && !it.isTransientPreview }
            .take(MAX_HISTORY_ITEMS)
        scope.launch {
            runCatching {
                prefs.edit().putString(KEY_HISTORY, json.encodeToString(snapshot)).apply()
            }
        }
    }

    companion object {
        private const val PREFS_NAME = "qingzhou_transfer_history"
        private const val KEY_HISTORY = "history_v1"
        private const val MAX_HISTORY_ITEMS = 50
        private const val MAX_CONCURRENT_TRANSFERS = 3
        private const val SPEED_SAMPLE_MS = 320L
    }
}
