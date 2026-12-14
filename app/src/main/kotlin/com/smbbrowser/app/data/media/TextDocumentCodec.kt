package com.smbbrowser.app.data.media

import java.nio.charset.Charset
import java.nio.charset.StandardCharsets

data class DecodedTextDocument(
    val text: String,
    val charset: Charset,
    val bomBytes: ByteArray,
)

/**
 * Lossless BOM-preserving text codec for remote text editing (fixes N04).
 */
object TextDocumentCodec {
    private val UTF16_LE_BOM = byteArrayOf(0xFF.toByte(), 0xFE.toByte())
    private val UTF16_BE_BOM = byteArrayOf(0xFE.toByte(), 0xFF.toByte())
    private val UTF8_BOM = byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte())

    fun decode(bytes: ByteArray): DecodedTextDocument {
        if (bytes.size >= 2) {
            val b0 = bytes[0].toInt() and 0xFF
            val b1 = bytes[1].toInt() and 0xFF
            if (b0 == 0xFF && b1 == 0xFE) {
                return DecodedTextDocument(
                    text = String(bytes, 2, bytes.size - 2, StandardCharsets.UTF_16LE),
                    charset = StandardCharsets.UTF_16LE,
                    bomBytes = UTF16_LE_BOM,
                )
            }
            if (b0 == 0xFE && b1 == 0xFF) {
                return DecodedTextDocument(
                    text = String(bytes, 2, bytes.size - 2, StandardCharsets.UTF_16BE),
                    charset = StandardCharsets.UTF_16BE,
                    bomBytes = UTF16_BE_BOM,
                )
            }
        }
        if (bytes.size >= 3) {
            val b0 = bytes[0].toInt() and 0xFF
            val b1 = bytes[1].toInt() and 0xFF
            val b2 = bytes[2].toInt() and 0xFF
            if (b0 == 0xEF && b1 == 0xBB && b2 == 0xBF) {
                return DecodedTextDocument(
                    text = String(bytes, 3, bytes.size - 3, StandardCharsets.UTF_8),
                    charset = StandardCharsets.UTF_8,
                    bomBytes = UTF8_BOM,
                )
            }
        }
        return DecodedTextDocument(
            text = String(bytes, StandardCharsets.UTF_8),
            charset = StandardCharsets.UTF_8,
            bomBytes = ByteArray(0),
        )
    }

    fun encode(text: String, charset: Charset, bomBytes: ByteArray): ByteArray {
        val body = text.toByteArray(charset)
        if (bomBytes.isEmpty()) return body
        return ByteArray(bomBytes.size + body.size).apply {
            System.arraycopy(bomBytes, 0, this, 0, bomBytes.size)
            System.arraycopy(body, 0, this, bomBytes.size, body.size)
        }
    }
}
