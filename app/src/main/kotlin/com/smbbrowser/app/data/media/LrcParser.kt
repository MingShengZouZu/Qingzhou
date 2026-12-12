package com.smbbrowser.app.data.media

import java.nio.ByteBuffer
import java.nio.charset.Charset
import java.nio.charset.CodingErrorAction
import java.nio.charset.StandardCharsets

data class LyricLine(
    val timeMs: Long,
    val text: String,
)

object LrcParser {
    private val TIMESTAMP_REGEX = Regex("\\[(\\d{1,3}):(\\d{2})(?:[.:](\\d{1,3}))?]")
    private val INLINE_WORD_TAG_REGEX = Regex("<\\d{1,3}:\\d{2}(?:[.:]\\d{1,3})?>")

    /**
     * Auto-detects UTF-8 (with/without BOM), UTF-16LE/BE (BOM), and GB18030/GBK
     * (commonly exported by QQ Music / KuGou / Windows tools) so Chinese lyrics
     * never turn into mojibake.
     */
    fun decodeBytes(bytes: ByteArray): String {
        if (bytes.isEmpty()) return ""
        // 1. Explicit BOM detection
        if (bytes.size >= 3 &&
            bytes[0] == 0xEF.toByte() &&
            bytes[1] == 0xBB.toByte() &&
            bytes[2] == 0xBF.toByte()
        ) {
            return String(bytes, 3, bytes.size - 3, StandardCharsets.UTF_8)
        }
        if (bytes.size >= 2 && bytes[0] == 0xFF.toByte() && bytes[1] == 0xFE.toByte()) {
            return String(bytes, 2, bytes.size - 2, StandardCharsets.UTF_16LE)
        }
        if (bytes.size >= 2 && bytes[0] == 0xFE.toByte() && bytes[1] == 0xFF.toByte()) {
            return String(bytes, 2, bytes.size - 2, StandardCharsets.UTF_16BE)
        }
        // 2. Strict UTF-8 validation (NetEase Cloud Music, modern tools)
        val strictUtf8 = runCatching {
            StandardCharsets.UTF_8.newDecoder()
                .onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT)
                .decode(ByteBuffer.wrap(bytes))
                .toString()
        }.getOrNull()
        if (strictUtf8 != null) return strictUtf8

        // 3. Fallback to GB18030 / GBK (QQ Music, KuGou, legacy Chinese LRC)
        val gbCharset = runCatching { Charset.forName("GB18030") }.getOrNull()
            ?: runCatching { Charset.forName("GBK") }.getOrNull()
        if (gbCharset != null) {
            return String(bytes, gbCharset)
        }
        return String(bytes, StandardCharsets.UTF_8)
    }

    fun parse(bytes: ByteArray): List<LyricLine> = parse(decodeBytes(bytes))

    fun parse(raw: String): List<LyricLine> {
        val result = mutableListOf<LyricLine>()
        val clean = raw.removePrefix("\uFEFF")
        for (line in clean.lineSequence()) {
            val matches = TIMESTAMP_REGEX.findAll(line).toList()
            if (matches.isEmpty()) continue
            val text = line
                .replace(TIMESTAMP_REGEX, "")
                .replace(INLINE_WORD_TAG_REGEX, "")
                .replace("&apos;", "'")
                .replace("&quot;", "\"")
                .replace("&amp;", "&")
                .trim()
            if (text.isEmpty()) continue
            for (match in matches) {
                val min = match.groupValues[1].toLongOrNull() ?: continue
                val sec = match.groupValues[2].toLongOrNull() ?: continue
                val fracRaw = match.groupValues[3]
                val ms = when (fracRaw.length) {
                    0 -> 0L
                    1 -> (fracRaw.toLongOrNull() ?: 0L) * 100L
                    2 -> (fracRaw.toLongOrNull() ?: 0L) * 10L
                    else -> fracRaw.take(3).toLongOrNull() ?: 0L
                }
                result.add(LyricLine(timeMs = min * 60_000L + sec * 1_000L + ms, text = text))
            }
        }
        return result.sortedBy { it.timeMs }
    }

    fun activeIndexAt(lines: List<LyricLine>, positionMs: Long): Int {
        if (lines.isEmpty()) return -1
        var lo = 0
        var hi = lines.lastIndex
        var ans = -1
        while (lo <= hi) {
            val mid = (lo + hi) ushr 1
            if (lines[mid].timeMs <= positionMs) {
                ans = mid
                lo = mid + 1
            } else {
                hi = mid - 1
            }
        }
        return ans
    }
}
