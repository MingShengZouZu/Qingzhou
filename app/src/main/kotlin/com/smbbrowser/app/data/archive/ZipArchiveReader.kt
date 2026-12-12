package com.smbbrowser.app.data.archive

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.DocumentsContract
import android.provider.MediaStore
import com.smbbrowser.app.data.model.FileCategory
import com.smbbrowser.app.data.model.SmbFileItem
import com.smbbrowser.app.data.model.SmbServer
import com.smbbrowser.app.data.smb.SmbSeekableHandle
import com.smbbrowser.app.data.smb.SmbClientManager
import com.smbbrowser.app.data.smb.SmbPathUtils
import com.smbbrowser.app.data.storage.AppSettingsRepository
import com.smbbrowser.app.data.transfer.TransferManager
import com.smbbrowser.plugin.sdk.ArchiveExtractCallback
import com.smbbrowser.plugin.sdk.ArchivePluginService
import com.smbbrowser.plugin.sdk.PluginArchiveEntry
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.channels.ClosedChannelException
import java.nio.channels.NonWritableChannelException
import java.nio.channels.SeekableByteChannel
import java.nio.charset.Charset
import java.nio.charset.CodingErrorAction
import java.util.zip.Inflater
import java.util.zip.InflaterInputStream
import kotlin.coroutines.coroutineContext

data class ZipEntryMeta(
    val path: String,
    val name: String,
    val isDirectory: Boolean,
    val compressionMethod: Int,
    val compressedSize: Long,
    val uncompressedSize: Long,
    val localHeaderOffset: Long,
    val isEncrypted: Boolean,
) {
    val category: FileCategory
        get() = SmbFileItem(
            name = name,
            path = path,
            isDirectory = isDirectory,
            size = uncompressedSize,
            lastModifiedMillis = 0L,
        ).category
}

data class ZipDisplayNode(
    val name: String,
    val path: String,
    val isDirectory: Boolean,
    val childCount: Int = 0,
    val entry: ZipEntryMeta? = null,
)

data class ZipExtractProgress(
    val completedFiles: Int,
    val totalFiles: Int,
    val currentFileName: String,
    val bytesProcessed: Long = 0L,
    val totalBytes: Long = -1L,
    val speedBytesPerSec: Long = 0L,
) {
    val fraction: Float
        get() = when {
            totalBytes > 0L -> (bytesProcessed.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)
            totalFiles > 0 -> (completedFiles.toFloat() / totalFiles.toFloat()).coerceIn(0f, 1f)
            else -> 0f
        }
}

data class ArchiveCacheProgress(
    val downloadedBytes: Long,
    val totalBytes: Long,
    val speedBytesPerSec: Long = 0L,
) {
    val fraction: Float
        get() = if (totalBytes > 0L) (downloadedBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f) else 0f
}

data class ZipExtractResult(
    val extractedCount: Int,
    val skippedEncryptedCount: Int,
    val destinationLabel: String,
)

