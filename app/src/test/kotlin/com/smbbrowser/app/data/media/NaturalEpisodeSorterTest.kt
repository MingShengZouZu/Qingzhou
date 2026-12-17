package com.smbbrowser.app.data.media

import com.smbbrowser.app.data.model.SmbFileItem
import com.smbbrowser.app.data.model.SmbServer
import com.smbbrowser.app.data.smb.SmbProtocolStatus
import com.smbbrowser.app.ui.common.HomeDeviceBadgeTone
import com.smbbrowser.app.ui.common.resolveHomeDeviceBadge
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class NaturalEpisodeSorterTest {

    private fun video(name: String): SmbFileItem = SmbFileItem(
        name = name,
        path = "Drama/$name",
        isDirectory = false,
        size = 1024L,
        lastModifiedMillis = 1L,
    )

    @Test
    fun sortEpisodesOrdersNaturalNumbersCorrectly() {
        val raw = listOf(
            video("第10集.mp4"),
            video("第2集.mp4"),
            video("第1集.mp4"),
            video("第11集.mp4"),
            video("第2集.mp4"), // duplicate path deduplicated
        )
        val sorted = NaturalEpisodeSorter.sortEpisodes(raw).map { it.name }
        assertEquals(listOf("第1集.mp4", "第2集.mp4", "第10集.mp4", "第11集.mp4"), sorted)
    }

    @Test
    fun sortEpisodesHandlesSeasonEpisodeFormat() {
        val raw = listOf(
            video("Show.S01E12.mkv"),
            video("Show.S01E02.mkv"),
            video("Show.S01E10.mkv"),
            video("Show.S01E01.mkv"),
        )
        val sorted = NaturalEpisodeSorter.sortEpisodes(raw).map { it.name }
        assertEquals(
            listOf("Show.S01E01.mkv", "Show.S01E02.mkv", "Show.S01E10.mkv", "Show.S01E12.mkv"),
            sorted,
        )
    }

    @Test
    fun findMatchingSubtitleMatchesExactAndPrefix() {
        val v = video("Ep02.mkv")
        val sub1 = video("Ep01.srt")
        val sub2 = video("Ep02.zh.ass")
        assertEquals(sub2, NaturalEpisodeSorter.findMatchingSubtitle(v, listOf(sub1, sub2)))
        assertNull(NaturalEpisodeSorter.findMatchingSubtitle(video("Other.mkv"), listOf(sub1)))
    }

    @Test
    fun resolveHomeDeviceBadgeCoversAllOnlineOfflineStates() {
        val s1 = SmbServer(id = "1", name = "Home-NAS", host = "192.168.1.10", port = 445)
        val s2 = SmbServer(id = "2", name = "Studio-PC", host = "192.168.1.20", port = 445)

        // Empty
        val empty = resolveHomeDeviceBadge(emptyList(), emptyMap())
        assertEquals(HomeDeviceBadgeTone.EMPTY, empty.tone)

        // Checking (no probe results yet)
        val checking = resolveHomeDeviceBadge(listOf(s1, s2), emptyMap())
        assertEquals(HomeDeviceBadgeTone.CHECKING, checking.tone)
        assertEquals("2 台设备", checking.label)

        // All online
        val supported = SmbProtocolStatus.Supported(dialectLabel = "SMB 3.1.1")
        val allOn = resolveHomeDeviceBadge(listOf(s1, s2), mapOf("1" to supported, "2" to supported))
        assertEquals(HomeDeviceBadgeTone.ALL_ONLINE, allOn.tone)
        assertEquals("2 台在线", allOn.label)

        // Partial offline
        val partial = resolveHomeDeviceBadge(
            listOf(s1, s2),
            mapOf("1" to supported, "2" to SmbProtocolStatus.Offline),
        )
        assertEquals(HomeDeviceBadgeTone.PARTIAL_OFFLINE, partial.tone)
        assertEquals("1/2 在线", partial.label)

        // All offline
        val allOff = resolveHomeDeviceBadge(
            listOf(s1, s2),
            mapOf("1" to SmbProtocolStatus.Offline, "2" to SmbProtocolStatus.Offline),
        )
        assertEquals(HomeDeviceBadgeTone.ALL_OFFLINE, allOff.tone)
        assertEquals("2 台离线", allOff.label)
    }
}
