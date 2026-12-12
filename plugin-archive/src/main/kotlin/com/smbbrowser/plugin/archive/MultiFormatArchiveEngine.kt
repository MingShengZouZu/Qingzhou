package com.smbbrowser.plugin.archive

import android.net.Uri
import com.github.junrar.Archive
import com.github.junrar.exception.UnsupportedRarEncryptedException
import com.github.junrar.exception.UnsupportedRarV5Exception
import java.util.concurrent.CancellationException
import org.apache.commons.compress.PasswordRequiredException
import org.apache.commons.compress.archivers.sevenz.SevenZFile
import org.apache.commons.compress.archivers.tar.TarArchiveInputStream
import org.apache.commons.compress.compressors.bzip2.BZip2CompressorInputStream
import org.apache.commons.compress.compressors.gzip.GzipCompressorInputStream
import org.apache.commons.compress.compressors.xz.XZCompressorInputStream
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.InputStream
import java.io.OutputStream
import java.nio.channels.SeekableByteChannel
import java.util.Locale

enum class ArchiveFormat(val label: String) {
    SEVEN_Z("7Z"),
    TAR("TAR"),
    TAR_GZ("TAR.GZ"),
    TAR_BZ2("TAR.BZ2"),
    TAR_XZ("TAR.XZ"),
    RAR("RAR"),
}

data class ArchiveEntryMeta(
    val path: String,
    val name: String,
    val isDirectory: Boolean,
    val uncompressedSize: Long,
    val isEncrypted: Boolean = false,
)

object MultiFormatArchiveEngine {

    fun detectFormat(fileName: String): ArchiveFormat? {
        val lower = fileName.lowercase(Locale.ROOT)
        return when {
            lower.endsWith(".7z") -> ArchiveFormat.SEVEN_Z
            lower.endsWith(".tar.gz") || lower.endsWith(".tgz") -> ArchiveFormat.TAR_GZ
            lower.endsWith(".tar.bz2") || lower.endsWith(".tbz2") -> ArchiveFormat.TAR_BZ2
            lower.endsWith(".tar.xz") || lower.endsWith(".txz") -> ArchiveFormat.TAR_XZ
            lower.endsWith(".tar") -> ArchiveFormat.TAR
            lower.endsWith(".rar") -> ArchiveFormat.RAR
            else -> null
        }
    }

    fun stripArchiveExtension(fileName: String): String {
        val lower = fileName.lowercase(Locale.ROOT)
        for (suffix in listOf(".tar.gz", ".tar.bz2", ".tar.xz")) {
            if (lower.endsWith(suffix)) return fileName.dropLast(suffix.length)
        }
        return fileName.substringBeforeLast('.', fileName)
    }

    fun supportsSeekableStreaming(fileName: String): Boolean =
        detectFormat(fileName) == ArchiveFormat.SEVEN_Z

    fun listEntries(localFile: File, format: ArchiveFormat): List<ArchiveEntryMeta> = when (format) {
        ArchiveFormat.SEVEN_Z -> listSevenZ(SevenZFile.Builder().setFile(localFile).get())
        ArchiveFormat.TAR, ArchiveFormat.TAR_GZ, ArchiveFormat.TAR_BZ2, ArchiveFormat.TAR_XZ ->
            listTar(localFile, format)
        ArchiveFormat.RAR -> listRar(localFile)
    }

    fun listEntriesSeekable(channel: SeekableByteChannel, format: ArchiveFormat): List<ArchiveEntryMeta> =
        when (format) {
            ArchiveFormat.SEVEN_Z -> listSevenZ(SevenZFile.Builder().setSeekableByteChannel(channel).get())
            else -> throw UnsupportedOperationException("${format.label} 格式暂不支持远程随机读")
        }

    fun extractSingle(
        localFile: File,
        format: ArchiveFormat,
        targetPath: String,
        output: OutputStream,
        isCancelled: () -> Boolean,
        onBytesWritten: (Long) -> Unit,
    ): Long = when (format) {
        ArchiveFormat.SEVEN_Z -> extractSingleSevenZ(
            SevenZFile.Builder().setFile(localFile).get(),
            targetPath,
            output,
            isCancelled,
            onBytesWritten,
        )
        ArchiveFormat.TAR, ArchiveFormat.TAR_GZ, ArchiveFormat.TAR_BZ2, ArchiveFormat.TAR_XZ ->
            extractSingleTar(localFile, format, targetPath, output, isCancelled, onBytesWritten)
        ArchiveFormat.RAR -> extractSingleRar(localFile, targetPath, output, isCancelled, onBytesWritten)
    }

