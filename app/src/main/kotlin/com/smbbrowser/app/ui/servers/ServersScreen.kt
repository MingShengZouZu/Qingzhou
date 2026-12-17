package com.smbbrowser.app.ui.servers

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lan
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material.icons.rounded.SwapVert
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.smbbrowser.app.data.model.SmbServer
import com.smbbrowser.app.data.smb.SmbProtocolProbe
import com.smbbrowser.app.data.smb.SmbProtocolStatus
import com.smbbrowser.app.ui.common.AiryTopActionPill
import com.smbbrowser.app.ui.common.CollapsingLargeTitleHeader
import com.smbbrowser.app.ui.common.FrostedTopBarScaffold
import com.smbbrowser.app.ui.common.QingzhouAnimatedTopSearchBar
import com.smbbrowser.app.ui.common.QingzhouDangerButton
import com.smbbrowser.app.ui.common.QingzhouDialog
import com.smbbrowser.app.ui.common.QingzhouDropdownItem
import com.smbbrowser.app.ui.common.QingzhouDropdownMenu
import com.smbbrowser.app.ui.common.QingzhouGhostButton
import com.smbbrowser.app.ui.common.QingzhouPrimaryButton
import com.smbbrowser.app.ui.common.QingzhouTonalButton
import com.smbbrowser.app.ui.common.collapsingTopBarTitle
import com.smbbrowser.app.ui.common.largeTitleCollapseProgress
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Suppress("CyclomaticComplexMethod")
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ServersScreen(
    servers: List<SmbServer>,
    activeTransferCount: Int,
    showFabGuide: Boolean = false,
    onDismissFabGuide: () -> Unit = {},
    onOpenServer: (SmbServer) -> Unit,
    onAddServer: () -> Unit,
    onScanLan: () -> Unit,
    onEditServer: (SmbServer) -> Unit = {},
    onSaveServer: (SmbServer) -> Unit = {},
    onTestConnection: suspend (SmbServer) -> Result<String> = { Result.success("连接正常") },
    onDeleteServer: (SmbServer) -> Unit,
    onOpenTransfers: () -> Unit,
    onReorderServers: (List<String>) -> Unit = {},
    useExternalTopActionPill: Boolean = false,
    externalSearchActive: Boolean = false,
    onSearchActiveChange: (Boolean) -> Unit = {},
    externalProtocolMap: Map<String, SmbProtocolStatus>? = null,
    isTabActive: Boolean = true,
) {
    var pendingDelete by remember { mutableStateOf<SmbServer?>(null) }
    var expandedServerId by remember { mutableStateOf<String?>(null) }
    var searchQuery by remember { mutableStateOf("") }
    val searchFocusRequester = remember { FocusRequester() }
    LaunchedEffect(externalSearchActive, isTabActive) {
        if (externalSearchActive && isTabActive) {
            delay(260L)
            runCatching { searchFocusRequester.requestFocus() }
        } else if (!externalSearchActive) {
            searchQuery = ""
        }
    }
    var protocolSheetServer by remember { mutableStateOf<SmbServer?>(null) }
    var showGeneralProtocolSheet by remember { mutableStateOf(false) }
    var isReprobingProtocol by remember { mutableStateOf(false) }
    var fabExpanded by remember { mutableStateOf(false) }
    var protocolMap by remember { mutableStateOf<Map<String, SmbProtocolStatus>>(emptyMap()) }
    LaunchedEffect(externalProtocolMap) {
        if (externalProtocolMap != null) protocolMap = externalProtocolMap
    }
    val coroutineScope = rememberCoroutineScope()

    val serverProbeKey = remember(servers) { servers.joinToString("|") { "${it.id}:${it.host}:${it.port}" } }
    var probeEpoch by remember { mutableIntStateOf(0) }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                probeEpoch++
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(serverProbeKey, isTabActive, probeEpoch, externalProtocolMap == null) {
        if (externalProtocolMap != null) return@LaunchedEffect
        if (servers.isEmpty()) {
            protocolMap = emptyMap()
            return@LaunchedEffect
        }
        if (!isTabActive) return@LaunchedEffect
        // Let tab transition finish cleanly before triggering SMB2/SMB3 protocol probes
        delay(220L)
        while (isActive) {
            val probed = withContext(Dispatchers.IO) {
                coroutineScope {
                    servers.map { srv ->
                        async {
                            srv.id to SmbProtocolProbe.probe(srv.host, srv.port)
                        }
                    }.awaitAll().toMap()
                }
            }
            protocolMap = probed
            delay(15_000L)
        }
    }

    val listState = rememberLazyListState()
    var orderedServers by remember { mutableStateOf(servers) }
    var draggingId by remember { mutableStateOf<String?>(null) }
    var dragOffsetY by remember { mutableFloatStateOf(0f) }
    val haptic = LocalHapticFeedback.current
    val itemSpacingPx = with(LocalDensity.current) { 12.dp.toPx() }

    LaunchedEffect(servers) {
        if (draggingId == null) {
            orderedServers = servers
        }
    }

    fun performDragDelta(deltaY: Float) {
        val activeId = draggingId ?: return
        dragOffsetY += deltaY
        val currentIdx = orderedServers.indexOfFirst { it.id == activeId }
        if (currentIdx < 0) return
        val itemSize = listState.layoutInfo.visibleItemsInfo
            .firstOrNull { it.key == activeId }
            ?.size
            ?.toFloat()
            ?: 210f
        val step = itemSize + itemSpacingPx
        if (dragOffsetY > step * 0.52f && currentIdx < orderedServers.lastIndex) {
            val mutable = orderedServers.toMutableList()
            val moved = mutable.removeAt(currentIdx)
            mutable.add(currentIdx + 1, moved)
            orderedServers = mutable
            dragOffsetY -= step
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        } else if (dragOffsetY < -step * 0.52f && currentIdx > 0) {
            val mutable = orderedServers.toMutableList()
            val moved = mutable.removeAt(currentIdx)
            mutable.add(currentIdx - 1, moved)
            orderedServers = mutable
            dragOffsetY += step
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
    }

    fun finishDrag() {
        if (draggingId != null) {
            val finalIds = orderedServers.map { it.id }
            draggingId = null
            dragOffsetY = 0f
            onReorderServers(finalIds)
        }
    }
    val collapseRangePx = with(LocalDensity.current) { 54.dp.toPx() }
    val collapseProvider = remember(listState, collapseRangePx) {
        { listState.largeTitleCollapseProgress(collapseRangePx) }
    }
    val isScrolled by remember {
        derivedStateOf {
            listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 8
        }
    }

    BackHandler(enabled = isTabActive && (fabExpanded || expandedServerId != null || externalSearchActive)) {
        when {
            externalSearchActive -> {
                searchQuery = ""
                onSearchActiveChange(false)
            }
            fabExpanded -> fabExpanded = false
            else -> expandedServerId = null
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Transparent),
    ) {
        FrostedTopBarScaffold(
            isScrolled = isScrolled,
            topBar = {
                TopAppBar(
                    title = {
                        QingzhouAnimatedTopSearchBar(
                            searchActive = externalSearchActive,
                            query = searchQuery,
                            onQueryChange = { searchQuery = it },
                            placeholder = "搜索设备名称...",
                            onClose = {
                                searchQuery = ""
                                onSearchActiveChange(false)
                            },
                            focusRequester = searchFocusRequester,
                        ) {
                            Text(
                                text = "设备",
                                style = MaterialTheme.typography.titleLarge.copy(
                                    fontWeight = FontWeight.SemiBold,
                                ),
                                color = if (orderedServers.isNotEmpty()) {
                                    MaterialTheme.colorScheme.onSurface.copy(alpha = 0.58f)
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                },
                                modifier = if (orderedServers.isNotEmpty()) {
                                    Modifier.collapsingTopBarTitle(collapseProvider)
                                } else {
                                    Modifier
                                },
                            )
                        }
                    },
                    actions = {
                        if (!useExternalTopActionPill) {
                        AiryTopActionPill {
                            Box {
                                QingzhouIconButton(
                                    onClick = {
                                        if (showFabGuide) onDismissFabGuide()
                                        fabExpanded = !fabExpanded
                                    },
                                    modifier = Modifier.size(38.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Add,
                                        contentDescription = "添加或扫描设备",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(21.dp),
                                    )
                                }
                                QingzhouDropdownMenu(
                                    expanded = fabExpanded,
                                    onDismissRequest = { fabExpanded = false },
                                ) {
                                    QingzhouDropdownItem(
                                        text = "扫描局域网设备",
                                        leadingIcon = Icons.Rounded.Radar,
                                        onClick = {
                                            fabExpanded = false
                                            onScanLan()
                                        },
                                    )
                                    QingzhouDropdownItem(
                                        text = "手动添加服务器",
                                        leadingIcon = Icons.Rounded.Dns,
                                        onClick = {
                                            fabExpanded = false
                                            onAddServer()
                                        },
                                    )
                                }
                            }
                            QingzhouIconButton(onClick = onOpenTransfers, modifier = Modifier.size(38.dp)) {
                                BadgedBox(
                                    badge = {
                                        if (activeTransferCount > 0) {
                                            Badge {
                                                Text(activeTransferCount.toString())
                                            }
                                        }
                                    },
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.SwapVert,
                                        contentDescription = "传输面板",
                                        modifier = Modifier.size(20.dp),
                                    )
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
            },
            floatingOverlay = {
                AnimatedVisibility(
                    visible = showFabGuide && !fabExpanded,
                    enter = fadeIn(tween(260)) + slideInVertically(tween(260)) { -it / 3 },
                    exit = fadeOut(tween(160)) + scaleOut(targetScale = 0.9f),
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .statusBarsPadding()
                        .padding(top = 60.dp, end = 16.dp),
                ) {
                    val pulse = rememberInfiniteTransition(label = "fab_guide_pulse")
                    val bobOffset by pulse.animateFloat(
                        initialValue = 0f,
                        targetValue = 5f,
                        animationSpec = infiniteRepeatable(
                            animation = tween(900),
                            repeatMode = RepeatMode.Reverse,
                        ),
                        label = "fab_guide_bob",
                    )
                    Surface(
                        onClick = {
                            onDismissFabGuide()
                            fabExpanded = true
                        },
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shadowElevation = 3.dp,
                        modifier = Modifier.graphicsLayer { translationY = bobOffset },
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = "点右上角「+」扫描或添加设备",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "关闭提示",
                                tint = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.7f),
                                modifier = Modifier.size(14.dp),
                            )
                        }
                    }
                }
            },
        ) { topContentPadding ->
            if (servers.isEmpty()) {
                EmptyServersState(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(top = topContentPadding),
                    onAddServer = onAddServer,
                    onScanLan = onScanLan,
                    onShowProtocolInfo = { showGeneralProtocolSheet = true },
                )
            } else {
                BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                    val displayedServers = remember(orderedServers, searchQuery) {
                        val q = searchQuery.trim()
                        if (q.isEmpty()) orderedServers
                        else orderedServers.filter { srv ->
                            srv.name.contains(q, ignoreCase = true) ||
                                srv.shareName.contains(q, ignoreCase = true)
                        }
                    }
                    val estimatedContent = topContentPadding + 170.dp + (displayedServers.size * 88).dp
                    val minTailSpacer = if (expandedServerId != null || externalSearchActive) {
                        0.dp
                    } else {
                        (maxHeight + 56.dp - estimatedContent).coerceAtLeast(0.dp)
                    }
                    LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .fillMaxSize()
                            .imePadding(),
                        contentPadding = PaddingValues(
                            start = 16.dp,
                            end = 16.dp,
                            top = topContentPadding - 6.dp,
                            bottom = 118.dp,
                        ),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        item(key = "devices_large_title", contentType = 0) {
                            CollapsingLargeTitleHeader(
                                title = "设备",
                                collapseProgressProvider = collapseProvider,
                                modifier = Modifier.padding(horizontal = 2.dp),
                            )
                        }

                        if (displayedServers.isEmpty() && searchQuery.isNotBlank()) {
                            item(key = "devices_search_empty") {
                                Surface(
                                    shape = RoundedCornerShape(20.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                                    border = BorderStroke(0.6.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 8.dp),
                                ) {
                                    Text(
                                        text = "未找到包含“${searchQuery.trim()}”的设备",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier.padding(vertical = 28.dp, horizontal = 16.dp),
                                    )
                                }
                            }
                        }

                        items(displayedServers, key = { it.id }) { server ->
                            val isDragging = draggingId == server.id
                            val isExpanded = expandedServerId == server.id
                            val dragScale by animateFloatAsState(
                                targetValue = if (isDragging) 1.025f else 1f,
                                animationSpec = spring(dampingRatio = 0.78f, stiffness = 460f),
                                label = "server_drag_scale_${server.id}",
                            )
                            ServerCard(
                                server = server,
                                protocolStatus = protocolMap[server.id],
                                isDragging = isDragging,
                                isExpanded = isExpanded,
                                showDragHandle = orderedServers.size > 1,
                                onStartDrag = {
                                    expandedServerId = null
                                    draggingId = server.id
                                    dragOffsetY = 0f
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                },
                                onDragDelta = { deltaY -> performDragDelta(deltaY) },
                                onEndDrag = { finishDrag() },
                                onClick = { if (draggingId == null) onOpenServer(server) },
                                onToggleExpand = {
                                    expandedServerId = if (isExpanded) null else server.id
                                },
                                onProtocolClick = { protocolSheetServer = server },
                                onTestConnection = onTestConnection,
                                onSave = { updated ->
                                    onSaveServer(updated)
                                    expandedServerId = null
                                    coroutineScope.launch {
                                        val res = withContext(Dispatchers.IO) {
                                            SmbProtocolProbe.probe(updated.host, updated.port)
                                        }
                                        protocolMap = protocolMap + (updated.id to res)
                                    }
                                },
                                onDelete = { pendingDelete = server },
                                modifier = Modifier
                                    .then(
                                        if (draggingId != null && !isDragging) {
                                            Modifier.animateItem(
                                                placementSpec = spring(dampingRatio = 0.86f, stiffness = 680f),
                                            )
                                        } else {
                                            Modifier
                                        },
                                    )
                                    .zIndex(if (isDragging) 10f else 0f)
                                    .graphicsLayer {
                                        translationY = if (isDragging) dragOffsetY else 0f
                                        scaleX = dragScale
                                        scaleY = dragScale
                                    },
                            )
                        }

                        if (minTailSpacer > 0.dp) {
                            item(key = "devices_scroll_tail", contentType = 2) {
                                Spacer(Modifier.height(minTailSpacer))
                            }
                        }
                    }
                }
            }
        }
    }

    if (protocolSheetServer != null || showGeneralProtocolSheet) {
        val targetServer = protocolSheetServer
        SmbProtocolDetailSheet(
            server = targetServer,
            protocolStatus = targetServer?.let { protocolMap[it.id] },
            isReprobing = isReprobingProtocol,
            onReprobe = {
                val srv = targetServer ?: return@SmbProtocolDetailSheet
                if (isReprobingProtocol) return@SmbProtocolDetailSheet
                isReprobingProtocol = true
                coroutineScope.launch {
                    val result = withContext(Dispatchers.IO) {
                        SmbProtocolProbe.probe(srv.host, srv.port)
                    }
                    protocolMap = protocolMap + (srv.id to result)
                    isReprobingProtocol = false
                }
            },
            onDismiss = {
                protocolSheetServer = null
                showGeneralProtocolSheet = false
            },
        )
    }

    pendingDelete?.let { target ->
        QingzhouDialog(
            onDismissRequest = { pendingDelete = null },
            title = "删除服务器",
            icon = Icons.Rounded.DeleteOutline,
            iconTint = MaterialTheme.colorScheme.error,
            actions = {
                QingzhouGhostButton(
                    text = "取消",
                    onClick = { pendingDelete = null },
                )
                QingzhouDangerButton(
                    text = "删除",
                    onClick = {
                        onDeleteServer(target)
                        pendingDelete = null
                    },
                )
            },
        ) {
            Text(
                text = "确定要移除“${target.name}”吗？此操作不会删除远程共享中的任何文件。",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}


@Composable
private fun EmptyServersState(
    modifier: Modifier = Modifier,
    onAddServer: () -> Unit,
    onScanLan: () -> Unit,
    onShowProtocolInfo: () -> Unit,
) {
    Column(
        modifier = modifier.padding(horizontal = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(
            modifier = Modifier
                .size(92.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.Lan,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(44.dp),
            )
        }
        Spacer(Modifier.height(24.dp))
        Text(
            text = "连接你的局域网存储",
            style = MaterialTheme.typography.headlineMedium,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(10.dp))
        Text(
            text = "支持 NAS、Windows、macOS 与 Linux 的 SMB2 / SMB3 共享目录。添加服务器后即可高速浏览、预览与传输文件。",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(10.dp))
        QingzhouGhostButton(
            text = "了解 SMB2-SMB3.1.1 协议支持",
            onClick = onShowProtocolInfo,
            leadingIcon = Icons.Rounded.Info,
            contentColor = MaterialTheme.colorScheme.primary,
        )
        Spacer(Modifier.height(18.dp))
        QingzhouPrimaryButton(
            text = "自动扫描局域网设备",
            onClick = onScanLan,
            leadingIcon = Icons.Rounded.Radar,
            height = 48.dp,
            contentPadding = PaddingValues(horizontal = 24.dp),
        )
        Spacer(Modifier.height(12.dp))
        QingzhouTonalButton(
            text = "手动添加服务器",
            onClick = onAddServer,
            leadingIcon = Icons.Rounded.Add,
            height = 46.dp,
            contentPadding = PaddingValues(horizontal = 24.dp),
        )
    }
}