class ZipArchiveReader(
    private val context: Context,
    private val smbClient: SmbClientManager,
    private val settingsRepository: AppSettingsRepository,
    private val transferManager: TransferManager? = null,
    private val archivePluginProvider: () -> ArchivePluginService? = { null },
) {
    suspend fun readEntries(
        server: SmbServer,
        item: SmbFileItem,
        onCacheProgress: ((ArchiveCacheProgress) -> Unit)? = null,
    ): Result<List<ZipEntryMeta>> =
        withContext(Dispatchers.IO) {
            runCatching {
                if (item.isZip) {
                    val handle = smbClient.openSeekableFile(server, item.path)
                    handle.use { file ->
                        parseCentralDirectory(file)
                    }
                } else {
                    val plugin = archivePluginProvider()
                        ?: throw IllegalStateException("请先在「插件中心」安装多格式压缩包扩展插件")
                    val pluginEntries = if (plugin.supportsSeekableStreaming(item.name)) {
                        val handle = smbClient.openSeekableFile(server, item.path)
                        SmbSeekableByteChannel(handle).use { channel ->
                            plugin.listEntriesSeekable(channel, item.name)
                        }
                    } else {
                        val localFile = ensureCachedArchiveFile(server, item, onCacheProgress)
                        plugin.listEntries(localFile, item.name)
                    }
                    pluginEntries.map { e ->
                        ZipEntryMeta(
                            path = e.path,
                            name = e.name,
                            isDirectory = e.isDirectory,
                            compressionMethod = METHOD_STORED,
                            compressedSize = e.uncompressedSize,
                            uncompressedSize = e.uncompressedSize,
                            localHeaderOffset = 0L,
                            isEncrypted = e.isEncrypted,
                        )
                    }
                }
            }
        }

    private suspend fun ensureCachedArchiveFile(
        server: SmbServer,
        item: SmbFileItem,
        onCacheProgress: ((ArchiveCacheProgress) -> Unit)? = null,
    ): File {
        val tm = transferManager
            ?: throw IllegalStateException("未配置缓存管理器，无法读取 ${item.name}")
        return tm.downloadToCacheForOpen(server, item) { downloaded, total, speed ->
            onCacheProgress?.invoke(ArchiveCacheProgress(downloaded, total, speed))
        }.getOrThrow()
    }

    suspend fun extractSingleEntry(
        server: SmbServer,
        archiveItem: SmbFileItem,
        entry: ZipEntryMeta,
    ): Result<ZipExtractResult> = withContext(Dispatchers.IO) {
        runCatching {
            if (entry.isEncrypted) {
                throw IllegalStateException("该文件已加密，暂不支持内置解压加密压缩包")
            }
            if (entry.compressionMethod != METHOD_STORED && entry.compressionMethod != METHOD_DEFLATED) {
                throw IllegalStateException("不支持的压缩算法（Method ${entry.compressionMethod}）")
            }
            val destLabel = currentDownloadLabel("")
            val runningJob = coroutineContext[Job]
            val tracker = transferManager?.startTrackedDownload(
                fileName = entry.name,
                serverName = server.name,
                remotePath = "${archiveItem.path}!/${entry.path}",
                destinationLabel = destLabel,
                totalBytes = entry.uncompressedSize.coerceAtLeast(-1L),
                onCancel = { runningJob?.cancel() },
            )
            var copiedTotal = 0L
            try {
                val (os, mediaUri) = openOutputStream(
                    relativeSubDir = "",
                    fileName = entry.name,
                    dirCache = mutableMapOf(),
                )
                try {
                    if (archiveItem.isZip) {
                        val handle = smbClient.openSeekableFile(server, archiveItem.path)
                        handle.use { file ->
                            BufferedOutputStream(os, 256 * 1024).use { output ->
                                copiedTotal = streamEntryToOutput(
                                    file = file,
                                    entry = entry,
                                    output = output,
                                    isCancelled = { tracker?.isCancelled == true || runningJob?.isActive == false },
                                ) { written ->
                                    tracker?.reportProgress(written)
                                }
                            }
                        }
                    } else {
                        val plugin = archivePluginProvider()
                            ?: throw IllegalStateException("请先在「插件中心」安装多格式压缩包扩展插件")
                        if (plugin.supportsSeekableStreaming(archiveItem.name)) {
                            val handle = smbClient.openSeekableFile(server, archiveItem.path)
                            SmbSeekableByteChannel(handle).use { channel ->
                                BufferedOutputStream(os, 256 * 1024).use { output ->
                                    copiedTotal = plugin.extractSingleSeekable(
                                        channel = channel,
                                        fileName = archiveItem.name,
                                        targetPath = entry.path,
                                        output = output,
                                        isCancelled = { tracker?.isCancelled == true || runningJob?.isActive == false },
                                    ) { written ->
                                        tracker?.reportProgress(written)
                                    }
                                }
                            }
                        } else {
                            val localFile = ensureCachedArchiveFile(server, archiveItem)
                            BufferedOutputStream(os, 256 * 1024).use { output ->
                                copiedTotal = plugin.extractSingle(
                                    localFile = localFile,
                                    fileName = archiveItem.name,
                                    targetPath = entry.path,
                                    output = output,
                                    isCancelled = { tracker?.isCancelled == true || runningJob?.isActive == false },
                                ) { written ->
                                    tracker?.reportProgress(written)
                                }
                            }
                        }
                    }
                    finalizeMediaStore(mediaUri)
                } catch (t: Throwable) {
                    cleanupMediaStore(mediaUri)
                    throw t
                }
                tracker?.complete(copiedTotal)
            } catch (t: Throwable) {
                tracker?.fail(t.localizedMessage, cancelled = t is CancellationException || tracker.isCancelled)
                throw t
            }
            ZipExtractResult(
                extractedCount = 1,
                skippedEncryptedCount = 0,
                destinationLabel = destLabel,
            )
        }
    }

    suspend fun extractAll(
        server: SmbServer,
        archiveItem: SmbFileItem,
        entries: List<ZipEntryMeta>,
        onProgress: (ZipExtractProgress) -> Unit = {},
    ): Result<ZipExtractResult> = withContext(Dispatchers.IO) {
        runCatching {
            val fileEntries = entries.filter { !it.isDirectory }
            if (fileEntries.isEmpty()) {
                throw IllegalStateException("压缩包内没有可解压的文件")
            }
            val folderName = sanitizeSegment(
                if (archiveItem.isZip) {
                    archiveItem.name.substringBeforeLast('.', archiveItem.name)
                } else {
                    archivePluginProvider()?.stripArchiveExtension(archiveItem.name)
                        ?: archiveItem.name.substringBeforeLast('.', archiveItem.name)
                },
            ).ifBlank { "Archive" }
            val dirCache = mutableMapOf<String, Uri>()
            var extracted = 0
            var skippedEncrypted = 0
            val totalUncompressedBytes = fileEntries
                .filter { !it.isEncrypted }
                .sumOf { it.uncompressedSize.coerceAtLeast(0L) }
            val destLabel = currentDownloadLabel(folderName)
            val runningJob = coroutineContext[Job]
            val tracker = transferManager?.startTrackedDownload(
                fileName = "${archiveItem.name} (解压 ${fileEntries.size} 项)",
                serverName = server.name,
                remotePath = archiveItem.path,
                destinationLabel = destLabel,
                totalBytes = if (totalUncompressedBytes > 0L) totalUncompressedBytes else -1L,
                onCancel = { runningJob?.cancel() },
            )
            var cumulativeBytes = 0L
            var lastSpeedTs = System.currentTimeMillis()
            var lastSpeedBytes = 0L
            var smoothedSpeed = 0L

            fun emitProgress(completed: Int, currentName: String, processedBytes: Long) {
                val now = System.currentTimeMillis()
                val dt = (now - lastSpeedTs).coerceAtLeast(1L)
                if (dt >= 300L || smoothedSpeed == 0L) {
                    val instant = ((processedBytes - lastSpeedBytes) * 1000L) / dt
                    smoothedSpeed = if (smoothedSpeed == 0L) {
                        instant.coerceAtLeast(0L)
                    } else {
                        (smoothedSpeed * 65L + instant.coerceAtLeast(0L) * 35L) / 100L
                    }
                    lastSpeedBytes = processedBytes
                    lastSpeedTs = now
                }
                onProgress(
                    ZipExtractProgress(
                        completedFiles = completed,
                        totalFiles = fileEntries.size,
                        currentFileName = currentName,
                        bytesProcessed = processedBytes,
                        totalBytes = if (totalUncompressedBytes > 0L) totalUncompressedBytes else -1L,
                        speedBytesPerSec = smoothedSpeed,
                    ),
                )
            }

            try {
                if (archiveItem.isZip) {
                    val handle = smbClient.openSeekableFile(server, archiveItem.path)
                    handle.use { file ->
                        fileEntries.forEachIndexed { index, entry ->
                            coroutineContext.ensureActive()
                            if (tracker?.isCancelled == true) throw CancellationException("已取消解压")
                            emitProgress(index, entry.name, cumulativeBytes)
                            if (entry.isEncrypted ||
                                (entry.compressionMethod != METHOD_STORED && entry.compressionMethod != METHOD_DEFLATED)
                            ) {
                                skippedEncrypted++
                                return@forEachIndexed
                            }
                            val parentInZip = entry.path.substringBeforeLast('/', "")
                            val subDir = if (parentInZip.isBlank()) folderName else "$folderName/$parentInZip"
                            val (os, mediaUri) = openOutputStream(
                                relativeSubDir = subDir,
                                fileName = entry.name,
                                dirCache = dirCache,
                            )
                            try {
                                val baseOffset = cumulativeBytes
                                var entryBytes = 0L
                                BufferedOutputStream(os, 256 * 1024).use { output ->
                                    entryBytes = streamEntryToOutput(
                                        file = file,
                                        entry = entry,
                                        output = output,
                                        isCancelled = { tracker?.isCancelled == true || runningJob?.isActive == false },
                                    ) { written ->
                                        val nowBytes = baseOffset + written
                                        tracker?.reportProgress(nowBytes)
                                        emitProgress(index, entry.name, nowBytes)
                                    }
                                }
                                cumulativeBytes = baseOffset + entryBytes
                                tracker?.reportProgress(cumulativeBytes)
                                emitProgress(index + 1, entry.name, cumulativeBytes)
                                finalizeMediaStore(mediaUri)
                                extracted++
                            } catch (t: Throwable) {
                                cleanupMediaStore(mediaUri)
                                throw t
                            }
                        }
                    }
                } else {
                    val plugin = archivePluginProvider()
                        ?: throw IllegalStateException("请先在「插件中心」安装多格式压缩包扩展插件")
                    val pendingUris = HashMap<String, Uri?>()
                    val callback = object : ArchiveExtractCallback {
                        override fun isCancelled(): Boolean =
                            tracker?.isCancelled == true || runningJob?.isActive == false

                        override fun openOutput(entry: PluginArchiveEntry): OutputStream {
                            val parentInArc = entry.path.substringBeforeLast('/', "")
                            val subDir = if (parentInArc.isBlank()) folderName else "$folderName/$parentInArc"
                            val (os, uri) = openOutputStream(
                                relativeSubDir = subDir,
                                fileName = entry.name,
                                dirCache = dirCache,
                            )
                            pendingUris[entry.path] = uri
                            return os
                        }

                        override fun finalizeEntry(entry: PluginArchiveEntry, success: Boolean) {
                            val uri = pendingUris.remove(entry.path)
                            if (success) finalizeMediaStore(uri) else cleanupMediaStore(uri)
                        }

                        override fun onEntryStart(index: Int, entry: PluginArchiveEntry, cumulativeBytes: Long) {
                            emitProgress(index, entry.name, cumulativeBytes)
                        }

                        override fun onEntryProgress(index: Int, entry: PluginArchiveEntry, cumulativeBytes: Long) {
                            tracker?.reportProgress(cumulativeBytes)
                            emitProgress(index, entry.name, cumulativeBytes)
                        }

                        override fun onEntryDone(completedCount: Int, entry: PluginArchiveEntry, cumulativeBytes: Long) {
                            tracker?.reportProgress(cumulativeBytes)
                            emitProgress(completedCount, entry.name, cumulativeBytes)
                        }
                    }
                    val (extCount, skipCount) = if (plugin.supportsSeekableStreaming(archiveItem.name)) {
                        val handle = smbClient.openSeekableFile(server, archiveItem.path)
                        SmbSeekableByteChannel(handle).use { channel ->
                            plugin.extractAllSeekable(channel, archiveItem.name, callback)
                        }
                    } else {
                        val localFile = ensureCachedArchiveFile(server, archiveItem)
                        plugin.extractAll(localFile, archiveItem.name, callback)
                    }
                    extracted = extCount
                    skippedEncrypted = skipCount
                }
                tracker?.complete(cumulativeBytes)
            } catch (t: Throwable) {
                tracker?.fail(t.localizedMessage, cancelled = t is CancellationException || tracker.isCancelled)
                throw t
            }
            emitProgress(fileEntries.size, "", cumulativeBytes)
            ZipExtractResult(
                extractedCount = extracted,
                skippedEncryptedCount = skippedEncrypted,
                destinationLabel = currentDownloadLabel(folderName),
            )
        }
    }

    private fun streamEntryToOutput(
        file: SmbSeekableHandle,
        entry: ZipEntryMeta,
        output: OutputStream,
        isCancelled: () -> Boolean = { false },
        onBytesCopied: (Long) -> Unit = {},
    ): Long {
        val header = ByteArray(30)
        readExact(file, entry.localHeaderOffset, header, 0, 30)
        val bb = ByteBuffer.wrap(header).order(ByteOrder.LITTLE_ENDIAN)
        val sig = bb.int
        if (sig != SIG_LOCAL_FILE_HEADER) {
            throw IllegalStateException("无效的 ZIP 本地文件头")
        }
        val nameLen = bb.getShort(26).toInt() and 0xFFFF
        val extraLen = bb.getShort(28).toInt() and 0xFFFF
        val dataOffset = entry.localHeaderOffset + 30L + nameLen + extraLen

        if (entry.compressedSize == 0L && entry.uncompressedSize == 0L) return 0L

        val rawStream = BoundedSeekableInputStream(file, dataOffset, entry.compressedSize)
        val sourceStream: InputStream = when (entry.compressionMethod) {
            METHOD_STORED -> rawStream
            METHOD_DEFLATED -> InflaterInputStream(rawStream, Inflater(true), 64 * 1024)
            else -> throw IllegalStateException("不支持的压缩算法：${entry.compressionMethod}")
        }
        val buffer = ByteArray(256 * 1024)
        var total = 0L
        var lastReport = 0L
        sourceStream.use { input ->
            while (true) {
                if (isCancelled()) throw CancellationException("用户已取消")
                val read = input.read(buffer)
                if (read <= 0) break
                output.write(buffer, 0, read)
                total += read
                val now = System.currentTimeMillis()
                if (now - lastReport >= 180L) {
                    onBytesCopied(total)
                    lastReport = now
                }
            }
        }
        output.flush()
        onBytesCopied(total)
        return total
    }

    private fun parseCentralDirectory(file: SmbSeekableHandle): List<ZipEntryMeta> {
        return parseCentralDirectoryFromSource(file.fileSize) { offset, dst, dstOff, length ->
            file.readAt(offset, dst, dstOff, length)
        }
    }

    private fun openOutputStream(
        relativeSubDir: String,
        fileName: String,
        dirCache: MutableMap<String, Uri>,
    ): Pair<OutputStream, Uri?> {
        val safeName = sanitizeSegment(fileName).ifBlank { "file" }
        val cleanSub = relativeSubDir.split('/')
            .map { sanitizeSegment(it) }
            .filter { it.isNotBlank() }
            .joinToString("/")

        val customTreeStr = settingsRepository.settings.value.customDownloadTreeUri
        if (!customTreeStr.isNullOrBlank()) {
            val treeUri = Uri.parse(customTreeStr)
            val parentDocUri = resolveOrCreateSafDir(treeUri, cleanSub, dirCache)
            val createdUri = DocumentsContract.createDocument(
                context.contentResolver,
                parentDocUri,
                SmbPathUtils.guessMimeType(safeName),
                safeName,
            ) ?: throw IllegalStateException("无法在自定义下载目录创建文件，请重新授权下载目录")
            val os = context.contentResolver.openOutputStream(createdUri)
                ?: throw IllegalStateException("无法打开自定义目录输出流")
            return os to null
        }

        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val relPath = if (cleanSub.isEmpty()) {
                "${Environment.DIRECTORY_DOWNLOADS}/Qingzhou"
            } else {
                "${Environment.DIRECTORY_DOWNLOADS}/Qingzhou/$cleanSub"
            }
            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, safeName)
                put(MediaStore.Downloads.MIME_TYPE, SmbPathUtils.guessMimeType(safeName))
                put(MediaStore.Downloads.RELATIVE_PATH, relPath)
                put(MediaStore.Downloads.IS_PENDING, 1)
            }
            val uri = context.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                ?: throw IllegalStateException("无法在系统下载目录创建文件")
            val os = context.contentResolver.openOutputStream(uri)
                ?: throw IllegalStateException("无法打开下载输出流")
            os to uri
        } else {
            val baseDir = File(
                context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: context.filesDir,
                if (cleanSub.isEmpty()) "Qingzhou" else "Qingzhou/$cleanSub",
            ).apply { mkdirs() }
            val outFile = uniqueFile(baseDir, safeName)
            FileOutputStream(outFile) to null
        }
    }

    private fun resolveOrCreateSafDir(
        treeUri: Uri,
        cleanSub: String,
        cache: MutableMap<String, Uri>,
    ): Uri {
        val rootDocId = DocumentsContract.getTreeDocumentId(treeUri)
        val rootDocUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, rootDocId)
        if (cleanSub.isEmpty()) return rootDocUri
        cache[cleanSub]?.let { return it }

        var currentUri = rootDocUri
        var currentDocId = rootDocId
        var accPath = ""
        for (segment in cleanSub.split('/')) {
            accPath = if (accPath.isEmpty()) segment else "$accPath/$segment"
            val cached = cache[accPath]
            if (cached != null) {
                currentUri = cached
                currentDocId = DocumentsContract.getDocumentId(cached)
                continue
            }
            val existing = findSafChildDir(treeUri, currentDocId, segment)
            val nextUri = existing ?: DocumentsContract.createDocument(
                context.contentResolver,
                currentUri,
                DocumentsContract.Document.MIME_TYPE_DIR,
                segment,
            ) ?: throw IllegalStateException("无法在自定义目录创建子文件夹：$segment")
            cache[accPath] = nextUri
            currentUri = nextUri
            currentDocId = DocumentsContract.getDocumentId(nextUri)
        }
        return currentUri
    }

    private fun findSafChildDir(treeUri: Uri, parentDocId: String, name: String): Uri? {
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentDocId)
        val projection = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE,
        )
        return runCatching {
            context.contentResolver.query(childrenUri, projection, null, null, null)?.use { c ->
                while (c.moveToNext()) {
                    val docId = c.getString(0)
                    val displayName = c.getString(1)
                    val mime = c.getString(2)
                    if (displayName == name && mime == DocumentsContract.Document.MIME_TYPE_DIR) {
                        return@use DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
                    }
                }
                null
            }
        }.getOrNull()
    }

    private fun finalizeMediaStore(mediaUri: Uri?) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && mediaUri != null) {
            val doneValues = ContentValues().apply {
                put(MediaStore.Downloads.IS_PENDING, 0)
            }
            context.contentResolver.update(mediaUri, doneValues, null, null)
        }
    }

    private fun cleanupMediaStore(mediaUri: Uri?) {
        if (mediaUri != null) {
            runCatching { context.contentResolver.delete(mediaUri, null, null) }
        }
    }

    private fun currentDownloadLabel(subFolder: String): String {
        val custom = settingsRepository.settings.value.customDownloadTreeUri
        val base = if (!custom.isNullOrBlank()) "自定义下载目录" else "Download/SMBBrowser"
        return if (subFolder.isBlank()) base else "$base/$subFolder"
    }

    private fun uniqueFile(dir: File, fileName: String): File {
        var candidate = File(dir, fileName)
        if (!candidate.exists()) return candidate
        val base = fileName.substringBeforeLast('.', fileName)
        val ext = fileName.substringAfterLast('.', "")
        var idx = 1
        while (candidate.exists()) {
            val name = if (ext.isNotEmpty() && base != fileName) "$base ($idx).$ext" else "$fileName ($idx)"
            candidate = File(dir, name)
            idx++
        }
        return candidate
    }

    private class BoundedSeekableInputStream(
        private val file: SmbSeekableHandle,
        startOffset: Long,
        private val length: Long,
    ) : InputStream() {
        private var pos = startOffset
        private val end = startOffset + length
        private val single = ByteArray(1)

        override fun read(): Int {
            val n = read(single, 0, 1)
            return if (n == -1) -1 else single[0].toInt() and 0xFF
        }

        override fun read(b: ByteArray, off: Int, len: Int): Int {
            if (pos >= end) return -1
            val toRead = minOf(len.toLong(), end - pos).toInt()
            val n = file.readAt(pos, b, off, toRead)
            if (n <= 0) return -1
            pos += n
            return n
        }
    }

    companion object {
        private const val SIG_LOCAL_FILE_HEADER = 0x04034B50
        private const val SIG_CENTRAL_DIR_HEADER = 0x02014B50
        private const val SIG_ZIP64_EOCD = 0x06064B50
        private const val METHOD_STORED = 0
        private const val METHOD_DEFLATED = 8
        private const val MAX_CD_BYTES = 24L * 1024L * 1024L

        fun buildDirectoryListing(
            entries: List<ZipEntryMeta>,
            currentDir: String,
        ): List<ZipDisplayNode> {
            val cleanDir = currentDir.trim('/')
            val prefix = if (cleanDir.isEmpty()) "" else "$cleanDir/"

            val childFolders = linkedMapOf<String, MutableSet<String>>()
            val childFiles = mutableListOf<ZipDisplayNode>()

            for (entry in entries) {
                if (prefix.isNotEmpty() && !entry.path.startsWith(prefix)) continue
                val rest = entry.path.removePrefix(prefix)
                if (rest.isEmpty()) continue
                val slashIdx = rest.indexOf('/')
                if (slashIdx >= 0) {
                    val folderName = rest.substring(0, slashIdx)
                    val folderPath = if (cleanDir.isEmpty()) folderName else "$cleanDir/$folderName"
                    val set = childFolders.getOrPut(folderPath) { mutableSetOf() }
                    val subRest = rest.substring(slashIdx + 1)
                    if (subRest.isNotEmpty()) {
                        set.add(subRest.substringBefore('/'))
                    }
                } else if (entry.isDirectory) {
                    val folderPath = if (cleanDir.isEmpty()) rest else "$cleanDir/$rest"
                    childFolders.getOrPut(folderPath) { mutableSetOf() }
                } else {
                    childFiles += ZipDisplayNode(
                        name = entry.name,
                        path = entry.path,
                        isDirectory = false,
                        entry = entry,
                    )
                }
            }

            val folderNodes = childFolders.entries.map { (path, children) ->
                ZipDisplayNode(
                    name = path.substringAfterLast('/'),
                    path = path,
                    isDirectory = true,
                    childCount = children.size,
                )
            }.sortedBy { it.name.lowercase() }

            val sortedFiles = childFiles.sortedBy { it.name.lowercase() }
            return folderNodes + sortedFiles
        }

        internal fun sanitizeEntryPath(raw: String): String {
            return raw.replace('\\', '/')
                .split('/')
                .map { it.trim() }
                .filter { it.isNotEmpty() && it != "." && it != ".." }
                .joinToString("/")
        }

        private fun sanitizeSegment(raw: String): String {
            return raw.replace(Regex("[\\\\/:*?\"<>|]"), "_").trim().trim('.')
        }

        private fun decodeEntryName(bytes: ByteArray, offset: Int, len: Int, isUtf8: Boolean): String {
            if (len <= 0) return ""
            if (isUtf8) return String(bytes, offset, len, Charsets.UTF_8)
            val utf8Decoder = Charsets.UTF_8.newDecoder()
                .onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT)
            return runCatching {
                utf8Decoder.decode(ByteBuffer.wrap(bytes, offset, len)).toString()
            }.getOrElse {
                runCatching {
                    String(bytes, offset, len, Charset.forName("GBK"))
                }.getOrElse {
                    String(bytes, offset, len, Charsets.ISO_8859_1)
                }
            }
        }

        private fun readExact(file: SmbSeekableHandle, offset: Long, dst: ByteArray, dstOff: Int, length: Int) {
            readExactFromSource(offset, dst, dstOff, length) { pos, buf, off, len ->
                file.readAt(pos, buf, off, len)
            }
        }

        internal fun parseCentralDirectoryFromSource(
            fileSize: Long,
            readAt: (offset: Long, dst: ByteArray, dstOff: Int, length: Int) -> Int,
        ): List<ZipEntryMeta> {
            if (fileSize < 22L) {
                throw IllegalStateException("文件过小，不是有效的 ZIP 压缩包")
            }
            val searchSize = minOf(fileSize, 65_557L).toInt()
            val tailOffset = fileSize - searchSize
            val tail = ByteArray(searchSize)
            readExactFromSource(tailOffset, tail, 0, searchSize, readAt)

            var eocdPos = -1
            for (i in searchSize - 22 downTo 0) {
                if (tail[i] == 0x50.toByte() &&
                    tail[i + 1] == 0x4B.toByte() &&
                    tail[i + 2] == 0x05.toByte() &&
                    tail[i + 3] == 0x06.toByte()
                ) {
                    val commentLen = (tail[i + 20].toInt() and 0xFF) or ((tail[i + 21].toInt() and 0xFF) shl 8)
                    if (i + 22 + commentLen == searchSize) {
                        eocdPos = i
                        break
                    }
                }
            }
            if (eocdPos < 0) {
                throw IllegalStateException("未找到 ZIP 目录索引，文件可能损坏或不是标准 ZIP 格式")
            }

            val eocd = ByteBuffer.wrap(tail, eocdPos, 22).slice().order(ByteOrder.LITTLE_ENDIAN)
            var cdSize = eocd.getInt(12).toLong() and 0xFFFF_FFFFL
            var cdOffset = eocd.getInt(16).toLong() and 0xFFFF_FFFFL

            // Basic ZIP64 EOCD locator support for >4GB archives
            if (cdOffset == 0xFFFF_FFFFL || cdSize == 0xFFFF_FFFFL) {
                val locatorPos = eocdPos - 20
                if (locatorPos >= 0 &&
                    tail[locatorPos] == 0x50.toByte() &&
                    tail[locatorPos + 1] == 0x4B.toByte() &&
                    tail[locatorPos + 2] == 0x06.toByte() &&
                    tail[locatorPos + 3] == 0x07.toByte()
                ) {
                    val locBuf = ByteBuffer.wrap(tail, locatorPos, 20).slice().order(ByteOrder.LITTLE_ENDIAN)
                    val zip64EocdOffset = locBuf.getLong(8)
                    if (zip64EocdOffset in 0 until fileSize - 56) {
                        val z64 = ByteArray(56)
                        readExactFromSource(zip64EocdOffset, z64, 0, 56, readAt)
                        val z64Buf = ByteBuffer.wrap(z64).order(ByteOrder.LITTLE_ENDIAN)
                        if (z64Buf.int == SIG_ZIP64_EOCD) {
                            cdSize = z64Buf.getLong(40)
                            cdOffset = z64Buf.getLong(48)
                        }
                    }
                }
            }

            if (cdSize == 0L) return emptyList()
            if (cdSize < 0L || cdSize > MAX_CD_BYTES || cdOffset < 0L || cdOffset + cdSize > fileSize) {
                throw IllegalStateException("ZIP 目录索引超出范围或体积过大")
            }

            val cdBytes = ByteArray(cdSize.toInt())
            readExactFromSource(cdOffset, cdBytes, 0, cdBytes.size, readAt)
            val buf = ByteBuffer.wrap(cdBytes).order(ByteOrder.LITTLE_ENDIAN)

            val entries = mutableListOf<ZipEntryMeta>()
            var offset = 0
            while (offset + 46 <= cdBytes.size) {
                if (buf.getInt(offset) != SIG_CENTRAL_DIR_HEADER) break
                val flags = buf.getShort(offset + 8).toInt() and 0xFFFF
                val method = buf.getShort(offset + 10).toInt() and 0xFFFF
                var compressedSize = buf.getInt(offset + 20).toLong() and 0xFFFF_FFFFL
                var uncompressedSize = buf.getInt(offset + 24).toLong() and 0xFFFF_FFFFL
                val nameLen = buf.getShort(offset + 28).toInt() and 0xFFFF
                val extraLen = buf.getShort(offset + 30).toInt() and 0xFFFF
                val commentLen = buf.getShort(offset + 32).toInt() and 0xFFFF
                var localHeaderOffset = buf.getInt(offset + 42).toLong() and 0xFFFF_FFFFL

                val nameStart = offset + 46
                val extraStart = nameStart + nameLen
                val nextOffset = extraStart + extraLen + commentLen
                if (nextOffset > cdBytes.size) break

                val isUtf8 = (flags and 0x0800) != 0
                val isEncrypted = (flags and 0x0001) != 0
                val rawName = decodeEntryName(cdBytes, nameStart, nameLen, isUtf8)

                if (compressedSize == 0xFFFF_FFFFL || uncompressedSize == 0xFFFF_FFFFL || localHeaderOffset == 0xFFFF_FFFFL) {
                    var ex = extraStart
                    val exEnd = extraStart + extraLen
                    while (ex + 4 <= exEnd) {
                        val tag = buf.getShort(ex).toInt() and 0xFFFF
                        val size = buf.getShort(ex + 2).toInt() and 0xFFFF
                        if (tag == 0x0001 && ex + 4 + size <= exEnd) {
                            var p = ex + 4
                            if (uncompressedSize == 0xFFFF_FFFFL && p + 8 <= ex + 4 + size) {
                                uncompressedSize = buf.getLong(p)
                                p += 8
                            }
                            if (compressedSize == 0xFFFF_FFFFL && p + 8 <= ex + 4 + size) {
                                compressedSize = buf.getLong(p)
                                p += 8
                            }
                            if (localHeaderOffset == 0xFFFF_FFFFL && p + 8 <= ex + 4 + size) {
                                localHeaderOffset = buf.getLong(p)
                            }
                            break
                        }
                        ex += 4 + size
                    }
                }

                val isDir = rawName.endsWith("/") || rawName.endsWith("\\")
                val sanitized = sanitizeEntryPath(rawName)
                if (sanitized.isNotEmpty() && !sanitized.startsWith("__MACOSX/")) {
                    val baseName = sanitized.substringAfterLast('/')
                    if (baseName.isNotEmpty()) {
                        entries += ZipEntryMeta(
                            path = sanitized,
                            name = baseName,
                            isDirectory = isDir,
                            compressionMethod = method,
                            compressedSize = compressedSize,
                            uncompressedSize = uncompressedSize,
                            localHeaderOffset = localHeaderOffset,
                            isEncrypted = isEncrypted,
                        )
                    }
                }
                offset = nextOffset
            }
            return entries
        }

        private fun readExactFromSource(
            offset: Long,
            dst: ByteArray,
            dstOff: Int,
            length: Int,
            readAt: (offset: Long, dst: ByteArray, dstOff: Int, length: Int) -> Int,
        ) {
            var readTotal = 0
            while (readTotal < length) {
                val n = readAt(offset + readTotal, dst, dstOff + readTotal, length - readTotal)
                if (n <= 0) {
                    throw IllegalStateException("读取压缩包数据时遇到意外文件末尾")
                }
                readTotal += n
            }
        }
    }
}