    fun extractSingleSeekable(
        channel: SeekableByteChannel,
        format: ArchiveFormat,
        targetPath: String,
        output: OutputStream,
        isCancelled: () -> Boolean,
        onBytesWritten: (Long) -> Unit,
    ): Long = when (format) {
        ArchiveFormat.SEVEN_Z -> extractSingleSevenZ(
            SevenZFile.Builder().setSeekableByteChannel(channel).get(),
            targetPath,
            output,
            isCancelled,
            onBytesWritten,
        )
        else -> throw UnsupportedOperationException("${format.label} 格式暂不支持远程随机读解压")
    }

    fun extractAll(
        localFile: File,
        format: ArchiveFormat,
        isCancelled: () -> Boolean,
        openOutput: (ArchiveEntryMeta) -> Pair<OutputStream, Uri?>,
        finalizeOutput: (Uri?) -> Unit,
        cleanupOutput: (Uri?) -> Unit,
        onEntryStart: (Int, ArchiveEntryMeta, Long) -> Unit,
        onEntryProgress: (Int, ArchiveEntryMeta, Long) -> Unit,
        onEntryDone: (Int, ArchiveEntryMeta, Long) -> Unit,
    ): Pair<Int, Int> = when (format) {
        ArchiveFormat.SEVEN_Z -> extractAllSevenZ(
            SevenZFile.Builder().setFile(localFile).get(),
            isCancelled, openOutput, finalizeOutput, cleanupOutput,
            onEntryStart, onEntryProgress, onEntryDone,
        )
        ArchiveFormat.TAR, ArchiveFormat.TAR_GZ, ArchiveFormat.TAR_BZ2, ArchiveFormat.TAR_XZ -> extractAllTar(
            localFile, format, isCancelled, openOutput, finalizeOutput, cleanupOutput,
            onEntryStart, onEntryProgress, onEntryDone,
        )
        ArchiveFormat.RAR -> extractAllRar(
            localFile, isCancelled, openOutput, finalizeOutput, cleanupOutput,
            onEntryStart, onEntryProgress, onEntryDone,
        )
    }

    fun extractAllSeekable(
        channel: SeekableByteChannel,
        format: ArchiveFormat,
        isCancelled: () -> Boolean,
        openOutput: (ArchiveEntryMeta) -> Pair<OutputStream, Uri?>,
        finalizeOutput: (Uri?) -> Unit,
        cleanupOutput: (Uri?) -> Unit,
        onEntryStart: (Int, ArchiveEntryMeta, Long) -> Unit,
        onEntryProgress: (Int, ArchiveEntryMeta, Long) -> Unit,
        onEntryDone: (Int, ArchiveEntryMeta, Long) -> Unit,
    ): Pair<Int, Int> = when (format) {
        ArchiveFormat.SEVEN_Z -> extractAllSevenZ(
            SevenZFile.Builder().setSeekableByteChannel(channel).get(),
            isCancelled, openOutput, finalizeOutput, cleanupOutput,
            onEntryStart, onEntryProgress, onEntryDone,
        )
        else -> throw UnsupportedOperationException("${format.label} 格式暂不支持远程随机读解压")
    }

    private fun listSevenZ(sevenZFile: SevenZFile): List<ArchiveEntryMeta> {
        try {
            sevenZFile.use { sz ->
                return sz.entries.mapNotNull { entry ->
                    val clean = normalizeEntryPath(entry.name) ?: return@mapNotNull null
                    ArchiveEntryMeta(
                        path = clean,
                        name = clean.substringAfterLast('/'),
                        isDirectory = entry.isDirectory,
                        uncompressedSize = entry.size.coerceAtLeast(0L),
                    )
                }
            }
        } catch (e: PasswordRequiredException) {
            throw IllegalStateException("该 7Z 压缩包已加密，暂不支持内置打开", e)
        }
    }

