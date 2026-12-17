package com.smbbrowser.app

import com.smbbrowser.app.data.model.FavoriteFolder
import com.smbbrowser.app.data.model.SmbFileItem
import com.smbbrowser.app.data.model.SmbServer
import com.smbbrowser.app.ui.home.QuickMediaType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AppNavigationViewModelTest {

    private val sampleServer = SmbServer(
        id = "srv-1",
        name = "NAS",
        host = "192.168.1.10",
        port = 445,
        shareName = "",
    )

    private val sampleFile = SmbFileItem(
        name = "demo.mp4",
        path = "Movies/demo.mp4",
        isDirectory = false,
        size = 1024L,
        lastModifiedMillis = 1700000000000L,
    )

    @Test
    fun `root tab selection resolves matching route and clears server stack`() {
        val vm = AppNavigationViewModel()
        assertEquals(AppRoute.HOME, vm.navState.value.resolveRoute(false))

        vm.openServer(sampleServer)
        assertEquals(AppRoute.SHARES, vm.navState.value.resolveRoute(false))

        vm.selectTab(HomeTab.DEVICES)
        assertEquals(HomeTab.DEVICES, vm.navState.value.activeTab)
        assertEquals(AppRoute.DEVICES, vm.navState.value.resolveRoute(false))
        assertNull(vm.navState.value.selectedServer)

        vm.selectTab(HomeTab.SETTINGS)
        assertEquals(AppRoute.SETTINGS, vm.navState.value.resolveRoute(false))
    }

    @Test
    fun `openFolderLocation dismisses category sheet and navigates straight to browser target`() {
        val vm = AppNavigationViewModel()
        vm.setHomeCategory(QuickMediaType.PHOTOS)
        vm.updateHomeCategoryScroll(QuickMediaType.PHOTOS, 12, 48)
        assertEquals(QuickMediaType.PHOTOS, vm.navState.value.activeHomeCategory)

        vm.openFolderLocation(sampleServer, "Photos", "2026/Trip")
        val state = vm.navState.value
        assertNull(state.activeHomeCategory)
        assertEquals("Photos", state.browsingServer?.shareName)
        assertEquals("2026/Trip", state.activeInitialPath)
        assertFalse(state.openedFromFavorite)
        assertEquals(AppRoute.BROWSER, state.resolveRoute(hasActiveBrowserController = true))
    }

    @Test
    fun `home category scroll memory persists while open and resets on dismiss`() {
        val vm = AppNavigationViewModel()
        vm.setHomeCategory(QuickMediaType.DOCUMENTS)
        vm.updateHomeCategoryScroll(QuickMediaType.DOCUMENTS, 8, 120)
        assertEquals(8 to 120, vm.navState.value.homeCategoryScrollPositions[QuickMediaType.DOCUMENTS])

        // Dismiss clears scroll memory
        vm.setHomeCategory(null)
        assertTrue(vm.navState.value.homeCategoryScrollPositions.isEmpty())
    }

    @Test
    fun `favorite open and exitToDeviceShares transition cleanly`() {
        val vm = AppNavigationViewModel()
        val fav = FavoriteFolder(
            id = "fav-1",
            serverId = sampleServer.id,
            serverName = sampleServer.name,
            shareName = "Media",
            path = "Anime",
            label = "Anime",
        )
        vm.openFavorite(sampleServer, fav)
        assertTrue(vm.navState.value.openedFromFavorite)
        assertEquals("Media", vm.navState.value.activeShareName)
        assertEquals("Anime", vm.navState.value.activeInitialPath)

        vm.exitToDeviceShares()
        assertFalse(vm.navState.value.openedFromFavorite)
        assertNull(vm.navState.value.activeShareName)
        assertEquals(AppRoute.SHARES, vm.navState.value.resolveRoute(false))

        vm.goHome()
        assertNull(vm.navState.value.selectedServer)
        assertEquals(AppRoute.HOME, vm.navState.value.resolveRoute(false))
    }

    @Test
    fun `viewer overlays take route precedence and launch origin clamps safely`() {
        val vm = AppNavigationViewModel()
        vm.openVideo(sampleServer, sampleFile, emptyList())
        assertEquals(AppRoute.VIDEO, vm.navState.value.resolveRoute(true))
        vm.closeVideo()
        assertEquals(AppRoute.HOME, vm.navState.value.resolveRoute(false))

        vm.openPluginCenter()
        assertEquals(HomeTab.SETTINGS, vm.navState.value.activeTab)
        assertEquals(1, vm.navState.value.openPluginCenterTick)

        vm.setLaunchOrigin(-1f, 5f)
        assertEquals(0.08f, vm.navState.value.launchOriginX, 0.0001f)
        assertEquals(0.92f, vm.navState.value.launchOriginY, 0.0001f)
        assertNull(vm.navState.value.launchRect)

        vm.setLaunchRect(0.04f, 0.40f, 0.96f, 0.50f)
        val rect = vm.navState.value.launchRect!!
        assertEquals(0.04f, rect.left, 0.0001f)
        assertEquals(0.40f, rect.top, 0.0001f)
        assertEquals(0.96f, rect.right, 0.0001f)
        assertEquals(0.50f, rect.bottom, 0.0001f)
        assertEquals(0.50f, rect.centerX, 0.0001f)
        assertEquals(0.45f, rect.centerY, 0.0001f)

        vm.clearLaunchRect()
        assertNull(vm.navState.value.launchRect)
    }

    @Test
    fun `repeated Shares and Browser transitions preserve clean server state`() {
        val vm = AppNavigationViewModel()
        vm.openServer(sampleServer)
        repeat(5) { idx ->
            val share = if (idx % 2 == 0) "Media" else "Docs"
            vm.selectShare(share)
            assertEquals(share, vm.navState.value.browsingServer?.shareName)
            assertEquals(AppRoute.BROWSER, vm.navState.value.resolveRoute(hasActiveBrowserController = true))

            vm.exitToDeviceShares()
            assertNull(vm.navState.value.activeShareName)
            assertEquals(sampleServer.id, vm.navState.value.selectedServer?.id)
            assertEquals(AppRoute.SHARES, vm.navState.value.resolveRoute(hasActiveBrowserController = false))
        }
    }

    @Test
    fun `opening and closing viewer from category sheet keeps category sheet active`() {
        val vm = AppNavigationViewModel()
        vm.setHomeCategory(QuickMediaType.AUDIO)
        vm.updateHomeCategoryScroll(QuickMediaType.AUDIO, 5, 64)
        vm.setLaunchRect(0.04f, 0.55f, 0.96f, 0.65f)

        vm.openAudio(sampleServer, sampleFile, listOf(sampleFile), emptyList())
        assertEquals(AppRoute.AUDIO, vm.navState.value.resolveRoute(false))
        assertEquals(QuickMediaType.AUDIO, vm.navState.value.activeHomeCategory)

        vm.closeAudio()
        assertEquals(AppRoute.HOME, vm.navState.value.resolveRoute(false))
        assertEquals(QuickMediaType.AUDIO, vm.navState.value.activeHomeCategory)
        assertEquals(5 to 64, vm.navState.value.homeCategoryScrollPositions[QuickMediaType.AUDIO])
    }

    @Test
    fun `clipboard copy, move and clear operations update state cleanly`() {
        val vm = AppNavigationViewModel()
        vm.setClipboard(ClipboardMode.COPY, sampleServer, emptyList())
        assertNull(vm.navState.value.clipboard)

        vm.setClipboard(ClipboardMode.MOVE, sampleServer, listOf(sampleFile))
        assertEquals(ClipboardMode.MOVE, vm.navState.value.clipboard?.mode)
        assertEquals(1, vm.navState.value.clipboard?.items?.size)

        vm.clearClipboard()
        assertNull(vm.navState.value.clipboard)
    }

    @Test
    fun `completeOnboarding routes first-run users to Devices and optional LAN scan`() {
        val vm = AppNavigationViewModel()
        vm.completeOnboarding(goToDevices = true, launchLanScan = true)
        assertEquals(HomeTab.DEVICES, vm.navState.value.activeTab)
        assertTrue(vm.navState.value.showLanDiscoverySheet)
        assertFalse(vm.navState.value.showOnboardingReplay)

        vm.finishLanQuickConnect(sampleServer, openImmediately = true)
        assertFalse(vm.navState.value.showLanDiscoverySheet)
        assertEquals(HomeTab.DEVICES, vm.navState.value.activeTab)
        assertEquals(sampleServer.id, vm.navState.value.selectedServer?.id)
        assertEquals(AppRoute.SHARES, vm.navState.value.resolveRoute(false))
    }
}
