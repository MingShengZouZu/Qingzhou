package com.smbbrowser.app.data.media

import org.junit.Assert.assertEquals
import org.junit.Test
import java.nio.charset.Charset
import java.nio.charset.StandardCharsets

class LrcParserTest {
    @Test
    fun `parses UTF-8 Chinese lyrics cleanly`() {
        val lrc = "[00:12.34]嘲笑谁恃美扬威\n[00:16.50]没了心如何相配"
        val parsed = LrcParser.parse(lrc.toByteArray(StandardCharsets.UTF_8))
        assertEquals(2, parsed.size)
        assertEquals("嘲笑谁恃美扬威", parsed[0].text)
        assertEquals(12_340L, parsed[0].timeMs)
    }

    @Test
    fun `parses GB18030 and GBK Chinese lyrics exported by QQ Music cleanly`() {
        val lrc = "[00:08.20]晴天小猪与微风&apos;s\n[00:15.00]这是一首QQ音乐GBK歌词"
        val gbkBytes = lrc.toByteArray(Charset.forName("GB18030"))
        val parsed = LrcParser.parse(gbkBytes)
        assertEquals(2, parsed.size)
        assertEquals("晴天小猪与微风's", parsed[0].text)
        assertEquals("这是一首QQ音乐GBK歌词", parsed[1].text)
    }

    @Test
    fun `parses UTF-16LE BOM lyrics cleanly`() {
        val lrc = "[01:02.05]风起青萍之末"
        val body = lrc.toByteArray(StandardCharsets.UTF_16LE)
        val withBom = byteArrayOf(0xFF.toByte(), 0xFE.toByte()) + body
        val parsed = LrcParser.parse(withBom)
        assertEquals(1, parsed.size)
        assertEquals("风起青萍之末", parsed[0].text)
        assertEquals(62_050L, parsed[0].timeMs)
    }
}