    private fun extractSingleSevenZ(
        sevenZFile: SevenZFile,
        targetPath: String,
        output: OutputStream,
        isCancelled: () -> Boolean,
        onBytesWritten: (Long) -> Unit,
    ): Long {
        try {
            sevenZFile.use { sz ->
                val buf = ByteArray(128 * 1024)
                while (true) {
                    if (isCancelled()) throw CancellationException("已取消解压")
                    val entry = sz.nextEntry ?: break
                    val clean = normalizeEntryPath(entry.name) ?: continue
                    if (!entry.isDirectory && clean == targetPath) {
                        var total = 0L
                        while (true) {
                            if (isCancelled()) throw CancellationException("已取消解压")
                            val read = sz.read(buf)
                            if (read <= 0) break
                            output.write(buf, 0, read)
                            total += read
                            onBytesWritten(total)
                        }
                        output.flush()
                        return total
                    }
                }
                throw IllegalStateException("压缩包中未找到目标文件：$targetPath")
            }
        } catch (e: PasswordRequiredException) {
            throw IllegalStateException("该 7Z 压缩包已加密，暂不支持内置解压", e)
        }
    }

    private fun extractAllSevenZ(
        sevenZFile: SevenZFile,
        isCancelled: () -> Boolean,
        openOutput: (ArchiveEntryMeta) -> Pair<OutputStream, Uri?>,
        finalizeOutput: (Uri?) -> Unit,
        cleanupOutput: (Uri?) -> Unit,
        onEntryStart: (Int, ArchiveEntryMeta, Long) -> Unit,
        onEntryProgress: (Int, ArchiveEntryMeta, Long) -> Unit,
        onEntryDone: (Int, ArchiveEntryMeta, Long) -> Unit,
    ): Pair<Int, Int> {
        var extracted = 0
        var cumulativeBytes = 0L
        val buf = ByteArray(128 * 1024)
        try {
            sevenZFile.use { sz ->
                while (true) {
                    if (isCancelled()) throw CancellationException("已取消解压")
                    val entry = sz.nextEntry ?: break
                    if (entry.isDirectory) continue
                    val clean = normalizeEntryPath(entry.name) ?: continue
                    val meta = ArchiveEntryMeta(
                        path = clean,
                        name = clean.substringAfterLast('/'),
                        isDirectory = false,
                        uncompressedSize = entry.size.coerceAtLeast(0L),
                    )
                    val idx = extracted
                    onEntryStart(idx, meta, cumulativeBytes)
                    val (os, mediaUri) = openOutput(meta)
                    val baseOffset = cumulativeBytes
                    try {
                        var entryBytes = 0L
                        BufferedOutputStream(os, 256 * 1024).use { out ->
                            while (true) {
                                if (isCancelled()) throw CancellationException("已取消解压")
                                val read = sz.read(buf)
                                if (read <= 0) break
                                out.write(buf, 0, read)
                                entryBytes += read
                                onEntryProgress(idx, meta, baseOffset + entryBytes)
                            }
                            out.flush()
                        }
                        cumulativeBytes = baseOffset + entryBytes
                        finalizeOutput(mediaUri)
                        extracted++
                        onEntryDone(extracted, meta, cumulativeBytes)
                    } catch (t: Throwable) {
                        cleanupOutput(mediaUri)
                        throw t
                    }
                }
            }
        } catch (e: PasswordRequiredException) {
            throw IllegalStateException("该 7Z 压缩包已加密，暂不支持内置解压", e)
        }
        return extracted to 0
    }

    private fun openTarStream(file: File, format: ArchiveFormat): TarArchiveInputStream {
        val raw = BufferedInputStream(FileInputStream(file), 128 * 1024)
        val wrapped: InputStream = when (format) {
            ArchiveFormat.TAR -> raw
            ArchiveFormat.TAR_GZ -> GzipCompressorInputStream(raw)
            ArchiveFormat.TAR_BZ2 -> BZip2CompressorInputStream(raw)
            ArchiveFormat.TAR_XZ -> XZCompressorInputStream(raw)
            else -> raw
        }
        return TarArchiveInputStream(wrapped)
    }

    private fun listTar(file: File, format: ArchiveFormat): List<ArchiveEntryMeta> {
        openTarStream(file, format).use { tis ->
            val result = mutableListOf<ArchiveEntryMeta>()
            while (true) {
                val entry = tis.nextEntry ?: break
                val clean = normalizeEntryPath(entry.name) ?: continue
                result.add(
                    ArchiveEntryMeta(
                        path = clean,
                        name = clean.substringAfterLast('/'),
                        isDirectory = entry.isDirectory,
                        uncompressedSize = entry.size.coerceAtLeast(0L),
                    ),
                )
            }
            return result
        }
    }

