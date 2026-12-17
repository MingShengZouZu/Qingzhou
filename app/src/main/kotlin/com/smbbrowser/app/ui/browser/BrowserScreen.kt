package com.smbbrowser.app.ui.browser

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import com.smbbrowser.app.ui.common.QingzhouIconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.smbbrowser.app.ClipboardMode
import com.smbbrowser.app.FileClipboard
import com.smbbrowser.app.data.media.NaturalEpisodeSorter
import com.smbbrowser.app.data.media.ThumbnailLoader
import com.smbbrowser.app.data.smb.SmbPathUtils
import com.smbbrowser.app.data.model.BrowserViewMode
import com.smbbrowser.app.data.model.FileCategory
import com.smbbrowser.app.data.model.SmbFileItem
import com.smbbrowser.app.data.model.SortDirection
import com.smbbrowser.app.data.model.SortField
import com.smbbrowser.app.ui.common.AiryCircleBackButton
import com.smbbrowser.app.ui.common.AiryTopActionPill
import com.smbbrowser.app.ui.common.CollapsingLargeTitleHeader
import com.smbbrowser.app.ui.common.FrostedTopBarScaffold
import com.smbbrowser.app.ui.common.collapsingTopBarTitle
import com.smbbrowser.app.ui.common.largeTitleCollapseProgress
import androidx.compose.ui.platform.LocalDensity
import com.smbbrowser.app.ui.common.QingzhouDangerButton
import com.smbbrowser.app.ui.common.QingzhouDialog
import com.smbbrowser.app.ui.common.QingzhouDropdownDivider
import com.smbbrowser.app.ui.common.QingzhouDropdownItem
import com.smbbrowser.app.ui.common.QingzhouDropdownMenu
import com.smbbrowser.app.ui.common.QingzhouGhostButton
import com.smbbrowser.app.ui.common.QingzhouPrimaryButton
import com.smbbrowser.app.ui.common.QingzhouProgressBar
import com.smbbrowser.app.ui.common.QingzhouSearchField
import com.smbbrowser.app.ui.common.QingzhouMotion
import com.smbbrowser.app.ui.common.QingzhouSpeedDialFab
import com.smbbrowser.app.ui.common.ShimmerListSkeleton
import com.smbbrowser.app.ui.common.SpeedDialAction
import com.smbbrowser.app.ui.common.cascadeItem
import com.smbbrowser.app.ui.common.rememberCascadeProgress
import com.smbbrowser.app.ui.common.QingzhouIcons

