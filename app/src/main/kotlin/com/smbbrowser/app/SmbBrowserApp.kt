package com.smbbrowser.app

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.core.animateDp
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.lifecycle.viewmodel.compose.viewModel
import com.smbbrowser.app.data.media.AudioPlaybackManager
import com.smbbrowser.app.data.media.NaturalEpisodeSorter
import com.smbbrowser.app.data.model.FileCategory
import com.smbbrowser.app.data.model.SmbFileItem
import com.smbbrowser.app.data.model.SmbServer
import com.smbbrowser.app.data.smb.SmbPathUtils
import com.smbbrowser.app.data.storage.RecentFileRecord
import com.smbbrowser.app.data.storage.ThemeMode
import com.smbbrowser.app.data.transfer.ExternalFileOpener
import com.smbbrowser.app.service.KeepAliveService
import com.smbbrowser.app.ui.browser.BrowserController
import com.smbbrowser.app.ui.browser.BrowserEvent
import com.smbbrowser.app.ui.browser.BrowserScreen
import kotlinx.coroutines.delay
import com.smbbrowser.app.ui.common.EmphasizedAccelerateEasing
import com.smbbrowser.app.ui.common.EmphasizedDecelerateEasing
import com.smbbrowser.app.ui.common.QingzhouLaunchSplash
import com.smbbrowser.app.ui.common.QingzhouSnackbarHost
import com.smbbrowser.app.ui.common.QingzhouTopActionOverlay
import com.smbbrowser.app.ui.common.rememberLiveServerProtocols
import com.smbbrowser.app.ui.common.LocalReduceMotion
import com.smbbrowser.app.ui.home.CategoryMediaSheet
import com.smbbrowser.app.ui.home.HomeScreen
import com.smbbrowser.app.ui.home.QingzhouFloatingDock
import com.smbbrowser.app.ui.media.AudioPlayerScreen
import com.smbbrowser.app.ui.media.ImageGalleryScreen
import com.smbbrowser.app.ui.media.OfficeViewerScreen
import com.smbbrowser.app.ui.media.PdfViewerScreen
import com.smbbrowser.app.ui.plugin.PluginInstallPromptDialog
import com.smbbrowser.plugin.sdk.QingzhouPluginIds
import com.smbbrowser.app.ui.media.TextViewerScreen
import com.smbbrowser.app.ui.media.VideoPlayerScreen
import com.smbbrowser.app.ui.media.ZipViewerScreen
import com.smbbrowser.app.ui.onboarding.OnboardingDialog
import com.smbbrowser.app.ui.servers.LanDiscoverySheet
import com.smbbrowser.app.ui.servers.ServerEditorSheet
import com.smbbrowser.app.ui.servers.ServersScreen
import com.smbbrowser.app.ui.servers.SharesScreen
import com.smbbrowser.app.ui.settings.SettingsScreen
import com.smbbrowser.app.ui.theme.SmbBrowserTheme
import com.smbbrowser.app.ui.transfers.TransfersSheet
import com.smbbrowser.app.ui.update.UpdateDialog
import kotlinx.coroutines.launch

import com.smbbrowser.app.ui.media.MiniAudioPlayerOverlay

