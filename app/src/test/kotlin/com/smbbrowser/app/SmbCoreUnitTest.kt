package com.smbbrowser.app

import com.smbbrowser.app.data.media.LrcParser
import com.smbbrowser.app.data.model.FileCategory
import com.smbbrowser.app.data.model.FileListSorter
import com.smbbrowser.app.data.model.SmbFileItem
import com.smbbrowser.app.data.model.SmbServer
import com.smbbrowser.app.data.model.SortConfig
import com.smbbrowser.app.data.model.SortDirection
import com.smbbrowser.app.data.model.SortField
import com.smbbrowser.app.data.smb.SmbAuthHelper
import com.smbbrowser.app.data.smb.SmbPathUtils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SmbCoreUnitTest {

    @Test
    fun pathNormalizationAndBreadcrumbs() {
        assertEquals("", SmbPathUtils.normalize("///"))
        assertEquals("Movies\\2026\\Action", SmbPathUtils.normalize("/Movies/2026/Action/"))
        assertEquals("Movies\\2026", SmbPathUtils.parentOf("Movies\\2026\\Action"))
        assertEquals("", SmbPathUtils.parentOf("Movies"))
        assertEquals("Movies\\Clip.mp4", SmbPathUtils.join("Movies", "Clip.mp4"))

        val crumbs = SmbPathUtils.breadcrumbs("Movies\\2026", rootLabel = "NAS")
        assertEquals(3, crumbs.size)
        assertEquals("NAS", crumbs[0].label)
        assertEquals("", crumbs[0].path)
        assertEquals("Movies", crumbs[1].label)
        assertEquals("Movies", crumbs[1].path)
        assertEquals("2026", crumbs[2].label)
        assertEquals("Movies\\2026", crumbs[2].path)
    }

    @Test
    fun entryNameValidation() {
        assertNull(SmbPathUtils.validateEntryName("我的文档 2026"))
        assertNotNull(SmbPathUtils.validateEntryName("   "))
        assertNotNull(SmbPathUtils.validateEntryName(".."))
        assertNotNull(SmbPathUtils.validateEntryName("bad/name"))
        assertNotNull(SmbPathUtils.validateEntryName("bad:name"))
    }

    @Test
    fun sizeFormattingAndCategories() {
        assertEquals("512 B", SmbPathUtils.formatSize(512))
        assertEquals("1.5 KB", SmbPathUtils.formatSize(1536))
        assertEquals("2.0 MB", SmbPathUtils.formatSize(2L * 1024 * 1024))

        val video = SmbFileItem("movie.MKV", "movie.MKV", false, 1000, 0)
        assertEquals(FileCategory.VIDEO, video.category)

        val folder = SmbFileItem("Photos", "Photos", true, 0, 0)
        assertEquals(FileCategory.FOLDER, folder.category)
    }

    @Test
    fun sorterFoldersFirstAndSearchFilter() {
        val items = listOf(
            SmbFileItem("zeta.txt", "zeta.txt", false, 500, 10),
            SmbFileItem("Alpha", "Alpha", true, 0, 5),
            SmbFileItem("beta.mp4", "beta.mp4", false, 2000, 20),
            SmbFileItem("Backup", "Backup", true, 0, 15),
        )

        val byName = FileListSorter.filterAndSort(items, "", SortConfig(SortField.NAME, SortDirection.ASC, true))
        assertEquals(listOf("Alpha", "Backup", "beta.mp4", "zeta.txt"), byName.map { it.name })

        val bySizeDesc = FileListSorter.filterAndSort(items, "", SortConfig(SortField.SIZE, SortDirection.DESC, true))
        assertEquals(listOf("Alpha", "Backup", "beta.mp4", "zeta.txt"), bySizeDesc.map { it.name })

        val filtered = FileListSorter.filterAndSort(items, "mp4", SortConfig())
        assertEquals(listOf("beta.mp4"), filtered.map { it.name })
    }

    @Test
    fun authCredentialParsingAndFallbackCandidates() {
        val domainUser = SmbAuthHelper.parseCredentials("MYPC\\Alice", "")
        assertEquals("Alice", domainUser.username)
        assertEquals("MYPC", domainUser.domain)

        val localDotUser = SmbAuthHelper.parseCredentials(".\\Bob", "")
        assertEquals("Bob", localDotUser.username)
        assertNull(localDotUser.domain)

        val msaServer = SmbServer(
            name = "Win11",
            host = "192.168.1.10",
            shareName = "Share",
            username = "alice@outlook.com",
            password = "secret",
        )
        val candidates = SmbAuthHelper.buildAuthCandidates(msaServer)
        assertEquals(listOf("", null, "MicrosoftAccount", "WORKGROUP"), candidates.map { it.domain })

        val guestServer = SmbServer(
            name = "GuestNAS",
            host = "192.168.1.11",
            shareName = "Public",
            isGuest = true,
        )
        assertEquals(2, SmbAuthHelper.buildAuthCandidates(guestServer).size)
    }

    @Test
    fun recentTimestampFormatsSixStagesInChinese() {
        val now = 1_765_360_000_000L
        assertEquals("5秒前", SmbPathUtils.formatRecentTimestamp(now - 5_000L, nowMillis = now))
        assertEquals("1分钟前", SmbPathUtils.formatRecentTimestamp(now - 65_000L, nowMillis = now))
        assertEquals("3小时前", SmbPathUtils.formatRecentTimestamp(now - 3L * 3600_000L, nowMillis = now))
        assertEquals("10天前", SmbPathUtils.formatRecentTimestamp(now - 10L * 24L * 3600_000L, nowMillis = now))
        val twoMonthsAgo = SmbPathUtils.formatRecentTimestamp(now - 60L * 24L * 3600_000L, nowMillis = now)
        assertTrue("Expected M月d日, got: $twoMonthsAgo", Regex("^\\d{1,2}月\\d{1,2}日$").matches(twoMonthsAgo))
        assertEquals("1年前", SmbPathUtils.formatRecentTimestamp(now - 400L * 24L * 3600_000L, nowMillis = now))
        assertEquals("", SmbPathUtils.formatRecentTimestamp(0L, nowMillis = now))
    }

    @Test
    fun filePreviewAndSubtitleClassification() {
        val pdf = SmbFileItem("report.PDF", "report.PDF", false, 1024, 0)
        assertTrue(pdf.isPdf)
        assertFalse(pdf.isTextPreviewable)

        val md = SmbFileItem("README.md", "README.md", false, 512, 0)
        assertTrue(md.isTextPreviewable)
        assertFalse(md.isPdf)

        val srt = SmbFileItem("movie.chs.srt", "movie.chs.srt", false, 200, 0)
        assertTrue(srt.isSubtitle)
        assertTrue(srt.isTextPreviewable)

        val lrc = SmbFileItem("song.lrc", "song.lrc", false, 200, 0)
        assertTrue(lrc.isLyrics)
        assertTrue(lrc.isTextPreviewable)

        val vid = SmbFileItem("clip.mp4", "clip.mp4", false, 5000, 0)
        assertTrue(vid.supportsThumbnail)
    }

    @Test
    fun lrcParserParsesAndFindsActiveLine() {
        val raw = """
            [ti:Sample]
            [00:05.50]第一句歌词
            [00:12.00][01:02.25]重复副歌
        """.trimIndent()

        val lines = LrcParser.parse(raw)
        assertEquals(3, lines.size)
        assertEquals(5500L, lines[0].timeMs)
        assertEquals("第一句歌词", lines[0].text)
        assertEquals(12000L, lines[1].timeMs)
        assertEquals(62250L, lines[2].timeMs)

        assertEquals(-1, LrcParser.activeIndexAt(lines, 1000L))
        assertEquals(0, LrcParser.activeIndexAt(lines, 6000L))
        assertEquals(1, LrcParser.activeIndexAt(lines, 15000L))
        assertEquals(2, LrcParser.activeIndexAt(lines, 70000L))
    }

    @Test
    fun transientTransportErrorClassification() {
        assertTrue(SmbAuthHelper.isTransientTransportError(java.net.SocketException("Connection reset by peer (ECONNRESET)")))
        assertTrue(SmbAuthHelper.isTransientTransportError(java.io.EOFException("Unexpected EOF")))
        assertTrue(SmbAuthHelper.isTransientTransportError(RuntimeException("STATUS_USER_SESSION_DELETED")))

        assertFalse(SmbAuthHelper.isTransientTransportError(RuntimeException("STATUS_LOGON_FAILURE")))
        assertFalse(SmbAuthHelper.isTransientTransportError(RuntimeException("STATUS_ACCESS_DENIED")))
        assertFalse(SmbAuthHelper.isTransientTransportError(RuntimeException("STATUS_OBJECT_NAME_NOT_FOUND")))
    }

    @Test
    fun appNavStateRouteResolutionAndExitToDeviceShares() {
        val srv = SmbServer(id = "s1", name = "Home-NAS", host = "192.168.1.10", shareName = "Movies")
        val initial = AppNavState()
        assertEquals(AppRoute.HOME, initial.resolveRoute(hasActiveBrowserController = false))

        val browsing = initial.copy(selectedServer = srv, activeShareName = "Movies")
        assertEquals(AppRoute.BROWSER, browsing.resolveRoute(hasActiveBrowserController = true))

        // Exiting to device shares clears shareName so it reliably lands on SHARES
        val shares = browsing.copy(selectedServer = srv.copy(shareName = ""), activeShareName = null)
        assertNull(shares.browsingServer)
        assertEquals(AppRoute.SHARES, shares.resolveRoute(hasActiveBrowserController = false))
    }

    @Test
    fun audioPlayModeNextIndexComputation() {
        val mgr = com.smbbrowser.app.data.media.AudioPlaybackManager
        val listLoop = com.smbbrowser.app.data.media.AudioPlayMode.LIST_LOOP
        val singleLoop = com.smbbrowser.app.data.media.AudioPlayMode.SINGLE_LOOP
        val sequential = com.smbbrowser.app.data.media.AudioPlayMode.SEQUENTIAL

        assertEquals(0, mgr.computeNextIndex(2, 3, listLoop, autoTriggered = true))
        assertEquals(1, mgr.computeNextIndex(1, 3, singleLoop, autoTriggered = true))
        assertEquals(2, mgr.computeNextIndex(1, 3, sequential, autoTriggered = true))
        assertNull(mgr.computeNextIndex(2, 3, sequential, autoTriggered = true))
        // Manual next always advances with wrap-around
        assertEquals(0, mgr.computeNextIndex(2, 3, singleLoop, autoTriggered = false))
        assertEquals(0, mgr.computeNextIndex(2, 3, sequential, autoTriggered = false))
    }

    @Test
    fun zipDirectoryListingAndPathSanitization() {
        val reader = com.smbbrowser.app.data.archive.ZipArchiveReader
        assertEquals("docs/readme.txt", reader.sanitizeEntryPath("/../docs\\./readme.txt"))

        val entries = listOf(
            com.smbbrowser.app.data.archive.ZipEntryMeta("docs/a.txt", "a.txt", false, 8, 10, 20, 0, false),
            com.smbbrowser.app.data.archive.ZipEntryMeta("docs/sub/b.png", "b.png", false, 8, 50, 100, 100, false),
            com.smbbrowser.app.data.archive.ZipEntryMeta("root.md", "root.md", false, 0, 5, 5, 200, false),
        )
        val rootNodes = reader.buildDirectoryListing(entries, "")
        assertEquals(2, rootNodes.size)
        assertTrue(rootNodes[0].isDirectory)
        assertEquals("docs", rootNodes[0].name)
        assertEquals(2, rootNodes[0].childCount)
        assertFalse(rootNodes[1].isDirectory)
        assertEquals("root.md", rootNodes[1].name)

        val docsNodes = reader.buildDirectoryListing(entries, "docs")
        assertEquals(2, docsNodes.size)
        assertEquals("sub", docsNodes[0].name)
        assertTrue(docsNodes[0].isDirectory)
        assertEquals("a.txt", docsNodes[1].name)

        // End-to-end real ZipOutputStream binary parse verification
        val baos = java.io.ByteArrayOutputStream()
        java.util.zip.ZipOutputStream(baos).use { zos ->
            zos.putNextEntry(java.util.zip.ZipEntry("测试目录/说明.txt"))
            zos.write("你好轻舟".toByteArray(Charsets.UTF_8))
            zos.closeEntry()
            zos.putNextEntry(java.util.zip.ZipEntry("hello.txt"))
            zos.write("hello world".toByteArray(Charsets.UTF_8))
            zos.closeEntry()
        }
        val zipBytes = baos.toByteArray()
        val parsed = reader.parseCentralDirectoryFromSource(zipBytes.size.toLong()) { offset, dst, dstOff, len ->
            val avail = (zipBytes.size - offset.toInt()).coerceAtMost(len)
            if (avail <= 0) -1 else {
                System.arraycopy(zipBytes, offset.toInt(), dst, dstOff, avail)
                avail
            }
        }
        assertEquals(2, parsed.size)
        assertEquals("测试目录/说明.txt", parsed[0].path)
        assertEquals("hello.txt", parsed[1].path)
    }
}
