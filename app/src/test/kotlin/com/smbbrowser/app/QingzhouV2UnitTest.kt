package com.smbbrowser.app

import com.smbbrowser.app.data.model.FavoriteFolder
import com.smbbrowser.app.data.model.FileCategory
import com.smbbrowser.app.data.model.SmbFileItem
import com.smbbrowser.app.data.model.SmbServer
import com.smbbrowser.app.data.smb.SmbPathUtils
import com.smbbrowser.app.data.storage.MediaIndexDatabase
import com.smbbrowser.app.data.storage.RecentFileRecord
import com.smbbrowser.app.ui.home.QuickMediaType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class QingzhouV2UnitTest {

    @Test
    fun ftsQueryBuilderSanitizesAndTokenizesSafely() {
        assertEquals("", MediaIndexDatabase.buildFtsQuery("   "))
        assertEquals("\"vacation\"*", MediaIndexDatabase.buildFtsQuery("vacation"))
        assertEquals("\"旅行\"* AND \"2026\"*", MediaIndexDatabase.buildFtsQuery("旅行   2026"))
        // Metacharacters like quotes, stars, parens, hyphens are stripped safely
        assertEquals("\"report\"* AND \"final\"*", MediaIndexDatabase.buildFtsQuery("\"report\"* (final)-"))
    }

    @Test
    fun recentFileRecordLocationLabelAndConversion() {
        val rootRec = RecentFileRecord(
            id = "s1|Media|clip.mp4",
            serverId = "s1",
            serverName = "HomeNAS",
            shareName = "Media",
            path = "clip.mp4",
            name = "clip.mp4",
            size = 4096L,
            lastModifiedMillis = 123456L,
            visitedAt = 999999L,
        )
        assertEquals("HomeNAS / Media", rootRec.locationLabel)
        assertEquals(FileCategory.VIDEO, rootRec.toSmbFileItem().category)

        val nestedRec = rootRec.copy(
            path = "Photos\\2026\\Summer\\beach.jpg",
            name = "beach.jpg",
        )
        assertEquals("HomeNAS / Media / Summer", nestedRec.locationLabel)
        assertEquals(FileCategory.IMAGE, nestedRec.toSmbFileItem().category)
    }

    @Test
    fun navigationViewModelPreservesCategorySheetAndFavoriteOrigin() {
        val vm = AppNavigationViewModel()
        val srv = SmbServer(id = "srv1", name = "Home-NAS", host = "192.168.1.2")
        val fav = FavoriteFolder(
            id = "fav1",
            serverId = "srv1",
            serverName = "Home-NAS",
            shareName = "Share",
            path = "Photos\\2026",
            label = "2026 照片",
        )
        val photo = SmbFileItem("a.jpg", "Photos\\2026\\a.jpg", false, 1024L, 100L)

        // Category sheet stays preserved across viewer open & close
        vm.setHomeCategory(QuickMediaType.PHOTOS)
        assertEquals(QuickMediaType.PHOTOS, vm.navState.value.activeHomeCategory)
        vm.openGallery(srv.copy(shareName = "Share"), listOf(photo), 0)
        assertEquals(AppRoute.GALLERY, vm.navState.value.resolveRoute(false))
        assertEquals(QuickMediaType.PHOTOS, vm.navState.value.activeHomeCategory)
        vm.closeGallery()
        assertEquals(AppRoute.HOME, vm.navState.value.resolveRoute(false))
        assertEquals(QuickMediaType.PHOTOS, vm.navState.value.activeHomeCategory)

        // Switching away from HOME tab clears category sheet
        vm.selectTab(HomeTab.DEVICES)
        assertNull(vm.navState.value.activeHomeCategory)

        // Favorite entry marks openedFromFavorite = true; goHome resets it
        vm.openFavorite(srv, fav)
        assertTrue(vm.navState.value.openedFromFavorite)
        assertEquals("Photos\\2026", vm.navState.value.activeInitialPath)
        vm.goHome()
        assertFalse(vm.navState.value.openedFromFavorite)
        assertEquals("", vm.navState.value.activeInitialPath)
    }

    @Test
    fun navigationViewModelClipboardLifecycle() {
        val vm = AppNavigationViewModel()
        val srv = SmbServer(id = "srv1", name = "Home-NAS", host = "192.168.1.2", shareName = "Docs")
        val doc = SmbFileItem("notes.md", "notes.md", false, 200L, 100L)

        assertNull(vm.navState.value.clipboard)
        vm.setClipboard(ClipboardMode.MOVE, srv, listOf(doc))
        val clip = vm.navState.value.clipboard
        assertNotNull(clip)
        assertEquals(ClipboardMode.MOVE, clip?.mode)
        assertEquals(1, clip?.items?.size)

        vm.clearClipboard()
        assertNull(vm.navState.value.clipboard)
    }

    @Test
    fun fileCategoryMatrixAndSpeedFormatting() {
        assertEquals(FileCategory.AUDIO, SmbFileItem("song.flac", "song.flac", false, 1, 0).category)
        assertEquals(FileCategory.DOCUMENT, SmbFileItem("book.pdf", "book.pdf", false, 1, 0).category)
        assertEquals(FileCategory.ARCHIVE, SmbFileItem("pack.zip", "pack.zip", false, 1, 0).category)
        assertEquals(FileCategory.CODE, SmbFileItem("Main.kt", "Main.kt", false, 1, 0).category)
        assertEquals(FileCategory.APK, SmbFileItem("app.apk", "app.apk", false, 1, 0).category)
        assertEquals(FileCategory.OTHER, SmbFileItem("data.bin", "data.bin", false, 1, 0).category)

        assertEquals("512 B/s", SmbPathUtils.formatSpeed(512L))
        assertEquals("1.0 MB/s", SmbPathUtils.formatSpeed(1024L * 1024L))
    }
}
