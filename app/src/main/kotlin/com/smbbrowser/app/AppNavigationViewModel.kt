package com.smbbrowser.app

import androidx.lifecycle.ViewModel
import com.smbbrowser.app.data.model.FavoriteFolder
import com.smbbrowser.app.data.model.SmbFileItem
import com.smbbrowser.app.data.model.SmbServer
import com.smbbrowser.app.ui.home.QuickMediaType
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class GalleryViewerState(
    val server: SmbServer,
    val images: List<SmbFileItem>,
    val initialIndex: Int,
)

data class VideoViewerState(
    val server: SmbServer,
    val item: SmbFileItem,
    val subtitles: List<SmbFileItem>,
    val playlist: List<SmbFileItem> = emptyList(),
)

data class AudioViewerState(
    val server: SmbServer,
    val item: SmbFileItem,
    val playlist: List<SmbFileItem>,
    val lyrics: List<SmbFileItem>,
)

data class FileViewerState(
    val server: SmbServer,
    val item: SmbFileItem,
)

enum class ClipboardMode {
    COPY,
    MOVE,
}

data class FileClipboard(
    val mode: ClipboardMode,
    val sourceServer: SmbServer,
    val items: List<SmbFileItem>,
)

enum class HomeTab(val label: String) {
    HOME("首页"),
    DEVICES("设备"),
    SETTINGS("设置"),
}

enum class AppRoute {
    ONBOARDING,
    VIDEO,
    AUDIO,
    GALLERY,
    TEXT,
    PDF,
    OFFICE,
    ZIP,
    BROWSER,
    SHARES,
    SETTINGS,
    DEVICES,
    HOME,
}

data class LaunchRect(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float,
) {
    val centerX: Float get() = ((left + right) * 0.5f).coerceIn(0.08f, 0.92f)
    val centerY: Float get() = ((top + bottom) * 0.5f).coerceIn(0.08f, 0.92f)
}

data class AppNavState(
    val activeTab: HomeTab = HomeTab.HOME,
    val activeHomeCategory: QuickMediaType? = null,
    val homeCategoryScrollPositions: Map<QuickMediaType, Pair<Int, Int>> = emptyMap(),
    val selectedServer: SmbServer? = null,
    val activeShareName: String? = null,
    val activeInitialPath: String = "",
    val openedFromFavorite: Boolean = false,
    val editingServer: SmbServer? = null,
    val showEditorSheet: Boolean = false,
    val showLanDiscoverySheet: Boolean = false,
    val showTransfersSheet: Boolean = false,
    val showOnboardingReplay: Boolean = false,
    val clipboard: FileClipboard? = null,
    val galleryState: GalleryViewerState? = null,
    val videoState: VideoViewerState? = null,
    val audioState: AudioViewerState? = null,
    val textViewerState: FileViewerState? = null,
    val pdfViewerState: FileViewerState? = null,
    val officeViewerState: FileViewerState? = null,
    val zipViewerState: FileViewerState? = null,
    val openPluginCenterTick: Int = 0,
    val launchOriginX: Float = 0.5f,
    val launchOriginY: Float = 0.5f,
    val launchRect: LaunchRect? = null,
) {
    val browsingServer: SmbServer?
        get() {
            val srv = selectedServer ?: return null
            val share = activeShareName?.takeIf { it.isNotBlank() } ?: srv.shareName.takeIf { it.isNotBlank() }
            return if (share != null) srv.copy(shareName = share) else null
        }

    fun resolveRoute(hasActiveBrowserController: Boolean): AppRoute = when {
        videoState != null -> AppRoute.VIDEO
        audioState != null -> AppRoute.AUDIO
        galleryState != null -> AppRoute.GALLERY
        textViewerState != null -> AppRoute.TEXT
        pdfViewerState != null -> AppRoute.PDF
        officeViewerState != null -> AppRoute.OFFICE
        zipViewerState != null -> AppRoute.ZIP
        hasActiveBrowserController && browsingServer != null -> AppRoute.BROWSER
        selectedServer != null -> AppRoute.SHARES
        activeTab == HomeTab.SETTINGS -> AppRoute.SETTINGS
        activeTab == HomeTab.DEVICES -> AppRoute.DEVICES
        else -> AppRoute.HOME
    }
}

