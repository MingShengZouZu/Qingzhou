package com.smbbrowser.app.data.media

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Test
import java.nio.charset.StandardCharsets

class TextDocumentCodecTest {

    @Test
    fun utf16LeWithBom_roundTripsWithoutCorruption() {
        val text = "轻舟 UTF-16LE 测试\nLine 2"
        val raw = byteArrayOf(0xFF.toByte(), 0xFE.toByte()) + text.toByteArray(StandardCharsets.UTF_16LE)

        val decoded = TextDocumentCodec.decode(raw)
        assertEquals(StandardCharsets.UTF_16LE, decoded.charset)
        assertEquals(text, decoded.text)

        val reEncoded = TextDocumentCodec.encode(decoded.text, decoded.charset, decoded.bomBytes)
        assertArrayEquals(raw, reEncoded)
    }

    @Test
    fun utf16BeWithBom_roundTripsWithoutCorruption() {
        val text = "轻舟 UTF-16BE 测试"
        val raw = byteArrayOf(0xFE.toByte(), 0xFF.toByte()) + text.toByteArray(StandardCharsets.UTF_16BE)

        val decoded = TextDocumentCodec.decode(raw)
        assertEquals(StandardCharsets.UTF_16BE, decoded.charset)
        assertEquals(text, decoded.text)

        val reEncoded = TextDocumentCodec.encode(decoded.text, decoded.charset, decoded.bomBytes)
        assertArrayEquals(raw, reEncoded)
    }

    @Test
    fun utf8WithAndWithoutBom_roundTripPreservesOriginalBomPresence() {
        val text = "轻舟 UTF-8 测试"
        val withBom = byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte()) + text.toByteArray(StandardCharsets.UTF_8)
        val decodedWithBom = TextDocumentCodec.decode(withBom)
        assertEquals(text, decodedWithBom.text)
        assertArrayEquals(withBom, TextDocumentCodec.encode(decodedWithBom.text, decodedWithBom.charset, decodedWithBom.bomBytes))

        val withoutBom = text.toByteArray(StandardCharsets.UTF_8)
        val decodedPlain = TextDocumentCodec.decode(withoutBom)
        assertEquals(text, decodedPlain.text)
        assertArrayEquals(withoutBom, TextDocumentCodec.encode(decodedPlain.text, decodedPlain.charset, decodedPlain.bomBytes))
    }
}
