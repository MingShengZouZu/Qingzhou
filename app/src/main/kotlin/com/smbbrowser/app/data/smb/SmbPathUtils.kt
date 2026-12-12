package com.smbbrowser.app.data.smb

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.ln
import kotlin.math.pow

data class BreadcrumbSegment(
    val label: String,
    val path: String,
)

object SmbPathUtils {
    private val INVALID_NAME_CHARS = charArrayOf('\\', '/', ':', '*', '?', '"', '<', '>', '|')

    fun normalize(path: String): String {
        return path
            .replace('/', '\\')
            .trim()
            .trim('\\')
    }

    fun join(parent: String, child: String): String {
        val cleanParent = normalize(parent)
        val cleanChild = normalize(child)
        return when {
            cleanParent.isEmpty() -> cleanChild
            cleanChild.isEmpty() -> cleanParent
            else -> "$cleanParent\\$cleanChild"
        }
    }

    fun parentOf(path: String): String {
        val normalized = normalize(path)
        if (normalized.isEmpty()) return ""
        val idx = normalized.lastIndexOf('\\')
        return if (idx < 0) "" else normalized.substring(0, idx)
    }

    fun breadcrumbs(path: String, rootLabel: String = "根目录"): List<BreadcrumbSegment> {
        val normalized = normalize(path)
        val result = mutableListOf(BreadcrumbSegment(rootLabel, ""))
        if (normalized.isEmpty()) return result
        val parts = normalized.split('\\').filter { it.isNotEmpty() }
        var acc = ""
        for (part in parts) {
            acc = if (acc.isEmpty()) part else "$acc\\$part"
            result.add(BreadcrumbSegment(part, acc))
        }
        return result
    }

    fun validateEntryName(name: String): String? {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return "名称不能为空"
        if (trimmed == "." || trimmed == "..") return "名称不能为 . 或 .."
        if (trimmed.any { it in INVALID_NAME_CHARS }) {
            return "名称不能包含 \\ / : * ? \" < > |"
        }
        return null
    }

    fun formatSize(bytes: Long): String {
        if (bytes < 0L) return "未知大小"
        if (bytes < 1024L) return "$bytes B"
        val units = arrayOf("B", "KB", "MB", "GB", "TB")
        val exp = (ln(bytes.toDouble()) / ln(1024.0)).toInt().coerceIn(1, units.lastIndex)
        val value = bytes / 1024.0.pow(exp.toDouble())
        return String.format(Locale.US, "%.1f %s", value, units[exp])
    }

    fun formatSpeed(bytesPerSec: Long): String {
        if (bytesPerSec <= 0L) return "0 B/s"
        return "${formatSize(bytesPerSec)}/s"
    }

    private const val ONE_MINUTE_SEC = 60L
    private const val ONE_HOUR_SEC = 60L * 60L
    private const val ONE_DAY_SEC = 24L * 60L * 60L
    private const val ONE_MONTH_SEC = 30L * ONE_DAY_SEC
    private const val ONE_YEAR_SEC = 365L * ONE_DAY_SEC

    private val fullTimestampFormat = object : ThreadLocal<SimpleDateFormat>() {
        override fun initialValue(): SimpleDateFormat =
            SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault())
    }

    private val monthDayChineseFormat = object : ThreadLocal<SimpleDateFormat>() {
        override fun initialValue(): SimpleDateFormat =
            SimpleDateFormat("M月d日", Locale.CHINA)
    }

    fun formatTimestamp(millis: Long): String {
        if (millis <= 0L) return ""
        return fullTimestampFormat.get()!!.format(Date(millis))
    }

    /**
     * 六级阶段相对时间格式（秒 / 分 / 时 / 日 / 月 / 年）：
     * - < 1 分钟：N秒前
     * - < 1 小时：N分钟前
     * - < 1 天：N小时前
     * - < 30 天：N天前
     * - < 365 天：M月d日（不带“前”，中文连接符）
     * - >= 365 天：N年前
     */
    fun formatRecentTimestamp(
        millis: Long,
        nowMillis: Long = System.currentTimeMillis(),
    ): String {
        if (millis <= 0L) return ""
        val diffSec = ((nowMillis - millis).coerceAtLeast(0L)) / 1000L
        return when {
            diffSec < ONE_MINUTE_SEC -> "${diffSec.coerceAtLeast(1L)}秒前"
            diffSec < ONE_HOUR_SEC -> "${diffSec / ONE_MINUTE_SEC}分钟前"
            diffSec < ONE_DAY_SEC -> "${diffSec / ONE_HOUR_SEC}小时前"
            diffSec < ONE_MONTH_SEC -> "${diffSec / ONE_DAY_SEC}天前"
            diffSec < ONE_YEAR_SEC -> monthDayChineseFormat.get()!!.format(Date(millis))
            else -> "${(diffSec / ONE_YEAR_SEC).coerceAtLeast(1L)}年前"
        }
    }

    fun guessMimeType(fileName: String): String {
        val ext = fileName.substringAfterLast('.', "").lowercase()
        return when (ext) {
            "jpg", "jpeg" -> "image/jpeg"
            "png" -> "image/png"
            "gif" -> "image/gif"
            "webp" -> "image/webp"
            "bmp" -> "image/bmp"
            "heic", "heif" -> "image/heic"
            "svg" -> "image/svg+xml"
            "mp4", "m4v" -> "video/mp4"
            "mkv" -> "video/x-matroska"
            "avi" -> "video/x-msvideo"
            "mov" -> "video/quicktime"
            "wmv" -> "video/x-ms-wmv"
            "flv" -> "video/x-flv"
            "ts" -> "video/mp2t"
            "webm" -> "video/webm"
            "mp3" -> "audio/mpeg"
            "flac" -> "audio/flac"
            "wav" -> "audio/wav"
            "aac", "m4a" -> "audio/mp4"
            "ogg", "opus" -> "audio/ogg"
            "wma" -> "audio/x-ms-wma"
            "pdf" -> "application/pdf"
            "doc" -> "application/msword"
            "docx" -> "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
            "xls" -> "application/vnd.ms-excel"
            "xlsx" -> "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
            "ppt" -> "application/vnd.ms-powerpoint"
            "pptx" -> "application/vnd.openxmlformats-officedocument.presentationml.presentation"
            "csv" -> "text/csv"
            "tsv" -> "text/tab-separated-values"
            "epub" -> "application/epub+zip"
            "txt", "md", "markdown", "log", "json", "xml", "yaml", "yml", "ini", "cfg", "conf", "kt", "java", "py", "js", "sh", "lrc", "srt", "vtt" -> "text/plain"
            "html", "htm" -> "text/html"
            "zip" -> "application/zip"
            "7z" -> "application/x-7z-compressed"
            "rar" -> "application/vnd.rar"
            "apk" -> "application/vnd.android.package-archive"
            else -> "*/*"
        }
    }
}