class AppNavigationViewModel : ViewModel() {
    private val _navState = MutableStateFlow(AppNavState())
    val navState: StateFlow<AppNavState> = _navState.asStateFlow()

    fun openServer(server: SmbServer) {
        _navState.update {
            it.copy(
                selectedServer = server,
                activeShareName = server.shareName.takeIf { name -> name.isNotBlank() },
                activeInitialPath = "",
                openedFromFavorite = false,
            )
        }
    }

    fun openFavorite(server: SmbServer, favorite: FavoriteFolder) {
        _navState.update {
            it.copy(
                selectedServer = server,
                activeShareName = favorite.shareName,
                activeInitialPath = favorite.path,
                openedFromFavorite = true,
            )
        }
    }

    fun openFolderLocation(server: SmbServer, shareName: String, folderPath: String) {
        _navState.update {
            it.copy(
                activeHomeCategory = null,
                selectedServer = server,
                activeShareName = shareName,
                activeInitialPath = folderPath,
                openedFromFavorite = false,
            )
        }
    }

    fun selectShare(shareName: String) {
        _navState.update {
            it.copy(
                activeShareName = shareName,
                activeInitialPath = "",
                openedFromFavorite = false,
            )
        }
    }

    fun exitToDeviceShares() {
        _navState.update {
            it.copy(
                selectedServer = it.selectedServer?.copy(shareName = ""),
                activeShareName = null,
                activeInitialPath = "",
                openedFromFavorite = false,
            )
        }
    }

    fun goHome() {
        _navState.update {
            it.copy(
                selectedServer = null,
                activeShareName = null,
                activeInitialPath = "",
                openedFromFavorite = false,
            )
        }
    }

    fun openEditor(server: SmbServer?) {
        _navState.update { it.copy(editingServer = server, showEditorSheet = true) }
    }

    fun closeEditor() {
        _navState.update { it.copy(showEditorSheet = false) }
    }

    fun setLanDiscoveryVisible(visible: Boolean) {
        _navState.update { it.copy(showLanDiscoverySheet = visible) }
    }

    fun setTransfersVisible(visible: Boolean) {
        _navState.update { it.copy(showTransfersSheet = visible) }
    }

    fun selectTab(tab: HomeTab) {
        _navState.update {
            it.copy(
                activeTab = tab,
                activeHomeCategory = if (tab == HomeTab.HOME) it.activeHomeCategory else null,
                selectedServer = null,
                activeShareName = null,
                activeInitialPath = "",
                openedFromFavorite = false,
            )
        }
    }

    fun setHomeCategory(category: QuickMediaType?) {
        _navState.update {
            it.copy(
                activeHomeCategory = category,
                homeCategoryScrollPositions = if (category == null) emptyMap() else it.homeCategoryScrollPositions,
            )
        }
    }

    fun updateHomeCategoryScroll(type: QuickMediaType, index: Int, offset: Int) {
        _navState.update {
            val current = it.homeCategoryScrollPositions[type]
            if (current?.first == index && current.second == offset) {
                it
            } else {
                it.copy(homeCategoryScrollPositions = it.homeCategoryScrollPositions + (type to (index to offset)))
            }
        }
    }

    fun setClipboard(mode: ClipboardMode, sourceServer: SmbServer, items: List<SmbFileItem>) {
        if (items.isEmpty()) return
        _navState.update { it.copy(clipboard = FileClipboard(mode, sourceServer, items)) }
    }

    fun clearClipboard() {
        _navState.update { it.copy(clipboard = null) }
    }

    fun setSettingsVisible(visible: Boolean) {
        _navState.update {
            it.copy(activeTab = if (visible) HomeTab.SETTINGS else HomeTab.HOME)
        }
    }

    fun replayOnboarding() {
        _navState.update { it.copy(activeTab = HomeTab.HOME, showOnboardingReplay = true) }
    }

    fun finishOnboardingReplay() {
        _navState.update { it.copy(showOnboardingReplay = false) }
    }

    fun completeOnboarding(goToDevices: Boolean, launchLanScan: Boolean) {
        _navState.update {
            it.copy(
                showOnboardingReplay = false,
                activeTab = if (goToDevices) HomeTab.DEVICES else it.activeTab,
                showLanDiscoverySheet = launchLanScan || it.showLanDiscoverySheet,
            )
        }
    }

