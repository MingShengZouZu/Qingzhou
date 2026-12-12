package com.smbbrowser.plugin.archive

import com.smbbrowser.plugin.sdk.ArchiveExtractCallback
import com.smbbrowser.plugin.sdk.ArchivePluginService
import com.smbbrowser.plugin.sdk.PluginArchiveEntry
import java.io.File
import java.io.OutputStream
import java.nio.channels.SeekableByteChannel

/**
 * Entry point instantiated dynamically via DexClassLoader by Qingzhou Core.
 */
@Suppress("unused")
class ArchivePluginServiceImpl : ArchivePluginService {

    override val pluginVersion: String = "2.1.0"

    override fun supportsFileName(fileName: String): Boolean =
        MultiFormatArchiveEngine.detectFormat(fileName) != null

    override fun supportsSeekableStreaming(fileName: String): Boolean =
        MultiFormatArchiveEngine.supportsSeekableStreaming(fileName)

    override fun stripArchiveExtension(fileName: String): String =
        MultiFormatArchiveEngine.stripArchiveExtension(fileName)

    override fun listEntries(localFile: File, fileName: String): List<PluginArchiveEntry> {
        val format = MultiFormatArchiveEngine.detectFormat(fileName)
            ?: throw IllegalStateException("暂不支持该压缩包格式")
        return MultiFormatArchiveEngine.listEntries(localFile, format).map { it.toPluginEntry() }
    }

    override fun listEntriesSeekable(channel: SeekableByteChannel, fileName: String): List<PluginArchiveEntry> {
        val format = MultiFormatArchiveEngine.detectFormat(fileName)
            ?: throw IllegalStateException("暂不支持该压缩包格式")
        return MultiFormatArchiveEngine.listEntriesSeekable(channel, format).map { it.toPluginEntry() }
    }

    override fun extractSingle(
        localFile: File,
        fileName: String,
        targetPath: String,
        output: OutputStream,
        isCancelled: () -> Boolean,
        onBytesWritten: (Long) -> Unit,
    ): Long {
        val format = MultiFormatArchiveEngine.detectFormat(fileName)
            ?: throw IllegalStateException("暂不支持该压缩包格式")
        return MultiFormatArchiveEngine.extractSingle(
            localFile = localFile,
            format = format,
            targetPath = targetPath,
            output = output,
            isCancelled = isCancelled,
            onBytesWritten = onBytesWritten,
        )
    }

    override fun extractSingleSeekable(
        channel: SeekableByteChannel,
        fileName: String,
        targetPath: String,
        output: OutputStream,
        isCancelled: () -> Boolean,
        onBytesWritten: (Long) -> Unit,
    ): Long {
        val format = MultiFormatArchiveEngine.detectFormat(fileName)
            ?: throw IllegalStateException("暂不支持该压缩包格式")
        return MultiFormatArchiveEngine.extractSingleSeekable(
            channel = channel,
            format = format,
            targetPath = targetPath,
            output = output,
            isCancelled = isCancelled,
            onBytesWritten = onBytesWritten,
        )
    }

    override fun extractAll(
        localFile: File,
        fileName: String,
        callback: ArchiveExtractCallback,
    ): Pair<Int, Int> {
        val format = MultiFormatArchiveEngine.detectFormat(fileName)
            ?: throw IllegalStateException("暂不支持该压缩包格式")
        val pendingByEntry = HashMap<String, PluginArchiveEntry>()
        return MultiFormatArchiveEngine.extractAll(
            localFile = localFile,
            format = format,
            isCancelled = { callback.isCancelled() },
            openOutput = { e ->
                val pe = e.toPluginEntry()
                pendingByEntry[e.path] = pe
                callback.openOutput(pe) to null
            },
            finalizeOutput = { },
            cleanupOutput = { },
            onEntryStart = { idx, e, bytes -> callback.onEntryStart(idx, e.toPluginEntry(), bytes) },
            onEntryProgress = { idx, e, bytes -> callback.onEntryProgress(idx, e.toPluginEntry(), bytes) },
            onEntryDone = { completed, e, bytes ->
                val pe = pendingByEntry.remove(e.path) ?: e.toPluginEntry()
                callback.finalizeEntry(pe, true)
                callback.onEntryDone(completed, pe, bytes)
            },
        )
    }

    override fun extractAllSeekable(
        channel: SeekableByteChannel,
        fileName: String,
        callback: ArchiveExtractCallback,
    ): Pair<Int, Int> {
        val format = MultiFormatArchiveEngine.detectFormat(fileName)
            ?: throw IllegalStateException("暂不支持该压缩包格式")
        val pendingByEntry = HashMap<String, PluginArchiveEntry>()
        return MultiFormatArchiveEngine.extractAllSeekable(
            channel = channel,
            format = format,
            isCancelled = { callback.isCancelled() },
            openOutput = { e ->
                val pe = e.toPluginEntry()
                pendingByEntry[e.path] = pe
                callback.openOutput(pe) to null
            },
            finalizeOutput = { },
            cleanupOutput = { },
            onEntryStart = { idx, e, bytes -> callback.onEntryStart(idx, e.toPluginEntry(), bytes) },
            onEntryProgress = { idx, e, bytes -> callback.onEntryProgress(idx, e.toPluginEntry(), bytes) },
            onEntryDone = { completed, e, bytes ->
                val pe = pendingByEntry.remove(e.path) ?: e.toPluginEntry()
                callback.finalizeEntry(pe, true)
                callback.onEntryDone(completed, pe, bytes)
            },
        )
    }

    private fun ArchiveEntryMeta.toPluginEntry(): PluginArchiveEntry =
        PluginArchiveEntry(path, name, isDirectory, uncompressedSize, isEncrypted)
}