@Composable
fun SmbBrowserApp(
    navViewModel: AppNavigationViewModel = viewModel(),
) {
    val activityContext = LocalContext.current
    val appContext = activityContext.applicationContext
    val container = remember(appContext) { SmbBrowserApplication.containerOf(appContext) }
    val scope = rememberCoroutineScope()

    val serverRepository = container.serverRepository
    val settingsRepository = container.settingsRepository
    val favoritesRepository = container.favoritesRepository
    val recentFilesRepository = container.recentFilesRepository
    val smbClient = container.smbClient
    val thumbnailLoader = container.thumbnailLoader
    val mediaPrewarmIndexer = container.mediaPrewarmIndexer
    val lanScanner = container.lanScanner
    val transferManager = container.transferManager
    val zipArchiveReader = container.zipArchiveReader
    val appUpdateManager = container.appUpdateManager
    val pluginManager = container.pluginManager

    val servers by serverRepository.servers.collectAsState()
    val favorites by favoritesRepository.favorites.collectAsState()
    val recentFiles by recentFilesRepository.recentFiles.collectAsState()
    val indexedMedia by recentFilesRepository.indexedMedia.collectAsState()
    val totalIndexedCount by recentFilesRepository.totalIndexedCount.collectAsState()
    val prewarmStatus by mediaPrewarmIndexer.status.collectAsState()
    val appSettings by settingsRepository.settings.collectAsState()
    val transferTasks by transferManager.tasks.collectAsState()
    val updateState by appUpdateManager.state.collectAsState()
    val pluginItems by pluginManager.plugins.collectAsState()
    val nav by navViewModel.navState.collectAsState()
    val activeTransferCount = remember(transferTasks) { transferTasks.count { it.isActive } }
    val serverProtocols = rememberLiveServerProtocols(servers, nav.activeTab, nav.browsingServer == null && nav.videoState == null)

    LaunchedEffect(servers.map { it.id }, appSettings.enableThumbnails) {
        if (servers.isNotEmpty()) {
            mediaPrewarmIndexer.triggerPrewarm(
                servers = servers,
                enableThumbnails = appSettings.enableThumbnails,
                force = false,
            )
        }
    }

    LaunchedEffect(Unit) {
        pluginManager.refreshInstalledStates()
        appUpdateManager.cleanupOldApks()
        delay(3000L)
        appUpdateManager.checkIfDueOnStartup()
    }

    LaunchedEffect(activeTransferCount, appSettings.backgroundKeepAlive) {
        KeepAliveService.updateRuntimeState(
            context = appContext,
            transferCount = activeTransferCount,
            keepAlive = appSettings.backgroundKeepAlive,
        )
    }

    val useDarkTheme = when (appSettings.themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    SmbBrowserTheme(
        darkTheme = useDarkTheme,
        dynamicColor = appSettings.dynamicColor,
    ) {
        val browsingServer = nav.browsingServer
        val activeController = remember(
            browsingServer?.id,
            browsingServer?.shareName,
            nav.activeInitialPath,
        ) {
            browsingServer?.let { srv ->
                BrowserController(
                    server = srv,
                    smbClient = smbClient,
                    serverRepository = serverRepository,
                    transferManager = transferManager,
                    initialPath = nav.activeInitialPath,
                    initialViewMode = appSettings.defaultViewMode,
                    showHiddenFiles = appSettings.showHiddenFiles,
                    onDirectoryLoaded = { loadedSrv, items ->
                        recentFilesRepository.indexDirectoryFiles(loadedSrv, items)
                    },
                )
            }
        }

        LaunchedEffect(activeController, appSettings.showHiddenFiles) {
            activeController?.setShowHiddenFiles(appSettings.showHiddenFiles)
        }

        val snackbarHostState = remember { SnackbarHostState() }
        val showDownloadQueuedNotice: (String) -> Unit = { fileName ->
            scope.launch {
                snackbarHostState.currentSnackbarData?.dismiss()
                val res = snackbarHostState.showSnackbar(
                    message = "已加入下载队列：$fileName",
                    actionLabel = "查看",
                    duration = SnackbarDuration.Short,
                )
                if (res == SnackbarResult.ActionPerformed) {
                    navViewModel.setTransfersVisible(true)
                }
            }
        }

        var pendingPluginPrompt by remember { mutableStateOf<Triple<String, SmbServer, SmbFileItem>?>(null) }
    var isSettingsSubPage by remember { mutableStateOf(false) }
    var homeInlineSearchActive by remember { mutableStateOf(false) }
    var devicesSearchActive by remember { mutableStateOf(false) }
    var settingsSearchActive by remember { mutableStateOf(false) }
    var launchSplashVisible by remember { mutableStateOf(!appSettings.reduceMotion) }
    var chromeEntranceStarted by remember { mutableStateOf(appSettings.reduceMotion) }
    var dockEntranceStarted by remember { mutableStateOf(appSettings.reduceMotion) }
    LaunchedEffect(Unit) {
        if (!appSettings.reduceMotion) {
            delay(320L)
            launchSplashVisible = false
            chromeEntranceStarted = true
            delay(115L)
            dockEntranceStarted = true
        } else {
            chromeEntranceStarted = true
            dockEntranceStarted = true
            launchSplashVisible = false
        }
    }
    val openViaPlugin: (String, SmbServer, SmbFileItem) -> Unit = { pluginId, targetSrv, targetItem ->
            when (pluginId) {
                QingzhouPluginIds.OFFICE -> {
                    if (pluginManager.loadOfficeService() != null) {
                        navViewModel.openOffice(targetSrv, targetItem)
                    } else {
                        pendingPluginPrompt = Triple(pluginId, targetSrv, targetItem)
                    }
                }
                QingzhouPluginIds.ARCHIVE -> {
                    if (pluginManager.loadArchiveService() != null) {
                        navViewModel.openZip(targetSrv, targetItem)
                    } else {
                        pendingPluginPrompt = Triple(pluginId, targetSrv, targetItem)
                    }
                }
                else -> pendingPluginPrompt = Triple(pluginId, targetSrv, targetItem)
            }
        }

        val openItemExternally: (SmbServer, SmbFileItem) -> Unit = { targetSrv, targetItem ->
            scope.launch {
                snackbarHostState.currentSnackbarData?.dismiss()
                val hintJob = launch {
                    snackbarHostState.showSnackbar(
                        message = "正在缓存并准备外部打开：${targetItem.name}",
                        duration = SnackbarDuration.Short,
                    )
                }
                val res = transferManager.downloadToCacheForOpen(targetSrv, targetItem)
                hintJob.cancel()
                snackbarHostState.currentSnackbarData?.dismiss()
                res.onSuccess { localFile ->
                    ExternalFileOpener.openLocalFile(
                        context = activityContext,
                        file = localFile,
                        displayName = targetItem.name,
                    ).onFailure {
                        snackbarHostState.showSnackbar("未找到可打开此类型文件的应用")
                    }
                }.onFailure { err ->
                    snackbarHostState.showSnackbar(err.localizedMessage ?: "缓存文件失败，无法外部打开")
                }
            }
        }

        DisposableEffect(activeController) {
            onDispose {
                snackbarHostState.currentSnackbarData?.dismiss()
                activeController?.dispose()
            }
        }

        val uploadPicker = rememberLauncherForActivityResult(
            contract = ActivityResultContracts.OpenMultipleDocuments(),
        ) { uris ->
            if (uris.isNotEmpty()) activeController?.uploadUris(uris)
        }

        val downloadDirPicker = rememberLauncherForActivityResult(
            contract = ActivityResultContracts.OpenDocumentTree(),
        ) { treeUri ->
            if (treeUri != null) {
                runCatching {
                    val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                    appContext.contentResolver.takePersistableUriPermission(treeUri, flags)
                }
                settingsRepository.setCustomDownloadTree(treeUri)
            }
        }

        LaunchedEffect(activeController) {
            val controller = activeController ?: return@LaunchedEffect
            controller.events.collect { event ->
                when (event) {
                    is BrowserEvent.ShowMessage -> {
                        scope.launch {
                            snackbarHostState.currentSnackbarData?.dismiss()
                            val isTransferNotice = event.message.contains("下载队列") || event.message.contains("上传队列")
                            val result = snackbarHostState.showSnackbar(
                                message = event.message,
                                actionLabel = if (isTransferNotice) "查看" else null,
                                duration = if (isTransferNotice) SnackbarDuration.Long else SnackbarDuration.Short,
                            )
                            if (result == SnackbarResult.ActionPerformed && isTransferNotice) {
                                navViewModel.setTransfersVisible(true)
                            }
                        }
                    }
                    is BrowserEvent.OpenLocalFile -> {
                        ExternalFileOpener.openLocalFile(
                            context = activityContext,
                            file = event.file,
                            displayName = event.file.name,
                            mimeType = event.mimeType,
                        ).onFailure {
                            scope.launch { snackbarHostState.showSnackbar("未找到可打开此类型文件的应用") }
                        }
                    }
                }
            }
        }

        val currentRoute = nav.resolveRoute(
            hasActiveBrowserController = activeController != null,
        )
        val showOnboardingDialog = !appSettings.hasCompletedOnboarding || nav.showOnboardingReplay

        val viewerRoutes = remember {
            setOf(
                AppRoute.VIDEO,
                AppRoute.AUDIO,
                AppRoute.GALLERY,
                AppRoute.TEXT,
                AppRoute.PDF,
                AppRoute.OFFICE,
                AppRoute.ZIP,
            )
        }

        // Retain last non-null route payloads so exiting routes never collapse to a blank
        // background frame while AnimatedContent is still playing their exit animation.
        var cachedVideoState by remember { mutableStateOf(nav.videoState) }
        nav.videoState?.let { cachedVideoState = it }
        var cachedAudioState by remember { mutableStateOf(nav.audioState) }
        nav.audioState?.let { cachedAudioState = it }
        var cachedGalleryState by remember { mutableStateOf(nav.galleryState) }
        nav.galleryState?.let { cachedGalleryState = it }
        var cachedTextState by remember { mutableStateOf(nav.textViewerState) }
        nav.textViewerState?.let { cachedTextState = it }
        var cachedPdfState by remember { mutableStateOf(nav.pdfViewerState) }
        nav.pdfViewerState?.let { cachedPdfState = it }
        var cachedOfficeState by remember { mutableStateOf(nav.officeViewerState) }
        nav.officeViewerState?.let { cachedOfficeState = it }
        var cachedZipState by remember { mutableStateOf(nav.zipViewerState) }
        nav.zipViewerState?.let { cachedZipState = it }
        var cachedSelectedServer by remember { mutableStateOf(nav.selectedServer) }
        nav.selectedServer?.let { cachedSelectedServer = it }
        var cachedBrowserController by remember { mutableStateOf(activeController) }
        activeController?.let { cachedBrowserController = it }
        var cachedBrowsingServer by remember { mutableStateOf(browsingServer) }
        browsingServer?.let { cachedBrowsingServer = it }

        CompositionLocalProvider(
            LocalContentColor provides MaterialTheme.colorScheme.onBackground,
            LocalReduceMotion provides appSettings.reduceMotion,
        ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background),
        ) {
            val reduceMotion = LocalReduceMotion.current
            val rootTabRoutes = setOf(AppRoute.HOME, AppRoute.DEVICES, AppRoute.SETTINGS)
            val plumBackdropRoutes = setOf(
                AppRoute.HOME,
                AppRoute.DEVICES,
                AppRoute.SETTINGS,
                AppRoute.SHARES,
                AppRoute.BROWSER,
            )
            val viewerRoute: AppRoute? = currentRoute.takeIf { it in viewerRoutes }
            val navOverlayRoute: AppRoute? = when {
                currentRoute == AppRoute.ONBOARDING -> null
                activeController != null && browsingServer != null -> AppRoute.BROWSER
                nav.selectedServer != null -> AppRoute.SHARES
                else -> null
            }
            // Single stationary 3D "Plum Blossoms in Snow" stage shared across Root Tabs, Shares, and Browser:
            // stays 100% anchored while only foreground pages glide over it; auto-pauses when viewing files.
            com.smbbrowser.app.ui.common.PlumSnowBackdrop(
                enabled = appSettings.plumSnowBackdrop,
                active = currentRoute in plumBackdropRoutes,
                modifier = Modifier.fillMaxSize(),
            )
            // Root Tab Host hides ONLY when Shares/Browser is active — opening a Viewer from Browser
            // keeps navOverlayRoute == BROWSER so Home NEVER flashes behind the unfolding curtain!
            val isNavOverlayActive = navOverlayRoute != null
            val rootHostAlpha by animateFloatAsState(
                targetValue = if (isNavOverlayActive) 0f else 1f,
                animationSpec = if (reduceMotion) snap() else tween(
                    durationMillis = if (isNavOverlayActive) 150 else 185,
                    easing = if (isNavOverlayActive) EmphasizedAccelerateEasing else EmphasizedDecelerateEasing,
                ),
                label = "root_host_alpha",
            )
            val rootHostScale by animateFloatAsState(
                targetValue = if (isNavOverlayActive) 0.965f else 1f,
                animationSpec = if (reduceMotion) snap() else spring(dampingRatio = 0.90f, stiffness = 420f),
                label = "root_host_scale",
            )
            val rootHostShiftFrac by animateFloatAsState(
                targetValue = if (isNavOverlayActive) -0.06f else 0f,
                animationSpec = if (reduceMotion) snap() else spring(dampingRatio = 0.90f, stiffness = 420f),
                label = "root_host_shift",
            )
            // Zero-Scroll Keep-Alive GPU Sliding Tab Host:
            // 1) All 3 root tabs stay pre-mounted & alive (zero cold-composition pause).
            // 2) Pure 100%-opaque side-by-side GPU glide strictly driven by nav.activeTab.
            // 3) Zero ScrollableState / BringIntoView / PagerState — mathematically impossible
            //    for IME / focus / BringIntoView to ever drift the visual tab away from the Dock!
            val animatedTabPos by animateFloatAsState(
                targetValue = nav.activeTab.ordinal.toFloat(),
                animationSpec = if (reduceMotion) snap() else spring(dampingRatio = 0.90f, stiffness = 420f),
                label = "root_tab_glide",
            )
            val openHomeRecord: (RecentFileRecord) -> Unit = remember(servers, recentFiles, indexedMedia) {
                { rec ->
                    val baseServer = servers.firstOrNull { it.id == rec.serverId }
                    if (baseServer != null) {
                        val targetSrv = baseServer.copy(shareName = rec.shareName)
                        val fileItem = rec.toSmbFileItem()
                        recentFilesRepository.recordVisit(targetSrv, fileItem)
                        when (fileItem.category) {
                            FileCategory.IMAGE -> {
                                val all = recentFiles + indexedMedia
                                val list = NaturalEpisodeSorter.sameServerCategoryItems(all, rec, fileItem, FileCategory.IMAGE)
                                val idx = list.indexOfFirst { it.path == fileItem.path }.coerceAtLeast(0)
                                navViewModel.openGallery(targetSrv, list, idx)
                            }
                            FileCategory.VIDEO -> {
                                if (AudioPlaybackManager.state.value.isPlaying) AudioPlaybackManager.togglePlayPause()
                                val list = NaturalEpisodeSorter.sameDirectoryVideos(recentFiles + indexedMedia, rec, fileItem)
                                navViewModel.openVideo(targetSrv, fileItem, emptyList(), list)
                            }
                            FileCategory.AUDIO -> {
                                val all = recentFiles + indexedMedia
                                val list = NaturalEpisodeSorter.sameServerCategoryItems(all, rec, fileItem, FileCategory.AUDIO)
                                navViewModel.openAudio(targetSrv, fileItem, list, emptyList())
                            }
                            FileCategory.ARCHIVE -> {
                                if (fileItem.isZip) {
                                    navViewModel.openZip(targetSrv, fileItem)
                                } else if (fileItem.isExtraArchive) {
                                    openViaPlugin(QingzhouPluginIds.ARCHIVE, targetSrv, fileItem)
                                } else {
                                    openItemExternally(targetSrv, fileItem)
                                }
                            }
                            FileCategory.DOCUMENT, FileCategory.CODE -> {
                                if (fileItem.isPdf) {
                                    navViewModel.openPdf(targetSrv, fileItem)
                                } else if (fileItem.isOffice) {
                                    openViaPlugin(QingzhouPluginIds.OFFICE, targetSrv, fileItem)
                                } else if (fileItem.isTextPreviewable) {
                                    navViewModel.openText(targetSrv, fileItem)
                                } else {
                                    openItemExternally(targetSrv, fileItem)
                                }
                            }
                            else -> {
                                openItemExternally(targetSrv, fileItem)
                            }
                        }
                    } else {
                        recentFilesRepository.removeByServer(rec.serverId)
                    }
                }
            }

            if (currentRoute != AppRoute.ONBOARDING) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clipToBounds()
                        .graphicsLayer {
                            alpha = rootHostAlpha
                            scaleX = rootHostScale
                            scaleY = rootHostScale
                            translationX = rootHostShiftFrac * size.width
                        },
                ) {
                    HomeTab.entries.forEach { tab ->
                        val page = tab.ordinal
                        val isTabActive = navOverlayRoute == null && viewerRoute == null && nav.activeTab == tab
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .zIndex(if (nav.activeTab == tab) 1f else 0f)
                                .focusProperties { canFocus = isTabActive }
                                .graphicsLayer {
                                    translationX = (page - animatedTabPos) * size.width
                                },
                        ) {
                    when (tab) {
                        HomeTab.HOME -> {
                            HomeScreen(
                                servers = servers,
                                favorites = favorites,
                                recentFiles = recentFiles,
                                indexedMedia = indexedMedia,
                                thumbnailLoader = thumbnailLoader,
                                enableThumbnails = appSettings.enableThumbnails,
                                searchExpandedByDefault = appSettings.homeSearchExpandedByDefault,
                                activeTransferCount = activeTransferCount,
                                prewarmStatus = prewarmStatus,
                                serverProtocols = serverProtocols,
                                activeCategorySheet = if (currentRoute == AppRoute.HOME) nav.activeHomeCategory else null,
                                onActiveCategorySheetChange = { navViewModel.setHomeCategory(it) },
                                categoryScrollPositions = nav.homeCategoryScrollPositions,
                                onCategoryScrollChange = { type, idx, off -> navViewModel.updateHomeCategoryScroll(type, idx, off) },
                                onSearchIndexed = { q -> recentFilesRepository.searchIndexed(q) },
                                onOpenServer = { srv -> navViewModel.openServer(srv) },
                                onOpenFavorite = { fav ->
                                    val targetServer = servers.firstOrNull { it.id == fav.serverId }
                                    if (targetServer != null) {
                                        navViewModel.openFavorite(targetServer, fav)
                                    } else {
                                        favoritesRepository.remove(fav.id)
                                    }
                                },
                                onRemoveFavorite = { fav -> favoritesRepository.remove(fav.id) },
                                onOpenRecentRecord = openHomeRecord,
                                onCaptureLaunchRect = { l, t, r, b -> navViewModel.setLaunchRect(l, t, r, b) },
                                onLocateRecord = { rec ->
                                    val targetServer = servers.firstOrNull { it.id == rec.serverId }
                                    if (targetServer != null) {
                                        val parentDir = SmbPathUtils.parentOf(rec.path)
                                        navViewModel.openFolderLocation(targetServer, rec.shareName, parentDir)
                                    }
                                },
                                onClearRecentFiles = { recentFilesRepository.clearRecentFiles() },
                                onOpenTransfers = { navViewModel.setTransfersVisible(true) },
                                onGoToDevicesTab = { navViewModel.selectTab(HomeTab.DEVICES) },
                                useExternalTopActionPill = true,
                                externalSearchActive = homeInlineSearchActive,
                                onInlineSearchActiveChange = { homeInlineSearchActive = it },
                                entranceStarted = chromeEntranceStarted,
                                isTabActive = isTabActive,
                            )
                        }
                        HomeTab.DEVICES -> {
                            ServersScreen(
                                servers = servers,
                                activeTransferCount = activeTransferCount,
                                showFabGuide = !appSettings.hasSeenHomeFabHint && !showOnboardingDialog && servers.isNotEmpty(),
                                onDismissFabGuide = { settingsRepository.setHomeFabHintSeen(true) },
                                onOpenServer = { srv -> navViewModel.openServer(srv) },
                                onAddServer = { navViewModel.openEditor(null) },
                                onScanLan = { navViewModel.setLanDiscoveryVisible(true) },
                                onSaveServer = { saved -> serverRepository.upsert(saved) },
                                onTestConnection = { candidate -> smbClient.testConnection(candidate) },
                                onDeleteServer = {
                                    mediaPrewarmIndexer.cancelServer(it.id); serverRepository.delete(it.id)
                                    favoritesRepository.removeByServer(it.id)
                                    recentFilesRepository.removeByServer(it.id)
                                },
                                onOpenTransfers = { navViewModel.setTransfersVisible(true) },
                                onReorderServers = { ids -> serverRepository.reorder(ids) },
                                useExternalTopActionPill = true,
                                externalSearchActive = devicesSearchActive,
                                onSearchActiveChange = { devicesSearchActive = it },
                                externalProtocolMap = serverProtocols,
                                isTabActive = isTabActive,
                            )
                        }
                        HomeTab.SETTINGS -> {
                            SettingsScreen(
                                settings = appSettings,
                                onThemeModeChange = { settingsRepository.setThemeMode(it) },
                                onDynamicColorChange = { settingsRepository.setDynamicColor(it) },
                                onReduceMotionChange = { settingsRepository.setReduceMotion(it) },
                                onPlumSnowBackdropChange = { settingsRepository.setPlumSnowBackdrop(it) },
                                onShowHiddenFilesChange = { settingsRepository.setShowHiddenFiles(it) },
                                onDefaultViewModeChange = { settingsRepository.setDefaultViewMode(it) },
                                onEnableThumbnailsChange = { settingsRepository.setEnableThumbnails(it) },
                                onHomeSearchExpandedChange = { settingsRepository.setHomeSearchExpandedByDefault(it) },
                                onMiniPlayerDefaultSideChange = { settingsRepository.setMiniPlayerDefaultSide(it) },
                                onFavoriteBackToHomeChange = { settingsRepository.setFavoriteBackToHome(it) },
                                onBackgroundKeepAliveChange = { settingsRepository.setBackgroundKeepAlive(it) },
                                indexedMediaCount = totalIndexedCount,
                                prewarmStatus = prewarmStatus,
                                onTriggerPrewarm = {
                                    mediaPrewarmIndexer.triggerPrewarm(
                                        servers = servers,
                                        enableThumbnails = appSettings.enableThumbnails,
                                        force = true,
                                    )
                                },
                                onPickDownloadDir = { downloadDirPicker.launch(null) },
                                onResetDownloadDir = { settingsRepository.resetDownloadDir() },
                                onCacheCleared = { thumbnailLoader.clearMemory() },
                                onAutoCheckUpdateChange = { settingsRepository.setAutoCheckUpdate(it) },
                                onCheckUpdate = { appUpdateManager.openDialog() },
                                availableUpdateVersion = updateState.release?.versionName?.takeIf { updateState.hasAvailableBadge },
                                plugins = pluginItems,
                                pluginManager = pluginManager,
                                openPluginCenterTick = nav.openPluginCenterTick,
                                onSubPageChanged = {
                                    isSettingsSubPage = it
                                    if (it) settingsSearchActive = false
                                },
                                externalSearchActive = settingsSearchActive,
                                onSearchActiveChange = { settingsSearchActive = it },
                                onReplayOnboarding = { navViewModel.replayOnboarding() },
                                showRootBackButton = false,
                                isTabActive = isTabActive,
                                onBack = { navViewModel.selectTab(HomeTab.HOME) },
                            )
                        }
                    }
                        }
                    }
                }
            }

            // Layer 2: Navigation overlay (SHARES / BROWSER) — stays mounted & rock-solid while viewers open/close above it
            AnimatedContent(
                targetState = navOverlayRoute,
                transitionSpec = {
                    if (reduceMotion) {
                        return@AnimatedContent ContentTransform(
                            targetContentEnter = fadeIn(tween(110)),
                            initialContentExit = fadeOut(tween(110)),
                            targetContentZIndex = if (targetState != null) 1f else 0f,
                        )
                    }
                    val depth = mapOf(
                        null to 0,
                        AppRoute.SHARES to 1,
                        AppRoute.BROWSER to 2,
                    )
                    val fromD = depth[initialState] ?: 0
                    val toD = depth[targetState] ?: 0
                    when {
                        toD > fromD -> {
                            // Forward push (Root -> Shares -> Browser): sculpted glide + subtle depth parallax
                            ContentTransform(
                                targetContentEnter = slideInHorizontally(
                                    animationSpec = spring(dampingRatio = 0.88f, stiffness = 380f),
                                ) { (it * 0.20f).toInt() } + scaleIn(
                                    initialScale = 0.965f,
                                    transformOrigin = TransformOrigin(0.55f, 0.5f),
                                    animationSpec = spring(dampingRatio = 0.90f, stiffness = 400f),
                                ) + fadeIn(
                                    tween(175, easing = EmphasizedDecelerateEasing),
                                ),
                                initialContentExit = if (initialState == null) {
                                    fadeOut(tween(155))
                                } else {
                                    slideOutHorizontally(
                                        animationSpec = tween(165, easing = EmphasizedAccelerateEasing),
                                    ) { -(it * 0.07f).toInt() } + scaleOut(
                                        targetScale = 0.975f,
                                        animationSpec = tween(165, easing = EmphasizedAccelerateEasing),
                                    ) + fadeOut(
                                        animationSpec = tween(155, easing = EmphasizedAccelerateEasing),
                                    )
                                },
                                targetContentZIndex = 1f,
                            )
                        }
                        toD < fromD -> {
                            // Back pop (Browser -> Shares -> Root): crisp synchronized exit (zero ghost touch tail)
                            ContentTransform(
                                targetContentEnter = if (targetState == null) {
                                    fadeIn(tween(1))
                                } else {
                                    slideInHorizontally(
                                        animationSpec = spring(dampingRatio = 0.90f, stiffness = 420f),
                                    ) { -(it * 0.07f).toInt() } + scaleIn(
                                        initialScale = 0.975f,
                                        animationSpec = spring(dampingRatio = 0.90f, stiffness = 420f),
                                    ) + fadeIn(
                                        animationSpec = tween(175, easing = EmphasizedDecelerateEasing),
                                    )
                                },
                                initialContentExit = slideOutHorizontally(
                                    animationSpec = tween(170, easing = EmphasizedAccelerateEasing),
                                ) { (it * 0.20f).toInt() } + scaleOut(
                                    targetScale = 0.965f,
                                    transformOrigin = TransformOrigin(0.45f, 0.5f),
                                    animationSpec = tween(170, easing = EmphasizedAccelerateEasing),
                                ) + fadeOut(
                                    tween(165, easing = EmphasizedAccelerateEasing),
                                ),
                                targetContentZIndex = 0f,
                            )
                        }
                        else -> {
                            ContentTransform(
                                targetContentEnter = fadeIn(tween(150)),
                                initialContentExit = fadeOut(tween(150)),
                                targetContentZIndex = 1f,
                            )
                        }
                    }
                },
                label = "app_nav_overlay_transition",
                modifier = Modifier.fillMaxSize(),
            ) { route ->
                if (route == null) return@AnimatedContent
                val navCornerRadiusState = transition.animateDp(
                    transitionSpec = {
                        if (reduceMotion) snap() else spring(dampingRatio = 0.88f, stiffness = 400f)
                    },
                    label = "nav_overlay_corner_radius",
                ) { state ->
                    if (state == EnterExitState.Visible) 0.dp else 24.dp
                }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            val r = navCornerRadiusState.value
                            if (r > 0.dp) {
                                shape = RoundedCornerShape(r)
                                clip = true
                            }
                        },
                ) {
                    when (route) {
                        AppRoute.BROWSER -> {
                            val ctrl = activeController ?: cachedBrowserController
                            val srv = browsingServer ?: cachedBrowsingServer
                            if (ctrl != null && srv != null) {
                                BrowserScreen(
                                    controller = ctrl,
                                    thumbnailLoader = thumbnailLoader,
                                    activeTransferCount = activeTransferCount,
                                    enableThumbnails = appSettings.enableThumbnails,
                                    isCurrentFolderFavorite = { path ->
                                        favorites.any {
                                            it.serverId == srv.id &&
                                                it.shareName.equals(srv.shareName, ignoreCase = true) &&
                                                it.path.equals(path, ignoreCase = true)
                                        }
                                    },
                                    onToggleFavoriteFolder = { path ->
                                        val added = favoritesRepository.toggle(
                                            serverId = srv.id,
                                            serverName = srv.name,
                                            shareName = srv.shareName,
                                            path = path,
                                        )
                                        snackbarHostState.currentSnackbarData?.dismiss()
                                        scope.launch {
                                            snackbarHostState.showSnackbar(
                                                message = if (added) "已收藏到首页常用目录" else "已取消目录收藏",
                                                duration = SnackbarDuration.Short,
                                            )
                                        }
                                    },
                                    onExitServer = {
                                        snackbarHostState.currentSnackbarData?.dismiss()
                                        navViewModel.exitToDeviceShares()
                                    },
                                    onGoHome = {
                                        snackbarHostState.currentSnackbarData?.dismiss()
                                        navViewModel.goHome()
                                    },
                                    favoriteDirectReturnHome = nav.openedFromFavorite && appSettings.favoriteBackToHome,
                                    favoriteEntryPath = nav.activeInitialPath,
                                    clipboard = nav.clipboard,
                                    onSetClipboard = { mode, items ->
                                        navViewModel.setClipboard(mode, srv, items)
                                        val verb = if (mode == ClipboardMode.MOVE) "剪切" else "复制"
                                        scope.launch {
                                            snackbarHostState.currentSnackbarData?.dismiss()
                                            snackbarHostState.showSnackbar(
                                                message = "已${verb} ${items.size} 项，前往目标目录即可粘贴",
                                                duration = SnackbarDuration.Short,
                                            )
                                        }
                                    },
                                    onClearClipboard = { navViewModel.clearClipboard() },
                                    onPickUploadFiles = { uploadPicker.launch(arrayOf("*/*")) },
                                    onOpenTransfers = { navViewModel.setTransfersVisible(true) },
                                    useExternalTopActionPill = true,
                                    onOpenImageGallery = { imgs, idx ->
                                        imgs.getOrNull(idx)?.let { recentFilesRepository.recordVisit(srv, it) }
                                        navViewModel.openGallery(srv, imgs, idx)
                                    },
                                    onOpenVideoPlayer = { item, videos, subs ->
                                        recentFilesRepository.recordVisit(srv, item)
                                        if (AudioPlaybackManager.state.value.isPlaying) AudioPlaybackManager.togglePlayPause()
                                        navViewModel.openVideo(srv, item, subs, videos)
                                    },
                                    onOpenAudioPlayer = { item, playlist, lyrics ->
                                        recentFilesRepository.recordVisit(srv, item)
                                        navViewModel.openAudio(srv, item, playlist, lyrics)
                                    },
                                    onOpenTextViewer = { item ->
                                        recentFilesRepository.recordVisit(srv, item)
                                        navViewModel.openText(srv, item)
                                    },
                                    onOpenPdfViewer = { item ->
                                        recentFilesRepository.recordVisit(srv, item)
                                        navViewModel.openPdf(srv, item)
                                    },
                                    onOpenOfficeViewer = { item ->
                                        recentFilesRepository.recordVisit(srv, item)
                                        openViaPlugin(QingzhouPluginIds.OFFICE, srv, item)
                                    },
                                    onOpenExtraArchive = { item ->
                                        recentFilesRepository.recordVisit(srv, item)
                                        openViaPlugin(QingzhouPluginIds.ARCHIVE, srv, item)
                                    },
                                    onOpenZipViewer = { item ->
                                        recentFilesRepository.recordVisit(srv, item)
                                        navViewModel.openZip(srv, item)
                                    },
                                    onCaptureLaunchRect = { l, t, r, b -> navViewModel.setLaunchRect(l, t, r, b) },
                                )
                            }
                        }
                        AppRoute.SHARES -> {
                            (nav.selectedServer ?: cachedSelectedServer)?.let { srv ->
                                SharesScreen(
                                    server = srv,
                                    smbClient = smbClient,
                                    activeTransferCount = activeTransferCount,
                                    onSelectShare = { shareName -> navViewModel.selectShare(shareName) },
                                    onBack = { navViewModel.goHome() },
                                    onOpenTransfers = { navViewModel.setTransfersVisible(true) },
                                    useExternalTopActionPill = true,
                                )
                            }
                        }
                        else -> Unit
                    }
                }
            }

            // Layer 2.5 (zIndex 10f): In-window Category Aggregation Sheet (ABOVE Dock & Dynamic Island,
            // BELOW zIndex 20f Viewer Layer) — stays mounted while viewing files so it NEVER dismisses & re-pops!
            val showCategoryOverlay = nav.activeHomeCategory != null &&
                navOverlayRoute == null &&
                nav.activeTab == HomeTab.HOME &&
                currentRoute != AppRoute.ONBOARDING
            var cachedCategoryType by remember { mutableStateOf(nav.activeHomeCategory) }
            nav.activeHomeCategory?.let { cachedCategoryType = it }
            AnimatedVisibility(
                visible = showCategoryOverlay,
                enter = fadeIn(tween(200)),
                exit = fadeOut(tween(190)),
                modifier = Modifier
                    .fillMaxSize()
                    .zIndex(10f),
            ) {
                cachedCategoryType?.let { type ->
                    val serverMap = remember(servers) { servers.associateBy { it.id } }
                    val filtered = remember(type, recentFiles, indexedMedia, serverMap) {
                        val merged = LinkedHashMap<String, RecentFileRecord>()
                        (indexedMedia + recentFiles).forEach { rec ->
                            if (rec.serverId in serverMap) {
                                val cat = rec.toSmbFileItem().category
                                val matches = when (type) {
                                    com.smbbrowser.app.ui.home.QuickMediaType.PHOTOS -> cat == FileCategory.IMAGE
                                    com.smbbrowser.app.ui.home.QuickMediaType.VIDEOS -> cat == FileCategory.VIDEO
                                    com.smbbrowser.app.ui.home.QuickMediaType.DOCUMENTS -> cat == FileCategory.DOCUMENT || cat == FileCategory.CODE
                                    com.smbbrowser.app.ui.home.QuickMediaType.AUDIO -> cat == FileCategory.AUDIO
                                }
                                if (matches) merged.putIfAbsent(rec.id, rec)
                            }
                        }
                        merged.values.sortedWith(
                            compareByDescending<RecentFileRecord> { it.lastModifiedMillis }
                                .thenBy { it.name.lowercase() }
                                .thenBy { it.id },
                        )
                    }
                    CategoryMediaSheet(
                        type = type,
                        records = filtered,
                        serverMap = serverMap,
                        thumbnailLoader = thumbnailLoader,
                        enableThumbnails = appSettings.enableThumbnails,
                        initialScroll = nav.homeCategoryScrollPositions[type] ?: (0 to 0),
                        onScrollChange = { index, offset -> navViewModel.updateHomeCategoryScroll(type, index, offset) },
                        onOpenRecord = openHomeRecord,
                        onCaptureLaunchRect = { l, t, r, b -> navViewModel.setLaunchRect(l, t, r, b) },
                        onLocateRecord = { rec ->
                            val targetServer = servers.firstOrNull { it.id == rec.serverId }
                            if (targetServer != null) {
                                val parentDir = SmbPathUtils.parentOf(rec.path)
                                navViewModel.openFolderLocation(targetServer, rec.shareName, parentDir)
                            }
                        },
                        onGoToDevices = {
                            navViewModel.setHomeCategory(null)
                            navViewModel.selectTab(HomeTab.DEVICES)
                        },
                        onDismiss = { navViewModel.setHomeCategory(null) },
                        isTopMost = viewerRoute == null,
                        sheetModifier = Modifier.animateEnterExit(
                            enter = slideInVertically(
                                animationSpec = if (reduceMotion) snap() else spring(
                                    dampingRatio = 0.88f,
                                    stiffness = 360f,
                                ),
                            ) { it },
                            exit = slideOutVertically(
                                animationSpec = tween(210, easing = EmphasizedAccelerateEasing),
                            ) { it },
                        ),
                    )
                }
            }

            // Layer 3 (zIndex 20f): Independent Viewer Layer — crisp, rock-solid scale+fade over the
            // kept-alive page/CategorySheet below (zero Home flash, zero clipPath jitter).
            AnimatedContent(
                targetState = viewerRoute,
                transitionSpec = {
                    if (reduceMotion) {
                        return@AnimatedContent ContentTransform(
                            targetContentEnter = fadeIn(tween(110)),
                            initialContentExit = fadeOut(tween(110)),
                            targetContentZIndex = if (targetState != null) 2f else 0f,
                        )
                    }
                    when {
                        targetState != null && initialState == null -> {
                            ContentTransform(
                                targetContentEnter = scaleIn(
                                    initialScale = 0.92f,
                                    animationSpec = spring(dampingRatio = 0.88f, stiffness = 420f),
                                ) + fadeIn(tween(160, easing = EmphasizedDecelerateEasing)),
                                initialContentExit = fadeOut(tween(1)),
                                targetContentZIndex = 2f,
                            )
                        }
                        targetState == null && initialState != null -> {
                            ContentTransform(
                                targetContentEnter = fadeIn(tween(1)),
                                initialContentExit = scaleOut(
                                    targetScale = 0.92f,
                                    animationSpec = tween(150, easing = EmphasizedAccelerateEasing),
                                ) + fadeOut(tween(150, easing = EmphasizedAccelerateEasing)),
                                targetContentZIndex = 0f,
                            )
                        }
                        else -> {
                            ContentTransform(
                                targetContentEnter = fadeIn(tween(150)),
                                initialContentExit = fadeOut(tween(140)),
                                targetContentZIndex = 2f,
                            )
                        }
                    }
                },
                label = "app_viewer_overlay_transition",
                modifier = Modifier
                    .fillMaxSize()
                    .zIndex(20f),
            ) { route ->
                if (route == null) return@AnimatedContent
                Box(modifier = Modifier.fillMaxSize()) {
                    when (route) {
                        AppRoute.VIDEO -> {
                            (nav.videoState ?: cachedVideoState)?.let { vs ->
                                VideoPlayerScreen(
                                    server = vs.server, item = vs.item, playlist = vs.playlist,
                                    subtitleCandidates = vs.subtitles, smbClient = smbClient,
                                    onSelectEpisode = {
                                        recentFilesRepository.recordVisit(vs.server, it)
                                        navViewModel.selectVideoEpisode(it)
                                    },
                                    onDownload = {
                                        transferManager.enqueueDownload(vs.server, vs.item)
                                        showDownloadQueuedNotice(vs.item.name)
                                    },
                                    onOpenExternal = { openItemExternally(vs.server, vs.item) },
                                    onClose = { navViewModel.closeVideo() },
                                )
                            }
                        }
                        AppRoute.AUDIO -> {
                            (nav.audioState ?: cachedAudioState)?.let { audio ->
                                AudioPlayerScreen(
                                    server = audio.server, item = audio.item,
                                    playlist = audio.playlist, lyricsCandidates = audio.lyrics,
                                    smbClient = smbClient, thumbnailLoader = thumbnailLoader,
                                    onDownload = {
                                        transferManager.enqueueDownload(audio.server, it)
                                        showDownloadQueuedNotice(it.name)
                                    },
                                    onOpenExternal = { openItemExternally(audio.server, it) },
                                    onClose = { navViewModel.closeAudio() },
                                )
                            }
                        }
                        AppRoute.GALLERY -> {
                            (nav.galleryState ?: cachedGalleryState)?.let { gs ->
                                ImageGalleryScreen(
                                    server = gs.server,
                                    images = gs.images,
                                    initialIndex = gs.initialIndex,
                                    smbClient = smbClient,
                                    onDownload = { img ->
                                        transferManager.enqueueDownload(gs.server, img)
                                        showDownloadQueuedNotice(img.name)
                                    },
                                    onOpenExternal = { img -> openItemExternally(gs.server, img) },
                                    onClose = { navViewModel.closeGallery() },
                                )
                            }
                        }
                        AppRoute.TEXT -> {
                            (nav.textViewerState ?: cachedTextState)?.let { ts ->
                                TextViewerScreen(
                                    server = ts.server,
                                    item = ts.item,
                                    smbClient = smbClient,
                                    onDownload = {
                                        transferManager.enqueueDownload(ts.server, ts.item)
                                        showDownloadQueuedNotice(ts.item.name)
                                    },
                                    onOpenExternal = { openItemExternally(ts.server, ts.item) },
                                    onClose = { navViewModel.closeText() },
                                )
                            }
                        }
                        AppRoute.PDF -> {
                            (nav.pdfViewerState ?: cachedPdfState)?.let { ps ->
                                PdfViewerScreen(
                                    server = ps.server,
                                    item = ps.item,
                                    transferManager = transferManager,
                                    onDownload = {
                                        transferManager.enqueueDownload(ps.server, ps.item)
                                        showDownloadQueuedNotice(ps.item.name)
                                    },
                                    onOpenExternal = { openItemExternally(ps.server, ps.item) },
                                    onClose = { navViewModel.closePdf() },
                                )
                            }
                        }
                        AppRoute.OFFICE -> {
                            (nav.officeViewerState ?: cachedOfficeState)?.let { os ->
                                val officeSvc = remember(pluginItems) { pluginManager.loadOfficeService() }
                                if (officeSvc != null) {
                                    OfficeViewerScreen(
                                        server = os.server,
                                        item = os.item,
                                        officePlugin = officeSvc,
                                        transferManager = transferManager,
                                        onDownload = {
                                            transferManager.enqueueDownload(os.server, os.item)
                                            showDownloadQueuedNotice(os.item.name)
                                        },
                                        onEditAsText = if (os.item.extension == "csv" || os.item.extension == "tsv") {
                                            {
                                                navViewModel.closeOffice()
                                                navViewModel.openText(os.server, os.item)
                                            }
                                        } else null,
                                        onClose = { navViewModel.closeOffice() },
                                    )
                                } else {
                                    LaunchedEffect(Unit) { navViewModel.closeOffice() }
                                }
                            }
                        }
                        AppRoute.ZIP -> {
                            (nav.zipViewerState ?: cachedZipState)?.let { zs ->
                                ZipViewerScreen(
                                    server = zs.server,
                                    item = zs.item,
                                    zipReader = zipArchiveReader,
                                    activeTransferCount = activeTransferCount,
                                    onOpenTransfers = { navViewModel.setTransfersVisible(true) },
                                    onDownloadArchive = {
                                        transferManager.enqueueDownload(zs.server, zs.item)
                                        showDownloadQueuedNotice(zs.item.name)
                                    },
                                    onOpenExternal = { openItemExternally(zs.server, zs.item) },
                                    onClose = { navViewModel.closeZip() },
                                )
                            }
                        }
                        else -> Unit
                    }
                }
            }

            val persistentBrowserCtrl = activeController ?: cachedBrowserController
            val persistentBrowserSrv = browsingServer ?: cachedBrowsingServer
            val persistentBrowserState = persistentBrowserCtrl?.uiState?.collectAsState()?.value

            val showTopActionPill = chromeEntranceStarted && when (currentRoute) {
                AppRoute.HOME -> !homeInlineSearchActive
                AppRoute.DEVICES -> !devicesSearchActive
                AppRoute.SETTINGS -> !isSettingsSubPage && !settingsSearchActive
                AppRoute.SHARES -> true
                AppRoute.BROWSER -> persistentBrowserState != null &&
                    !persistentBrowserState.isSelectionMode &&
                    !persistentBrowserState.isSearchActive
                else -> false
            }
            LaunchedEffect(currentRoute) {
                if (currentRoute != AppRoute.DEVICES) devicesSearchActive = false
                if (currentRoute != AppRoute.HOME) homeInlineSearchActive = false
                if (currentRoute != AppRoute.SETTINGS) settingsSearchActive = false
            }
            val isCurrentBrowserFolderFav = persistentBrowserSrv != null && persistentBrowserState != null &&
                favorites.any {
                    it.serverId == persistentBrowserSrv.id &&
                        it.shareName.equals(persistentBrowserSrv.shareName, ignoreCase = true) &&
                        it.path.equals(persistentBrowserState.currentPath, ignoreCase = true)
                }
            QingzhouTopActionOverlay(
                currentRoute = currentRoute,
                chromeEntranceStarted = chromeEntranceStarted,
                showTopActionPill = showTopActionPill,
                isSettingsSubPage = isSettingsSubPage,
                activeTransferCount = activeTransferCount,
                browserState = persistentBrowserState,
                isCurrentFolderFavorite = isCurrentBrowserFolderFav,
                hasSeenHomeFabHint = appSettings.hasSeenHomeFabHint,
                onMarkHomeFabHintSeen = { settingsRepository.setHomeFabHintSeen(true) },
                onScanLan = { navViewModel.setLanDiscoveryVisible(true) },
                onAddServer = { navViewModel.openEditor(null) },
                onToggleBrowserFavorite = {
                    val bSrv = persistentBrowserSrv
                    val bState = persistentBrowserState
                    if (bSrv != null && bState != null) {
                        val added = favoritesRepository.toggle(
                            serverId = bSrv.id,
                            serverName = bSrv.name,
                            shareName = bSrv.shareName,
                            path = bState.currentPath,
                        )
                        snackbarHostState.currentSnackbarData?.dismiss()
                        scope.launch {
                            snackbarHostState.showSnackbar(
                                message = if (added) "已收藏到首页常用目录" else "已取消目录收藏",
                                duration = SnackbarDuration.Short,
                            )
                        }
                    }
                },
                onSelectSortField = { field -> persistentBrowserCtrl?.updateSortField(field) },
                onToggleFoldersFirst = { persistentBrowserCtrl?.toggleFoldersFirst() },
                onToggleViewMode = { persistentBrowserCtrl?.toggleViewMode() },
                onTriggerSearch = {
                    when (currentRoute) {
                        AppRoute.HOME -> homeInlineSearchActive = true
                        AppRoute.DEVICES -> devicesSearchActive = true
                        AppRoute.SETTINGS -> settingsSearchActive = true
                        AppRoute.BROWSER -> persistentBrowserCtrl?.setSearchActive(true)
                        else -> Unit
                    }
                },
                onOpenTransfers = { navViewModel.setTransfersVisible(true) },
                modifier = Modifier.align(Alignment.TopEnd),
            )

            val showBottomDock = dockEntranceStarted && when (currentRoute) {
                AppRoute.HOME, AppRoute.DEVICES -> true
                AppRoute.SETTINGS -> !isSettingsSubPage
                else -> false
            }
            val hasRightFab = currentRoute == AppRoute.BROWSER
            val miniBarBottomPadding = if (showBottomDock) 94.dp else 16.dp
            val allowMiniBarOnRoute = currentRoute in setOf(
                AppRoute.HOME,
                AppRoute.DEVICES,
                AppRoute.SHARES,
                AppRoute.BROWSER,
                AppRoute.SETTINGS,
            )
            MiniAudioPlayerOverlay(
                allowOnRoute = allowMiniBarOnRoute,
                defaultSide = appSettings.miniPlayerDefaultSide,
                hasRightFab = hasRightFab,
                bottomPadding = miniBarBottomPadding,
                thumbnailLoader = thumbnailLoader,
                navViewModel = navViewModel,
                modifier = Modifier
                    .fillMaxSize()
                    .navigationBarsPadding(),
            )

            AnimatedVisibility(
                visible = showBottomDock,
                enter = fadeIn(tween(220)),
                exit = fadeOut(tween(160)),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth(),
            ) {
                val dockScrimBg = MaterialTheme.colorScheme.background
                val hasBackdrop = appSettings.plumSnowBackdrop
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(120.dp)
                        .background(
                            Brush.verticalGradient(
                                colorStops = arrayOf(
                                    0.0f to Color.Transparent,
                                    0.38f to dockScrimBg.copy(alpha = if (hasBackdrop) 0.42f else 0.84f),
                                    0.72f to dockScrimBg.copy(alpha = if (hasBackdrop) 0.68f else 0.98f),
                                    1.0f to dockScrimBg.copy(alpha = if (hasBackdrop) 0.84f else 1.0f),
                                ),
                            ),
                        ),
                )
            }

            AnimatedVisibility(
                visible = showBottomDock,
                enter = fadeIn(tween(190, easing = EmphasizedDecelerateEasing)) +
                    scaleIn(
                        initialScale = 0.92f,
                        animationSpec = if (reduceMotion) snap() else spring(dampingRatio = 0.84f, stiffness = 420f),
                    ) +
                    slideInVertically(
                        animationSpec = if (reduceMotion) snap() else spring(dampingRatio = 0.86f, stiffness = 400f),
                    ) { (it * 0.52f).toInt() },
                exit = fadeOut(tween(130)) +
                    scaleOut(targetScale = 0.92f, animationSpec = tween(140)) +
                    slideOutVertically(tween(150)) { (it * 0.5f).toInt() },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(bottom = 6.dp),
            ) {
                QingzhouFloatingDock(
                    activeTab = nav.activeTab,
                    onSelectTab = { navViewModel.selectTab(it) },
                    showSettingsBadge = updateState.hasAvailableBadge,
                )
            }

            QingzhouSnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(start = 12.dp, end = 12.dp, bottom = if (showBottomDock) 94.dp else 84.dp),
            )

            QingzhouLaunchSplash(
                visible = launchSplashVisible,
                modifier = Modifier
                    .fillMaxSize()
                    .zIndex(100f),
            )
        }
        }

        pendingPluginPrompt?.let { (pluginId, targetSrv, targetItem) ->
            val spec = pluginManager.specFor(pluginId)
            if (spec != null) {
                PluginInstallPromptDialog(
                    spec = spec,
                    fileName = targetItem.name,
                    canEditAsText = targetItem.extension == "csv" || targetItem.extension == "tsv",
                    onOpenPluginCenter = {
                        pendingPluginPrompt = null
                        navViewModel.openPluginCenter()
                    },
                    onOpenExternal = {
                        pendingPluginPrompt = null
                        openItemExternally(targetSrv, targetItem)
                    },
                    onEditAsText = {
                        pendingPluginPrompt = null
                        navViewModel.openText(targetSrv, targetItem)
                    },
                    onDismiss = { pendingPluginPrompt = null },
                )
            }
        }

        if (showOnboardingDialog) {
            val promptDeviceSetup = servers.isEmpty() && !nav.showOnboardingReplay
            OnboardingDialog(
                promptDeviceSetup = promptDeviceSetup,
                onFinish = {
                    settingsRepository.setOnboardingCompleted(true)
                    navViewModel.completeOnboarding(goToDevices = promptDeviceSetup, launchLanScan = false)
                },
                onStartLanScan = {
                    settingsRepository.setOnboardingCompleted(true)
                    navViewModel.completeOnboarding(goToDevices = true, launchLanScan = true)
                },
            )
        } else if (updateState.showDialog) {
            UpdateDialog(state = updateState, updateManager = appUpdateManager)
        }

        if (nav.showLanDiscoverySheet) {
            LanDiscoverySheet(
                scanner = lanScanner,
                existingServers = servers,
                onTestConnection = { candidate -> smbClient.testConnection(candidate) },
                onSaveAndConnect = { saved, openNow ->
                    serverRepository.upsert(saved)
                    navViewModel.finishLanQuickConnect(saved, openImmediately = openNow)
                },
                onDismiss = { navViewModel.setLanDiscoveryVisible(false) },
            )
        }

        if (nav.showEditorSheet) {
            ServerEditorSheet(
                initialServer = nav.editingServer,
                onDismiss = { navViewModel.closeEditor() },
                onTestConnection = { candidate -> smbClient.testConnection(candidate) },
                onSave = { saved ->
                    serverRepository.upsert(saved)
                    navViewModel.closeEditor()
                },
            )
        }

        if (nav.showTransfersSheet) {
            TransfersSheet(
                tasks = transferTasks,
                onCancelTask = { transferManager.cancel(it) },
                onClearFinished = { transferManager.clearFinished() },
                onDismiss = { navViewModel.setTransfersVisible(false) },
            )
        }
    }
}
