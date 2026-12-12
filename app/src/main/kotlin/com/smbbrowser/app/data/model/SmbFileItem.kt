package com.smbbrowser.app.data.model

import androidx.compose.runtime.Immutable

enum class FileCategory {
    FOLDER,
    IMAGE,
    VIDEO,
    AUDIO,
    DOCUMENT,
    ARCHIVE,
    CODE,
    APK,
    OTHER,
}

enum class OfficeKind(val label: String) {
    WORD("Word 文档"),
    EXCEL("Excel 表格"),
    PPT("PPT 演示"),
    CSV("CSV 表格"),
}

private val TEXT_PREVIEW_EXTENSIONS = setOf(
    "txt", "md", "markdown", "log", "ini", "cfg", "conf",
    "properties", "toml", "env", "sql", "srt", "vtt", "ass", "ssa", "lrc",
)

private val OFFICE_EXTENSIONS = setOf("doc", "docx", "xls", "xlsx", "ppt", "pptx", "csv", "tsv")

private val SUBTITLE_EXTENSIONS = setOf("srt", "vtt", "ass", "ssa")

@Immutable
data class SmbFileItem(
    val name: String,
    val path: String,
    val isDirectory: Boolean,
    val size: Long,
    val lastModifiedMillis: Long,
) {
    val extension: String = if (isDirectory) "" else name.substringAfterLast('.', "").lowercase()

    val category: FileCategory = if (isDirectory) {
        FileCategory.FOLDER
    } else {
        when (extension) {
            "jpg", "jpeg", "png", "gif", "webp", "bmp", "heic", "svg" -> FileCategory.IMAGE
            "mp4", "mkv", "avi", "mov", "wmv", "flv", "webm", "m4v", "ts" -> FileCategory.VIDEO
            "mp3", "flac", "wav", "aac", "ogg", "m4a", "wma", "opus" -> FileCategory.AUDIO
            "pdf", "doc", "docx", "xls", "xlsx", "ppt", "pptx", "txt", "md", "csv", "tsv", "epub" -> FileCategory.DOCUMENT
            "zip", "rar", "7z", "tar", "gz", "tgz", "bz2", "tbz2", "xz", "txz", "iso" -> FileCategory.ARCHIVE
            "kt", "java", "py", "js", "ts", "json", "xml", "yaml", "yml", "html", "css", "sh", "c", "cpp", "rs", "go" -> FileCategory.CODE
            "apk", "aab", "xapk" -> FileCategory.APK
            else -> FileCategory.OTHER
        }
    }

    val isPdf: Boolean = !isDirectory && extension == "pdf"

    val isZip: Boolean = !isDirectory && extension == "zip"

    val isExtraArchive: Boolean = !isDirectory && (
        extension == "7z" ||
            extension == "tar" ||
            extension == "tgz" ||
            extension == "tbz2" ||
            extension == "txz" ||
            extension == "rar" ||
            name.endsWith(".tar.gz", ignoreCase = true) ||
            name.endsWith(".tar.bz2", ignoreCase = true) ||
            name.endsWith(".tar.xz", ignoreCase = true)
        )

    val isOffice: Boolean = !isDirectory && extension in OFFICE_EXTENSIONS

    val officeKind: OfficeKind? = when {
        isDirectory -> null
        extension == "doc" || extension == "docx" -> OfficeKind.WORD
        extension == "xls" || extension == "xlsx" -> OfficeKind.EXCEL
        extension == "ppt" || extension == "pptx" -> OfficeKind.PPT
        extension == "csv" || extension == "tsv" -> OfficeKind.CSV
        else -> null
    }

    val isLegacyBinaryOffice: Boolean = !isDirectory && (extension == "doc" || extension == "xls" || extension == "ppt")

    val isTextPreviewable: Boolean = !isDirectory && (
        category == FileCategory.CODE || extension in TEXT_PREVIEW_EXTENSIONS
        )

    val isSubtitle: Boolean = !isDirectory && extension in SUBTITLE_EXTENSIONS

    val isLyrics: Boolean = !isDirectory && extension == "lrc"

    val supportsThumbnail: Boolean = !isDirectory && (
        category == FileCategory.IMAGE ||
            category == FileCategory.VIDEO ||
            category == FileCategory.AUDIO
        )
}
