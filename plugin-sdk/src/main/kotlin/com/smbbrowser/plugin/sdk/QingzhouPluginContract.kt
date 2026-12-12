package com.smbbrowser.plugin.sdk

import java.io.File
import java.io.OutputStream
import java.nio.channels.SeekableByteChannel

/**
 * Pure Kotlin/JVM contract shared by Qingzhou Core (:app) and dynamically loaded
 * read-only .dex.jar plugins (zero Android UI/Resource dependency).
 */
object QingzhouPluginIds {
    const val OFFICE = "office"
    const val OFFICE_IMPL_CLASS = "com.smbbrowser.plugin.office.OfficePluginServiceImpl"
    const val OFFICE_ASSET_NAME = "Qingzhou-plugin-office.dex.jar"

    const val ARCHIVE = "archive"
    const val ARCHIVE_IMPL_CLASS = "com.smbbrowser.plugin.archive.ArchivePluginServiceImpl"
    const val ARCHIVE_ASSET_NAME = "Qingzhou-plugin-archive.dex.jar"
}

// -----------------------------------------------------------------------------
// Office Plugin Contract
// -----------------------------------------------------------------------------

sealed class PluginOfficeDocument {
    data class Word(
        val htmlBody: String,
        val paragraphCount: Int,
        val tableCount: Int,
        val imageCount: Int,
    ) : PluginOfficeDocument()

    data class Spreadsheet(
        val sheets: List<PluginExcelSheet>,
        val isCsv: Boolean = false,
    ) : PluginOfficeDocument()

    data class Presentation(
        val slides: List<PluginPptSlide>,
        val aspectRatio: Float,
    ) : PluginOfficeDocument()

    data class LegacyBinary(
        val extension: String,
    ) : PluginOfficeDocument()
}

data class PluginExcelCell(
    val text: String,
    val bgHex: String? = null,
    val fgHex: String? = null,
    val bold: Boolean = false,
    val align: String = "left",
    val colSpan: Int = 1,
    val rowSpan: Int = 1,
    val hiddenByMerge: Boolean = false,
)

data class PluginExcelSheet(
    val name: String,
    val rows: List<List<PluginExcelCell>>,
    val totalRows: Int,
    val totalCols: Int,
    val truncated: Boolean = false,
)

data class PluginPptTextRun(
    val text: String,
    val bold: Boolean = false,
    val italic: Boolean = false,
    val colorHex: String? = null,
    val fontSizePt: Float? = null,
)

data class PluginPptParagraph(
    val runs: List<PluginPptTextRun>,
    val align: String = "left",
    val bullet: Boolean = false,
)

sealed class PluginPptElement {
    abstract val leftPct: Float
    abstract val topPct: Float
    abstract val widthPct: Float
    abstract val heightPct: Float

    data class TextBox(
        override val leftPct: Float,
        override val topPct: Float,
        override val widthPct: Float,
        override val heightPct: Float,
        val fillHex: String?,
        val paragraphs: List<PluginPptParagraph>,
    ) : PluginPptElement()

    data class Picture(
        override val leftPct: Float,
        override val topPct: Float,
        override val widthPct: Float,
        override val heightPct: Float,
        val dataUri: String,
    ) : PluginPptElement()

    data class Table(
        override val leftPct: Float,
        override val topPct: Float,
        override val widthPct: Float,
        override val heightPct: Float,
        val rows: List<List<String>>,
    ) : PluginPptElement()
}

data class PluginPptSlide(
    val index: Int,
    val backgroundHex: String?,
    val backgroundImageUri: String?,
    val elements: List<PluginPptElement>,
    val outlineLines: List<String>,
)

interface OfficePluginService {
    val pluginVersion: String
    fun parse(file: File, fileName: String): PluginOfficeDocument
    fun renderWordHtml(word: PluginOfficeDocument.Word, darkTheme: Boolean, fontScalePct: Int): String
    fun renderSheetHtml(sheet: PluginExcelSheet, darkTheme: Boolean, searchQuery: String): String
    fun renderPptSlideHtml(slide: PluginPptSlide, aspectRatio: Float, darkTheme: Boolean): String
}

// -----------------------------------------------------------------------------
// Multi-Format Archive Plugin Contract
// -----------------------------------------------------------------------------

data class PluginArchiveEntry(
    val path: String,
    val name: String,
    val isDirectory: Boolean,
    val uncompressedSize: Long,
    val isEncrypted: Boolean = false,
)

interface ArchiveExtractCallback {
    fun isCancelled(): Boolean
    fun openOutput(entry: PluginArchiveEntry): OutputStream
    fun finalizeEntry(entry: PluginArchiveEntry, success: Boolean)
    fun onEntryStart(index: Int, entry: PluginArchiveEntry, cumulativeBytes: Long)
    fun onEntryProgress(index: Int, entry: PluginArchiveEntry, cumulativeBytes: Long)
    fun onEntryDone(completedCount: Int, entry: PluginArchiveEntry, cumulativeBytes: Long)
}

interface ArchivePluginService {
    val pluginVersion: String
    fun supportsFileName(fileName: String): Boolean
    fun supportsSeekableStreaming(fileName: String): Boolean = false
    fun stripArchiveExtension(fileName: String): String
    fun listEntries(localFile: File, fileName: String): List<PluginArchiveEntry>
    fun listEntriesSeekable(channel: SeekableByteChannel, fileName: String): List<PluginArchiveEntry> =
        throw UnsupportedOperationException("该插件版本不支持远程流式读取")

    fun extractSingle(
        localFile: File,
        fileName: String,
        targetPath: String,
        output: OutputStream,
        isCancelled: () -> Boolean,
        onBytesWritten: (Long) -> Unit,
    ): Long

    fun extractSingleSeekable(
        channel: SeekableByteChannel,
        fileName: String,
        targetPath: String,
        output: OutputStream,
        isCancelled: () -> Boolean,
        onBytesWritten: (Long) -> Unit,
    ): Long = throw UnsupportedOperationException("该插件版本不支持远程流式解压")

    fun extractAll(
        localFile: File,
        fileName: String,
        callback: ArchiveExtractCallback,
    ): Pair<Int, Int>

    fun extractAllSeekable(
        channel: SeekableByteChannel,
        fileName: String,
        callback: ArchiveExtractCallback,
    ): Pair<Int, Int> = throw UnsupportedOperationException("该插件版本不支持远程流式解压")
}