/**
 * Buffered read-only SeekableByteChannel over SmbSeekableHandle so formats with tail headers
 * (such as 7Z via Apache Commons Compress SevenZFile) can list & extract remotely without
 * downloading the entire archive first.
 */
internal class SmbSeekableByteChannel(
    private val handle: SmbSeekableHandle,
    private val bufferSize: Int = 128 * 1024,
) : SeekableByteChannel {

    private var pos: Long = 0L
    private var open: Boolean = true
    private val buf = ByteArray(bufferSize)
    private var bufStart: Long = -1L
    private var bufLen: Int = 0

    override fun isOpen(): Boolean = open

    override fun close() {
        if (open) {
            open = false
            handle.close()
        }
    }

    override fun position(): Long {
        ensureOpen()
        return pos
    }

    override fun position(newPosition: Long): SeekableByteChannel {
        ensureOpen()
        require(newPosition >= 0L) { "Negative position: $newPosition" }
        pos = newPosition
        return this
    }

    override fun size(): Long {
        ensureOpen()
        return handle.fileSize
    }

    override fun read(dst: ByteBuffer): Int {
        ensureOpen()
        val remaining = dst.remaining()
        if (remaining == 0) return 0
        if (pos >= handle.fileSize) return -1

        var totalRead = 0
        while (dst.hasRemaining() && pos < handle.fileSize) {
            // Serve from read-ahead buffer if hit
            if (bufStart >= 0L && pos >= bufStart && pos < bufStart + bufLen) {
                val offInBuf = (pos - bufStart).toInt()
                val avail = bufLen - offInBuf
                val toCopy = minOf(avail, dst.remaining())
                dst.put(buf, offInBuf, toCopy)
                pos += toCopy
                totalRead += toCopy
                continue
            }

            // Large direct read if caller asks for >= bufferSize
            val want = dst.remaining()
            if (want >= bufferSize && dst.hasArray()) {
                val maxRead = minOf(want.toLong(), handle.fileSize - pos).toInt()
                val n = handle.readAt(pos, dst.array(), dst.arrayOffset() + dst.position(), maxRead)
                if (n <= 0) break
                dst.position(dst.position() + n)
                pos += n
                totalRead += n
                continue
            }

            // Refill read-ahead buffer from current pos
            val toFetch = minOf(bufferSize.toLong(), handle.fileSize - pos).toInt()
            val fetched = handle.readAt(pos, buf, 0, toFetch)
            if (fetched <= 0) break
            bufStart = pos
            bufLen = fetched
        }
        return if (totalRead == 0) -1 else totalRead
    }

    override fun write(src: ByteBuffer): Int = throw NonWritableChannelException()

    override fun truncate(size: Long): SeekableByteChannel = throw NonWritableChannelException()

    private fun ensureOpen() {
        if (!open) throw ClosedChannelException()
    }
}