    private fun extractSingleTar(
        file: File,
        format: ArchiveFormat,
        targetPath: String,
        output: OutputStream,
        isCancelled: () -> Boolean,
        onBytesWritten: (Long) -> Unit,
    ): Long {
        openTarStream(file, format).use { tis ->
            val buf = ByteArray(128 * 1024)
            while (true) {
                if (isCancelled()) throw CancellationException("已取消解压")
                val entry = tis.nextEntry ?: break
                val clean = normalizeEntryPath(entry.name) ?: continue
                if (!entry.isDirectory && clean == targetPath) {
                    var total = 0L
                    while (true) {
                        if (isCancelled()) throw CancellationException("已取消解压")
                        val read = tis.read(buf)
                        if (read <= 0) break
                        output.write(buf, 0, read)
                        total += read
                        onBytesWritten(total)
                    }
                    output.flush()
                    return total
                }
            }
            throw IllegalStateException("压缩包中未找到目标文件：$targetPath")
        }
    }

    private fun extractAllTar(
        file: File,
        format: ArchiveFormat,
        isCancelled: () -> Boolean,
        openOutput: (ArchiveEntryMeta) -> Pair<OutputStream, Uri?>,
        finalizeOutput: (Uri?) -> Unit,
        cleanupOutput: (Uri?) -> Unit,
        onEntryStart: (Int, ArchiveEntryMeta, Long) -> Unit,
        onEntryProgress: (Int, ArchiveEntryMeta, Long) -> Unit,
        onEntryDone: (Int, ArchiveEntryMeta, Long) -> Unit,
    ): Pair<Int, Int> {
        var extracted = 0
        var cumulativeBytes = 0L
        val buf = ByteArray(128 * 1024)
        openTarStream(file, format).use { tis ->
            while (true) {
                if (isCancelled()) throw CancellationException("已取消解压")
                val entry = tis.nextEntry ?: break
                if (entry.isDirectory) continue
                val clean = normalizeEntryPath(entry.name) ?: continue
                val meta = ArchiveEntryMeta(
                    path = clean,
                    name = clean.substringAfterLast('/'),
                    isDirectory = false,
                    uncompressedSize = entry.size.coerceAtLeast(0L),
                )
                val idx = extracted
                onEntryStart(idx, meta, cumulativeBytes)
                val (os, mediaUri) = openOutput(meta)
                val baseOffset = cumulativeBytes
                try {
                    var entryBytes = 0L
                    BufferedOutputStream(os, 256 * 1024).use { out ->
                        while (true) {
                            if (isCancelled()) throw CancellationException("已取消解压")
                            val read = tis.read(buf)
                            if (read <= 0) break
                            out.write(buf, 0, read)
                            entryBytes += read
                            onEntryProgress(idx, meta, baseOffset + entryBytes)
                        }
                        out.flush()
                    }
                    cumulativeBytes = baseOffset + entryBytes
                    finalizeOutput(mediaUri)
                    extracted++
                    onEntryDone(extracted, meta, cumulativeBytes)
                } catch (t: Throwable) {
                    cleanupOutput(mediaUri)
                    throw t
                }
            }
        }
        return extracted to 0
    }

    private fun openRarArchive(file: File): Archive {
        return try {
            Archive(file)
        } catch (e: UnsupportedRarV5Exception) {
            throw IllegalStateException("该文件为新版 RAR5 格式，暂不支持内置预览，请点击外部打开", e)
        } catch (e: UnsupportedRarEncryptedException) {
            throw IllegalStateException("该 RAR 压缩包已加密，暂不支持内置打开", e)
        }
    }

    private fun listRar(file: File): List<ArchiveEntryMeta> {
        openRarArchive(file).use { archive ->
            return archive.fileHeaders.mapNotNull { hdr ->
                val clean = normalizeEntryPath(hdr.fileName.orEmpty()) ?: return@mapNotNull null
                ArchiveEntryMeta(
                    path = clean,
                    name = clean.substringAfterLast('/'),
                    isDirectory = hdr.isDirectory,
                    uncompressedSize = hdr.fullUnpackSize.coerceAtLeast(0L),
                    isEncrypted = hdr.isEncrypted,
                )
            }
        }
    }