@Suppress("CyclomaticComplexMethod")
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BrowserScreen(
    controller: BrowserController,
    thumbnailLoader: ThumbnailLoader,
    activeTransferCount: Int,
    enableThumbnails: Boolean = true,
    isCurrentFolderFavorite: (path: String) -> Boolean = { false },
    onToggleFavoriteFolder: (path: String) -> Unit = {},
    onExitServer: () -> Unit,
    onGoHome: () -> Unit = onExitServer,
    favoriteDirectReturnHome: Boolean = false,
    favoriteEntryPath: String = "",
    clipboard: FileClipboard? = null,
    onSetClipboard: (ClipboardMode, List<SmbFileItem>) -> Unit = { _, _ -> },
    onClearClipboard: () -> Unit = {},
    onPickUploadFiles: () -> Unit,
    onOpenTransfers: () -> Unit,
    onOpenImageGallery: (images: List<SmbFileItem>, initialIndex: Int) -> Unit,
    onOpenVideoPlayer: (item: SmbFileItem, playlist: List<SmbFileItem>, subtitles: List<SmbFileItem>) -> Unit,
    onOpenAudioPlayer: (item: SmbFileItem, playlist: List<SmbFileItem>, lyrics: List<SmbFileItem>) -> Unit = { _, _, _ -> },
    onOpenTextViewer: (item: SmbFileItem) -> Unit = {},
    onOpenPdfViewer: (item: SmbFileItem) -> Unit = {},
    onOpenOfficeViewer: (item: SmbFileItem) -> Unit = {},
    onOpenExtraArchive: (item: SmbFileItem) -> Unit = {},
    onOpenZipViewer: (item: SmbFileItem) -> Unit = {},
    onCaptureLaunchRect: (Float, Float, Float, Float) -> Unit = { _, _, _, _ -> },
    useExternalTopActionPill: Boolean = false,
) {
    val state by controller.uiState.collectAsState()

    var sortMenuExpanded by remember { mutableStateOf(false) }
    var fabExpanded by remember { mutableStateOf(false) }
    var actionTarget by remember { mutableStateOf<SmbFileItem?>(null) }
    var showCreateFolderDialog by remember { mutableStateOf(false) }
    var renameTarget by remember { mutableStateOf<SmbFileItem?>(null) }
    var deleteTargets by remember { mutableStateOf<List<SmbFileItem>>(emptyList()) }

    val normalizedFavoriteEntry = SmbPathUtils.normalize(favoriteEntryPath)
    val handleNavigateBack: () -> Unit = {
        val currentNormalized = SmbPathUtils.normalize(state.currentPath)
        if (favoriteDirectReturnHome && currentNormalized == normalizedFavoriteEntry) {
            onGoHome()
        } else if (!controller.navigateUp()) {
            if (favoriteDirectReturnHome) onGoHome() else onExitServer()
        }
    }

    BackHandler {
        when {
            fabExpanded -> fabExpanded = false
            state.isSelectionMode -> controller.clearSelection()
            state.isSearchActive -> controller.setSearchActive(false)
            else -> handleNavigateBack()
        }
    }

    val listState = rememberLazyListState()
    val gridState = rememberLazyGridState()
    val collapseRangePx = with(LocalDensity.current) { 54.dp.toPx() }
    val collapseProvider = remember(listState, gridState, state.viewMode, collapseRangePx) {
        {
            if (state.viewMode == BrowserViewMode.LIST) {
                listState.largeTitleCollapseProgress(collapseRangePx)
            } else {
                gridState.largeTitleCollapseProgress(collapseRangePx)
            }
        }
    }
    val currentFolderTitle = remember(state.currentPath, state.server.shareName, state.server.name) {
        val trimmed = state.currentPath.trim('/', '\\')
        when {
            trimmed.isNotEmpty() -> trimmed.substringAfterLast('/').substringAfterLast('\\')
            state.server.shareName.isNotBlank() -> state.server.shareName
            else -> state.server.name
        }
    }
    // Keep the large title anchored from Frame 0 across loading/empty/list/grid states
    // so navigating from Shares -> Browser never flashes the TopAppBar title and jumps down.
    val showLargeBrowserTitle = state.errorMessage == null
    val isScrolled by remember(state.viewMode) {
        derivedStateOf {
            if (state.viewMode == BrowserViewMode.LIST) {
                listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 8
            } else {
                gridState.firstVisibleItemIndex > 0 || gridState.firstVisibleItemScrollOffset > 8
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Transparent),
    ) {
    FrostedTopBarScaffold(
        isScrolled = isScrolled,
        topBarHeight = 64.dp,
        topBar = {
            Column(modifier = Modifier.fillMaxWidth()) {
            if (state.isSelectionMode) {
                TopAppBar(
                    navigationIcon = {
                        QingzhouIconButton(onClick = { controller.clearSelection() }) {
                            Icon(QingzhouIcons.Close, contentDescription = "取消选择")
                        }
                    },
                    title = { Text("已选 ${state.selectedPaths.size} 项") },
                    actions = {
                        QingzhouIconButton(onClick = { controller.selectAll() }) {
                            Icon(QingzhouIcons.SelectAll, contentDescription = "全选")
                        }
                        QingzhouIconButton(
                            onClick = {
                                val selected = state.visibleItems.filter { it.path in state.selectedPaths }
                                onSetClipboard(ClipboardMode.COPY, selected)
                                controller.clearSelection()
                            },
                        ) {
                            Icon(QingzhouIcons.Copy, contentDescription = "复制所选")
                        }
                        QingzhouIconButton(
                            onClick = {
                                val selected = state.visibleItems.filter { it.path in state.selectedPaths }
                                onSetClipboard(ClipboardMode.MOVE, selected)
                                controller.clearSelection()
                            },
                        ) {
                            Icon(QingzhouIcons.Move, contentDescription = "移动所选")
                        }
                        QingzhouIconButton(
                            onClick = {
                                val selected = state.visibleItems.filter { it.path in state.selectedPaths }
                                controller.downloadItems(selected)
                            },
                        ) {
                            Icon(QingzhouIcons.Download, contentDescription = "下载所选")
                        }
                        QingzhouIconButton(
                            onClick = {
                                deleteTargets = state.visibleItems.filter { it.path in state.selectedPaths }
                            },
                        ) {
                            Icon(
                                QingzhouIcons.Delete,
                                contentDescription = "删除所选",
                                tint = MaterialTheme.colorScheme.error,
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                    ),
                )
            } else if (state.isSearchActive) {
                TopAppBar(
                    navigationIcon = {
                        AiryCircleBackButton(onClick = { controller.setSearchActive(false) })
                    },
                    title = {
                        QingzhouSearchField(
                            value = state.searchQuery,
                            onValueChange = { controller.updateSearchQuery(it) },
                            placeholder = "搜索当前目录…",
                            modifier = Modifier.padding(end = 10.dp),
                        )
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = Color.Transparent,
                        scrolledContainerColor = Color.Transparent,
                    ),
                )
            } else {
                TopAppBar(
                    navigationIcon = {
                        AiryCircleBackButton(
                            onClick = handleNavigateBack,
                        )
                    },
                    title = {
                        val titleDepth = remember(state.currentPath) {
                            val trimmed = state.currentPath.trim('/', '\\')
                            if (trimmed.isEmpty()) 0 else trimmed.count { it == '/' || it == '\\' } + 1
                        }
                        val prevTitleDepthRef = remember { intArrayOf(titleDepth) }
                        val titleDir = remember(titleDepth) {
                            val prev = prevTitleDepthRef[0]
                            prevTitleDepthRef[0] = titleDepth
                            if (titleDepth >= prev) 1 else -1
                        }
                        Box(
                            modifier = Modifier
                                .padding(start = 6.dp)
                                .then(
                                    if (showLargeBrowserTitle) {
                                        Modifier.collapsingTopBarTitle(collapseProvider)
                                    } else {
                                        Modifier
                                    },
                                )
                                .clip(RoundedCornerShape(10.dp))
                                .clickable(onClick = onExitServer)
                                .padding(horizontal = 4.dp, vertical = 4.dp),
                        ) {
                            AnimatedContent(
                                targetState = currentFolderTitle,
                                transitionSpec = {
                                    (slideInVertically(tween(200)) { (it * 0.42f * titleDir).toInt() } + fadeIn(tween(180))) togetherWith
                                        (slideOutVertically(tween(150)) { (-it * 0.42f * titleDir).toInt() } + fadeOut(tween(120)))
                                },
                                label = "browser_folder_title",
                            ) { label ->
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.titleLarge,
                                    maxLines = 1,
                                    modifier = Modifier.basicMarquee(
                                        iterations = Int.MAX_VALUE,
                                        initialDelayMillis = 1500,
                                    ),
                                )
                            }
                        }
                    },
                    actions = {
                        if (useExternalTopActionPill) {
                            Spacer(Modifier.width(196.dp))
                        } else {
                        val isFav = isCurrentFolderFavorite(state.currentPath)
                        AiryTopActionPill {
                            QingzhouIconButton(
                                onClick = { onToggleFavoriteFolder(state.currentPath) },
                                modifier = Modifier.size(36.dp),
                            ) {
                                Icon(
                                    imageVector = if (isFav) QingzhouIcons.Star else QingzhouIcons.StarOutline,
                                    contentDescription = if (isFav) "取消收藏目录" else "收藏当前目录",
                                    tint = if (isFav) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                            QingzhouIconButton(
                                onClick = { controller.setSearchActive(true) },
                                modifier = Modifier.size(36.dp),
                            ) {
                                Icon(QingzhouIcons.Search, contentDescription = "搜索", modifier = Modifier.size(20.dp))
                            }
                            Box {
                                QingzhouIconButton(
                                    onClick = { sortMenuExpanded = true },
                                    modifier = Modifier.size(36.dp),
                                ) {
                                    Icon(QingzhouIcons.Sort, contentDescription = "排序", modifier = Modifier.size(20.dp))
                                }
                                QingzhouDropdownMenu(
                                    expanded = sortMenuExpanded,
                                    onDismissRequest = { sortMenuExpanded = false },
                                ) {
                                    SortField.entries.forEach { field ->
                                        val isSelected = state.sortConfig.field == field
                                        val suffix = if (isSelected) {
                                            if (state.sortConfig.direction == SortDirection.ASC) " ↑" else " ↓"
                                        } else {
                                            ""
                                        }
                                        QingzhouDropdownItem(
                                            text = "${field.label}$suffix",
                                            selected = isSelected,
                                            onClick = {
                                                controller.updateSortField(field)
                                                sortMenuExpanded = false
                                            },
                                        )
                                    }
                                    QingzhouDropdownDivider()
                                    QingzhouDropdownItem(
                                        text = "文件夹优先",
                                        selected = state.sortConfig.foldersFirst,
                                        onClick = {
                                            controller.toggleFoldersFirst()
                                            sortMenuExpanded = false
                                        },
                                    )
                                }
                            }
                            QingzhouIconButton(
                                onClick = { controller.toggleViewMode() },
                                modifier = Modifier.size(36.dp),
                            ) {
                                Icon(
                                    imageVector = if (state.viewMode == BrowserViewMode.LIST) {
                                        QingzhouIcons.GridView
                                    } else {
                                        QingzhouIcons.ViewList
                                    },
                                    contentDescription = "切换视图",
                                    modifier = Modifier.size(19.dp),
                                )
                            }
                            QingzhouIconButton(
                                onClick = onOpenTransfers,
                                modifier = Modifier.size(36.dp),
                            ) {
                                BadgedBox(
                                    badge = {
                                        if (activeTransferCount > 0) {
                                            Badge { Text(activeTransferCount.toString()) }
                                        }
                                    },
                                ) {
                                    Icon(QingzhouIcons.SwapVert, contentDescription = "传输队列", modifier = Modifier.size(20.dp))
                                }
                            }
                        }
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = Color.Transparent,
                        scrolledContainerColor = Color.Transparent,
                    ),
                )
            }
            if (state.isBusyAction) {
                QingzhouProgressBar(
                    progress = null,
                    height = 3.dp,
                )
            }
            }
        },
        floatingOverlay = {
            if (fabExpanded) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                        ) { fabExpanded = false },
                )
            }
            if (!state.isSelectionMode) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .navigationBarsPadding()
                        .padding(
                            end = 16.dp,
                            bottom = if (clipboard != null) 84.dp else 16.dp,
                        ),
                ) {
                    QingzhouSpeedDialFab(
                        expanded = fabExpanded,
                        onToggle = { fabExpanded = !fabExpanded },
                        collapsedContentDescription = "新建或上传",
                        expandedContentDescription = "收起菜单",
                        actions = listOf(
                            SpeedDialAction(
                                label = "新建文件夹",
                                icon = QingzhouIcons.NewFolder,
                                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                onClick = {
                                    fabExpanded = false
                                    showCreateFolderDialog = true
                                },
                            ),
                            SpeedDialAction(
                                label = "上传本地文件",
                                icon = QingzhouIcons.UploadFile,
                                containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                                contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                                onClick = {
                                    fabExpanded = false
                                    onPickUploadFiles()
                                },
                            ),
                        ),
                    )
                }
            }
            if (clipboard != null) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    tonalElevation = 1.dp,
                    shadowElevation = 2.dp,
                    shape = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        val verb = if (clipboard.mode == ClipboardMode.MOVE) "移动" else "复制"
                        Text(
                            text = "已准备${verb} ${clipboard.items.size} 项",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f),
                        )
                        QingzhouGhostButton(
                            text = "取消",
                            onClick = onClearClipboard,
                            height = 40.dp,
                        )
                        Spacer(Modifier.width(6.dp))
                        QingzhouPrimaryButton(
                            text = "粘贴到此",
                            enabled = !state.isBusyAction,
                            leadingIcon = QingzhouIcons.Paste,
                            height = 40.dp,
                            onClick = {
                                controller.pasteItems(
                                    sourceServer = clipboard.sourceServer,
                                    items = clipboard.items,
                                    isMove = clipboard.mode == ClipboardMode.MOVE,
                                    onFinished = onClearClipboard,
                                )
                            },
                        )
                    }
                }
            }
        },
    ) { topContentPadding ->
        Box(modifier = Modifier.fillMaxSize()) {
            Column(modifier = Modifier.fillMaxSize()) {
            val prevDepthRef = remember { intArrayOf(if (state.loadedPath.isEmpty()) 0 else state.loadedPath.count { it == '/' } + 1) }
            val currentDepth = if (state.loadedPath.isEmpty()) 0 else state.loadedPath.count { it == '/' } + 1
            val slideDir = remember(state.loadedPath) {
                val prev = prevDepthRef[0]
                prevDepthRef[0] = currentDepth
                if (currentDepth >= prev) 1f else -1f
            }
            val pageAnimKey = "${state.loadedPath}|${state.viewMode}"
            val pageCascade = rememberCascadeProgress(
                batchKey = pageAnimKey,
                durationMs = QingzhouMotion.LIST_CASCADE_DURATION_MS,
            )
            val isListScrolling = remember(listState) { { listState.isScrollInProgress } }
            val isGridScrolling = remember(gridState) { { gridState.isScrollInProgress } }
            LaunchedEffect(state.loadedPath) {
                if (listState.firstVisibleItemIndex != 0 || listState.firstVisibleItemScrollOffset != 0) {
                    listState.scrollToItem(0)
                }
                if (gridState.firstVisibleItemIndex != 0 || gridState.firstVisibleItemScrollOffset != 0) {
                    gridState.scrollToItem(0)
                }
            }

            PullToRefreshBox(
                isRefreshing = state.isRefreshing,
                onRefresh = { controller.refresh() },
                modifier = Modifier.fillMaxSize(),
            ) {
                val errMsg = state.errorMessage
                when {
                    errMsg != null -> {
                        Box(modifier = Modifier.padding(top = topContentPadding)) {
                            BrowserErrorView(
                                message = errMsg,
                                onRetry = { controller.refresh() },
                            )
                        }
                    }
                    state.isLoading || !state.hasLoadedOnce -> {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(top = topContentPadding - 4.dp),
                        ) {
                            CollapsingLargeTitleHeader(
                                title = currentFolderTitle,
                                collapseProgressProvider = { 0f },
                                modifier = Modifier.padding(horizontal = 18.dp),
                            )
                            Box(modifier = Modifier.padding(horizontal = 14.dp)) {
                                BreadcrumbBar(
                                    serverName = state.server.name,
                                    currentPath = state.currentPath,
                                    shareName = state.server.shareName,
                                    onGoHome = onGoHome,
                                    onGoDeviceRoot = onExitServer,
                                    onNavigate = {
                                        listState.requestScrollToItem(0)
                                        gridState.requestScrollToItem(0)
                                        controller.navigateTo(it)
                                    },
                                )
                            }
                            if (state.isLoading) {
                                ShimmerListSkeleton(itemCount = 7)
                            }
                        }
                    }
                    state.visibleItems.isEmpty() -> {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(top = topContentPadding - 4.dp),
                        ) {
                            CollapsingLargeTitleHeader(
                                title = currentFolderTitle,
                                collapseProgressProvider = { 0f },
                                modifier = Modifier.padding(horizontal = 18.dp),
                            )
                            Box(modifier = Modifier.padding(horizontal = 14.dp)) {
                                BreadcrumbBar(
                                    serverName = state.server.name,
                                    currentPath = state.currentPath,
                                    shareName = state.server.shareName,
                                    onGoHome = onGoHome,
                                    onGoDeviceRoot = onExitServer,
                                    onNavigate = {
                                        listState.requestScrollToItem(0)
                                        gridState.requestScrollToItem(0)
                                        controller.navigateTo(it)
                                    },
                                )
                            }
                            BrowserEmptyView(
                                isFiltered = state.searchQuery.isNotBlank(),
                            )
                        }
                    }
                    state.viewMode == BrowserViewMode.LIST -> {
                        LazyColumn(
                            state = listState,
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(
                                start = 14.dp,
                                end = 14.dp,
                                top = topContentPadding - 4.dp,
                                bottom = if (clipboard != null) 144.dp else 96.dp,
                            ),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            item(key = "browser_large_title", contentType = -1) {
                                Column(modifier = Modifier.fillMaxWidth()) {
                                    CollapsingLargeTitleHeader(
                                        title = currentFolderTitle,
                                        collapseProgressProvider = collapseProvider,
                                        modifier = Modifier.padding(horizontal = 4.dp),
                                    )
                                    BreadcrumbBar(
                                        serverName = state.server.name,
                                        currentPath = state.currentPath,
                                        shareName = state.server.shareName,
                                        onGoHome = onGoHome,
                                        onGoDeviceRoot = onExitServer,
                                        onNavigate = {
                                            listState.requestScrollToItem(0)
                                            gridState.requestScrollToItem(0)
                                            controller.navigateTo(it)
                                        },
                                    )
                                }
                            }
                            itemsIndexed(
                                items = state.visibleItems,
                                key = { _, it -> it.path },
                                contentType = { _, it ->
                                    when {
                                        it.isDirectory -> 0
                                        it.supportsThumbnail -> 1
                                        else -> 2
                                    }
                                },
                            ) { index, item ->
                                val selected = state.selectedPaths.isNotEmpty() && item.path in state.selectedPaths
                                FileListRow(
                                    server = state.server,
                                    item = item,
                                    thumbnailLoader = thumbnailLoader,
                                    enableThumbnails = enableThumbnails,
                                    selected = selected,
                                    onCaptureLaunchRect = onCaptureLaunchRect,
                                    isScrollingProvider = isListScrolling,
                                    modifier = Modifier.cascadeItem(
                                        progressProvider = pageCascade,
                                        index = index,
                                        staggerFraction = QingzhouMotion.LIST_STAGGER_FRACTION,
                                        windowFraction = QingzhouMotion.LIST_WINDOW_FRACTION,
                                        maxAnimatedIndex = 10,
                                        slideX = slideDir * QingzhouMotion.LIST_SLIDE_X_PX,
                                    ),
                                    onClick = {
                                        if (state.isSelectionMode) {
                                            controller.toggleSelect(item)
                                        } else if (item.isDirectory) {
                                            listState.requestScrollToItem(0)
                                            controller.navigateTo(item.path)
                                        } else if (item.category == FileCategory.IMAGE) {
                                            val imgs = state.visibleItems.filter { it.category == FileCategory.IMAGE }
                                            val idx = imgs.indexOfFirst { it.path == item.path }.coerceAtLeast(0)
                                            onOpenImageGallery(imgs, idx)
                                        } else if (item.category == FileCategory.VIDEO) {
                                            val rawVideos = state.rawItems.filter { it.category == FileCategory.VIDEO }
                                            val videos = NaturalEpisodeSorter.sortEpisodes(rawVideos)
                                            val subs = state.rawItems.filter { it.isSubtitle }
                                            onOpenVideoPlayer(item, videos, subs)
                                        } else if (item.category == FileCategory.AUDIO) {
                                            val playlist = state.visibleItems.filter { it.category == FileCategory.AUDIO }
                                            val lyrics = state.rawItems.filter { it.isLyrics }
                                            onOpenAudioPlayer(item, playlist, lyrics)
                                        } else if (item.isPdf) {
                                            onOpenPdfViewer(item)
                                        } else if (item.isOffice) {
                                            onOpenOfficeViewer(item)
                                        } else if (item.isZip) {
                                            onOpenZipViewer(item)
                                        } else if (item.isExtraArchive) {
                                            onOpenExtraArchive(item)
                                        } else if (item.isTextPreviewable) {
                                            onOpenTextViewer(item)
                                        } else {
                                            actionTarget = item
                                        }
                                    },
                                    onLongClick = { controller.toggleSelect(item) },
                                    onMoreClick = { actionTarget = item },
                                )
                            }
                        }
                    }
                    else -> {
                        LazyVerticalGrid(
                            state = gridState,
                            columns = GridCells.Fixed(2),
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(
                                start = 14.dp,
                                end = 14.dp,
                                top = topContentPadding - 4.dp,
                                bottom = if (clipboard != null) 144.dp else 96.dp,
                            ),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            item(
                                key = "browser_grid_large_title",
                                span = { GridItemSpan(maxLineSpan) },
                                contentType = -1,
                            ) {
                                Column(modifier = Modifier.fillMaxWidth()) {
                                    CollapsingLargeTitleHeader(
                                        title = currentFolderTitle,
                                        collapseProgressProvider = collapseProvider,
                                        modifier = Modifier.padding(horizontal = 4.dp),
                                    )
                                    BreadcrumbBar(
                                        serverName = state.server.name,
                                        currentPath = state.currentPath,
                                        shareName = state.server.shareName,
                                        onGoHome = onGoHome,
                                        onGoDeviceRoot = onExitServer,
                                        onNavigate = {
                                            listState.requestScrollToItem(0)
                                            gridState.requestScrollToItem(0)
                                            controller.navigateTo(it)
                                        },
                                    )
                                }
                            }
                            itemsIndexed(
                                items = state.visibleItems,
                                key = { _, it -> it.path },
                                contentType = { _, it ->
                                    when {
                                        it.isDirectory -> 0
                                        it.supportsThumbnail -> 1
                                        else -> 2
                                    }
                                },
                            ) { index, item ->
                                val selected = state.selectedPaths.isNotEmpty() && item.path in state.selectedPaths
                                FileGridCard(
                                    server = state.server,
                                    item = item,
                                    thumbnailLoader = thumbnailLoader,
                                    enableThumbnails = enableThumbnails,
                                    selected = selected,
                                    onCaptureLaunchRect = onCaptureLaunchRect,
                                    isScrollingProvider = isGridScrolling,
                                    modifier = Modifier.cascadeItem(
                                        progressProvider = pageCascade,
                                        index = index,
                                        staggerFraction = QingzhouMotion.GRID_STAGGER_FRACTION,
                                        windowFraction = QingzhouMotion.LIST_WINDOW_FRACTION,
                                        maxAnimatedIndex = 12,
                                        slideX = slideDir * QingzhouMotion.GRID_SLIDE_X_PX,
                                    ),
                                    onClick = {
                                        if (state.isSelectionMode) {
                                            controller.toggleSelect(item)
                                        } else if (item.isDirectory) {
                                            gridState.requestScrollToItem(0)
                                            controller.navigateTo(item.path)
                                        } else if (item.category == FileCategory.IMAGE) {
                                            val imgs = state.visibleItems.filter { it.category == FileCategory.IMAGE }
                                            val idx = imgs.indexOfFirst { it.path == item.path }.coerceAtLeast(0)
                                            onOpenImageGallery(imgs, idx)
                                        } else if (item.category == FileCategory.VIDEO) {
                                            val rawVideos = state.rawItems.filter { it.category == FileCategory.VIDEO }
                                            val videos = NaturalEpisodeSorter.sortEpisodes(rawVideos)
                                            val subs = state.rawItems.filter { it.isSubtitle }
                                            onOpenVideoPlayer(item, videos, subs)
                                        } else if (item.category == FileCategory.AUDIO) {
                                            val playlist = state.visibleItems.filter { it.category == FileCategory.AUDIO }
                                            val lyrics = state.rawItems.filter { it.isLyrics }
                                            onOpenAudioPlayer(item, playlist, lyrics)
                                        } else if (item.isPdf) {
                                            onOpenPdfViewer(item)
                                        } else if (item.isOffice) {
                                            onOpenOfficeViewer(item)
                                        } else if (item.isZip) {
                                            onOpenZipViewer(item)
                                        } else if (item.isExtraArchive) {
                                            onOpenExtraArchive(item)
                                        } else if (item.isTextPreviewable) {
                                            onOpenTextViewer(item)
                                        } else {
                                            actionTarget = item
                                        }
                                    },
                                    onLongClick = { controller.toggleSelect(item) },
                                )
                            }
                        }
                    }
                }
            }
        }
        }
    }
    }

    actionTarget?.let { item ->
        FileActionSheet(
            item = item,
            onDismiss = { actionTarget = null },
            onOpen = {
                actionTarget = null
                if (item.isDirectory) {
                    controller.navigateTo(item.path)
                } else {
                    controller.openFileExternally(item)
                }
            },
            onDownload = {
                actionTarget = null
                controller.downloadItems(listOf(item))
            },
            onCopy = {
                actionTarget = null
                onSetClipboard(ClipboardMode.COPY, listOf(item))
            },
            onMove = {
                actionTarget = null
                onSetClipboard(ClipboardMode.MOVE, listOf(item))
            },
            onRename = {
                actionTarget = null
                renameTarget = item
            },
            onDelete = {
                actionTarget = null
                deleteTargets = listOf(item)
            },
        )
    }

    if (showCreateFolderDialog) {
        TextInputDialog(
            title = "新建文件夹",
            label = "文件夹名称",
            initialValue = "",
            confirmLabel = "创建",
            onDismiss = { showCreateFolderDialog = false },
            onConfirm = { name ->
                showCreateFolderDialog = false
                controller.createFolder(name)
            },
        )
    }

    renameTarget?.let { target ->
        TextInputDialog(
            title = "重命名",
            label = "新名称",
            initialValue = target.name,
            confirmLabel = "确定",
            onDismiss = { renameTarget = null },
            onConfirm = { newName ->
                renameTarget = null
                controller.renameItem(target, newName)
            },
        )
    }

    if (deleteTargets.isNotEmpty()) {
        val label = if (deleteTargets.size == 1) {
            "“${deleteTargets.first().name}”"
        } else {
            "选中的 ${deleteTargets.size} 个项目"
        }
        QingzhouDialog(
            onDismissRequest = { deleteTargets = emptyList() },
            title = "确认删除",
            icon = QingzhouIcons.Delete,
            iconTint = MaterialTheme.colorScheme.error,
            actions = {
                QingzhouGhostButton(
                    text = "取消",
                    onClick = { deleteTargets = emptyList() },
                )
                QingzhouDangerButton(
                    text = "永久删除",
                    onClick = {
                        val toDelete = deleteTargets
                        deleteTargets = emptyList()
                        controller.deleteItems(toDelete)
                    },
                )
            },
        ) {
            Text(
                text = "将从远程 SMB 共享永久删除 $label，此操作不可撤销。",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
