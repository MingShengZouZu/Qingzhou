package com.smbbrowser.app.ui.home

import com.smbbrowser.app.data.storage.RecentFileRecord
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeCategoryFilterTest {

    private fun record(name: String): RecentFileRecord = RecentFileRecord(
        id = "srv:share:$name",
        serverId = "srv",
        serverName = "NAS",
        shareName = "share",
        path = name,
        name = name,
        size = 1024L,
        lastModifiedMillis = 1700000000000L,
        visitedAt = 1700000000000L,
    )

    private fun matchedBucketIds(type: QuickMediaType, fileName: String): List<String> =
        buildCategoryFilterOptions(type)
            .filter { it.id != "ALL" && it.predicate(record(fileName)) }
            .map { it.id }

    @Test
    fun `photo format filters classify common, modern, raw and unknown formats`() {
        assertEquals(listOf("JPG"), matchedBucketIds(QuickMediaType.PHOTOS, "IMG_001.JPG"))
        assertEquals(listOf("PNG"), matchedBucketIds(QuickMediaType.PHOTOS, "icon.png"))
        assertEquals(listOf("WEBP"), matchedBucketIds(QuickMediaType.PHOTOS, "banner.webp"))
        assertEquals(listOf("GIF"), matchedBucketIds(QuickMediaType.PHOTOS, "anim.gif"))
        assertEquals(listOf("HEIF"), matchedBucketIds(QuickMediaType.PHOTOS, "iphone.HEIC"))
        assertEquals(listOf("RAW"), matchedBucketIds(QuickMediaType.PHOTOS, "shot.arw"))
        assertEquals(listOf("OTHER"), matchedBucketIds(QuickMediaType.PHOTOS, "mystery.jxl"))
    }

    @Test
    fun `video format filters classify containers accurately`() {
        assertEquals(listOf("MP4"), matchedBucketIds(QuickMediaType.VIDEOS, "clip.mp4"))
        assertEquals(listOf("MKV"), matchedBucketIds(QuickMediaType.VIDEOS, "movie.MKV"))
        assertEquals(listOf("MOV"), matchedBucketIds(QuickMediaType.VIDEOS, "camera.mov"))
        assertEquals(listOf("STREAM"), matchedBucketIds(QuickMediaType.VIDEOS, "live.ts"))
        assertEquals(listOf("OTHER"), matchedBucketIds(QuickMediaType.VIDEOS, "legacy.ogv"))
    }

    @Test
    fun `document format filters separate pdf, office, markdown, text and code`() {
        assertEquals(listOf("PDF"), matchedBucketIds(QuickMediaType.DOCUMENTS, "spec.pdf"))
        assertEquals(listOf("WORD"), matchedBucketIds(QuickMediaType.DOCUMENTS, "report.docx"))
        assertEquals(listOf("EXCEL"), matchedBucketIds(QuickMediaType.DOCUMENTS, "sheet.xlsx"))
        assertEquals(listOf("PPT"), matchedBucketIds(QuickMediaType.DOCUMENTS, "deck.pptx"))
        assertEquals(listOf("MD"), matchedBucketIds(QuickMediaType.DOCUMENTS, "README.md"))
        assertEquals(listOf("TXT"), matchedBucketIds(QuickMediaType.DOCUMENTS, "lyrics.lrc"))
        assertEquals(listOf("CODE"), matchedBucketIds(QuickMediaType.DOCUMENTS, "Main.kt"))
        assertEquals(listOf("OTHER"), matchedBucketIds(QuickMediaType.DOCUMENTS, "novel.epub"))
    }

    @Test
    fun `audio format filters separate lossless, hifi and lossy streams`() {
        assertEquals(listOf("FLAC"), matchedBucketIds(QuickMediaType.AUDIO, "01.FLAC"))
        assertEquals(listOf("WAV"), matchedBucketIds(QuickMediaType.AUDIO, "master.wav"))
        assertEquals(listOf("HIFI"), matchedBucketIds(QuickMediaType.AUDIO, "dsd.dsf"))
        assertEquals(listOf("MP3"), matchedBucketIds(QuickMediaType.AUDIO, "song.mp3"))
        assertEquals(listOf("AAC"), matchedBucketIds(QuickMediaType.AUDIO, "track.m4a"))
        assertEquals(listOf("OGG"), matchedBucketIds(QuickMediaType.AUDIO, "voice.opus"))
        assertTrue(buildCategoryFilterOptions(QuickMediaType.AUDIO).first().predicate(record("anything.bin")))
    }
}