    private fun extractSingleRar(
        file: File,
        targetPath: String,
        output: OutputStream,
        isCancelled: () -> Boolean,
        onBytesWritten: (Long) -> Unit,
    ): Long {
        openRarArchive(file).use { archive ->
            val hdr = archive.fileHeaders.firstOrNull {
                !it.isDirectory && normalizeEntryPath(it.fileName.orEmpty()) == targetPath
            } ?: throw IllegalStateException("压缩包中未找到目标文件：$targetPath")
            if (hdr.isEncrypted) throw IllegalStateException("该文件已加密，暂不支持内置解压")
            val counting = CountingCancelOutputStream(output, isCancelled, onBytesWritten)
            archive.extractFile(hdr, counting)
            counting.flush()
            return counting.bytesWritten
        }
    }

    private fun extractAllRar(
        file: File,
        isCancelled: () -> Boolean,
        openOutput: (ArchiveEntryMeta) -> Pair<OutputStream, Uri?>,
        finalizeOutput: (Uri?) -> Unit,
        cleanupOutput: (Uri?) -> Unit,
        onEntryStart: (Int, ArchiveEntryMeta, Long) -> Unit,
        onEntryProgress: (Int, ArchiveEntryMeta, Long) -> Unit,
        onEntryDone: (Int, ArchiveEntryMeta, Long) -> Unit,
    ): Pair<Int, Int> {
        var extracted = 0
        var skippedEncrypted = 0
        var cumulativeBytes = 0L
        openRarArchive(file).use { archive ->
            for (hdr in archive.fileHeaders) {
                if (isCancelled()) throw CancellationException("已取消解压")
                if (hdr.isDirectory) continue
                val clean = normalizeEntryPath(hdr.fileName.orEmpty()) ?: continue
                if (hdr.isEncrypted) {
                    skippedEncrypted++
                    continue
                }
                val meta = ArchiveEntryMeta(
                    path = clean,
                    name = clean.substringAfterLast('/'),
                    isDirectory = false,
                    uncompressedSize = hdr.fullUnpackSize.coerceAtLeast(0L),
                )
                val idx = extracted
                onEntryStart(idx, meta, cumulativeBytes)
                val (os, mediaUri) = openOutput(meta)
                val baseOffset = cumulativeBytes
                try {
                    var entryBytes = 0L
                    BufferedOutputStream(os, 256 * 1024).use { out ->
                        val counting = CountingCancelOutputStream(out, isCancelled) { written ->
                            entryBytes = written
                            onEntryProgress(idx, meta, baseOffset + written)
                        }
                        archive.extractFile(hdr, counting)
                        counting.flush()
                        entryBytes = counting.bytesWritten
                    }
                    cumulativeBytes = baseOffset + entryBytes
                    finalizeOutput(mediaUri)
                    extracted++
                    onEntryDone(extracted, meta, cumulativeBytes)
                } catch (t: Throwable) {
                    cleanupOutput(mediaUri)
                    throw t
                }
            }
        }
        return extracted to skippedEncrypted
    }

    private class CountingCancelOutputStream(
        private val delegate: OutputStream,
        private val isCancelled: () -> Boolean,
        private val onProgress: (Long) -> Unit,
    ) : OutputStream() {
        var bytesWritten: Long = 0L
            private set

        override fun write(b: Int) {
            if (isCancelled()) throw CancellationException("已取消解压")
            delegate.write(b)
            bytesWritten++
            onProgress(bytesWritten)
        }

        override fun write(b: ByteArray, off: Int, len: Int) {
            if (isCancelled()) throw CancellationException("已取消解压")
            delegate.write(b, off, len)
            bytesWritten += len
            onProgress(bytesWritten)
        }

        override fun flush() = delegate.flush()
    }

    private fun normalizeEntryPath(raw: String): String? {
        val cleaned = raw.replace('\\', '/').trim().trimStart('/').trimEnd('/')
        if (cleaned.isEmpty()) return null
        val segments = cleaned.split('/').filter { it.isNotEmpty() && it != "." }
        if (segments.isEmpty() || segments.any { it == ".." }) return null
        return segments.joinToString("/")
    }
}