    fun finishLanQuickConnect(server: SmbServer, openImmediately: Boolean) {
        _navState.update {
            it.copy(
                showLanDiscoverySheet = false,
                activeTab = HomeTab.DEVICES,
                selectedServer = if (openImmediately) server else it.selectedServer,
                activeShareName = if (openImmediately) {
                    server.shareName.takeIf { name -> name.isNotBlank() }
                } else {
                    it.activeShareName
                },
                activeInitialPath = if (openImmediately) "" else it.activeInitialPath,
                openedFromFavorite = false,
            )
        }
    }

    fun openGallery(server: SmbServer, images: List<SmbFileItem>, initialIndex: Int) {
        _navState.update { it.copy(galleryState = GalleryViewerState(server, images, initialIndex)) }
    }

    fun closeGallery() {
        _navState.update { it.copy(galleryState = null) }
    }

    fun openVideo(
        server: SmbServer,
        item: SmbFileItem,
        subtitles: List<SmbFileItem>,
        playlist: List<SmbFileItem> = emptyList(),
    ) {
        val list = if (playlist.isNotEmpty()) playlist else listOf(item)
        _navState.update { it.copy(videoState = VideoViewerState(server, item, subtitles, list)) }
    }

    fun selectVideoEpisode(nextItem: SmbFileItem) {
        _navState.update { state ->
            val current = state.videoState ?: return@update state
            state.copy(videoState = current.copy(item = nextItem))
        }
    }

    fun closeVideo() {
        _navState.update { it.copy(videoState = null) }
    }

    fun openAudio(
        server: SmbServer,
        item: SmbFileItem,
        playlist: List<SmbFileItem>,
        lyrics: List<SmbFileItem>,
    ) {
        _navState.update { it.copy(audioState = AudioViewerState(server, item, playlist, lyrics)) }
    }

    fun closeAudio() {
        _navState.update { it.copy(audioState = null) }
    }

    fun openText(server: SmbServer, item: SmbFileItem) {
        _navState.update { it.copy(textViewerState = FileViewerState(server, item)) }
    }

    fun closeText() {
        _navState.update { it.copy(textViewerState = null) }
    }

    fun openPdf(server: SmbServer, item: SmbFileItem) {
        _navState.update { it.copy(pdfViewerState = FileViewerState(server, item)) }
    }

    fun closePdf() {
        _navState.update { it.copy(pdfViewerState = null) }
    }

    fun openOffice(server: SmbServer, item: SmbFileItem) {
        _navState.update { it.copy(officeViewerState = FileViewerState(server, item)) }
    }

    fun closeOffice() {
        _navState.update { it.copy(officeViewerState = null) }
    }

    fun openPluginCenter() {
        _navState.update {
            it.copy(
                activeTab = HomeTab.SETTINGS,
                activeHomeCategory = null,
                selectedServer = null,
                activeShareName = null,
                activeInitialPath = "",
                openedFromFavorite = false,
                openPluginCenterTick = it.openPluginCenterTick + 1,
            )
        }
    }

    fun openZip(server: SmbServer, item: SmbFileItem) {
        _navState.update { it.copy(zipViewerState = FileViewerState(server, item)) }
    }

    fun closeZip() {
        _navState.update { it.copy(zipViewerState = null) }
    }

    fun setLaunchOrigin(x: Float, y: Float) {
        _navState.update {
            it.copy(
                launchOriginX = x.coerceIn(0.08f, 0.92f),
                launchOriginY = y.coerceIn(0.08f, 0.92f),
                launchRect = null,
            )
        }
    }

    fun setLaunchRect(left: Float, top: Float, right: Float, bottom: Float) {
        val l = left.coerceIn(0f, 0.96f)
        val t = top.coerceIn(0f, 0.96f)
        val r = right.coerceIn(l + 0.04f, 1f)
        val b = bottom.coerceIn(t + 0.04f, 1f)
        val rect = LaunchRect(l, t, r, b)
        _navState.update {
            it.copy(
                launchOriginX = rect.centerX,
                launchOriginY = rect.centerY,
                launchRect = rect,
            )
        }
    }

    fun clearLaunchRect() {
        _navState.update { it.copy(launchRect = null) }
    }
}
