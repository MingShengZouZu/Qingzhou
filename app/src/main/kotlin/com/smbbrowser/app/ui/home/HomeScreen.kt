package com.smbbrowser.app.ui.home

import androidx.activity.compose.BackHandler
import com.smbbrowser.app.ui.common.LocalReduceMotion
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ViewList
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.smbbrowser.app.R
import com.smbbrowser.app.data.media.PrewarmStatus
import com.smbbrowser.app.data.media.ThumbnailLoader
import com.smbbrowser.app.data.model.FavoriteFolder
import com.smbbrowser.app.data.model.FileCategory
import com.smbbrowser.app.data.model.SmbServer
import com.smbbrowser.app.data.smb.SmbProtocolStatus
import com.smbbrowser.app.ui.common.HomeDeviceBadgeTone
import com.smbbrowser.app.ui.common.resolveHomeDeviceBadge
import com.smbbrowser.app.data.storage.RecentFileRecord
import com.smbbrowser.app.ui.common.AiryTopActionPill
import com.smbbrowser.app.ui.common.CollapsingLargeTitleHeader
import com.smbbrowser.app.ui.common.FrostedTopBarScaffold
import com.smbbrowser.app.ui.common.QingzhouAnimatedTopSearchBar
import com.smbbrowser.app.ui.common.QingzhouMicroIconButton
import com.smbbrowser.app.ui.common.collapsingTopBarTitle
import com.smbbrowser.app.ui.common.largeTitleCollapseProgress
import com.smbbrowser.app.ui.common.qingzhouBouncePress
import com.smbbrowser.app.ui.common.qingzhouStaggerEntrance
import java.util.EnumMap
import kotlinx.coroutines.delay

@Suppress("CyclomaticComplexMethod")
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    servers: List<SmbServer>,
    favorites: List<FavoriteFolder>,
    recentFiles: List<RecentFileRecord>,
    indexedMedia: List<RecentFileRecord>,
    thumbnailLoader: ThumbnailLoader,
    enableThumbnails: Boolean,
    searchExpandedByDefault: Boolean,
    activeTransferCount: Int,
    prewarmStatus: PrewarmStatus = PrewarmStatus(),
    serverProtocols: Map<String, SmbProtocolStatus> = emptyMap(),
    activeCategorySheet: QuickMediaType? = null,
    onActiveCategorySheetChange: (QuickMediaType?) -> Unit = {},
    categoryScrollPositions: Map<QuickMediaType, Pair<Int, Int>> = emptyMap(),
    onCategoryScrollChange: (QuickMediaType, Int, Int) -> Unit = { _, _, _ -> },
    onSearchIndexed: suspend (String) -> List<RecentFileRecord> = { emptyList() },
    onOpenServer: (SmbServer) -> Unit,
    onOpenFavorite: (FavoriteFolder) -> Unit,
    onRemoveFavorite: (FavoriteFolder) -> Unit,
    onOpenRecentRecord: (RecentFileRecord) -> Unit,
    onCaptureLaunchRect: (Float, Float, Float, Float) -> Unit = { _, _, _, _ -> },
    onLocateRecord: (RecentFileRecord) -> Unit = {},
    onClearRecentFiles: () -> Unit,
    onOpenTransfers: () -> Unit,
    onGoToDevicesTab: () -> Unit,
    useExternalTopActionPill: Boolean = false,
    externalSearchActive: Boolean = false,
    onInlineSearchActiveChange: (Boolean) -> Unit = {},
    entranceStarted: Boolean = true,
    isTabActive: Boolean = true,
) {
    val serverMap = remember(servers) { servers.associateBy { it.id } }

    // Inline search state (single source of truth via externalSearchActive when using external pill)
    val context = androidx.compose.ui.platform.LocalContext.current
    val homeLayoutPrefs = remember(context) {
        context.getSharedPreferences("qingzhou_home_layout", android.content.Context.MODE_PRIVATE)
    }
    var localInlineSearchActive by remember { mutableStateOf(false) }
    val inlineSearchActive = if (useExternalTopActionPill) externalSearchActive else localInlineSearchActive
    fun setInlineSearchActive(active: Boolean) {
        if (!useExternalTopActionPill) {
            localInlineSearchActive = active
        }
        onInlineSearchActiveChange(active)
    }
    var searchQuery by remember { mutableStateOf("") }
    var favoritesExpanded by remember { mutableStateOf(false) }
    var favoritesGridMode by remember {
        mutableStateOf(homeLayoutPrefs.getBoolean("favorites_grid", false))
    }
    var recentGridMode by remember {
        mutableStateOf(homeLayoutPrefs.getBoolean("recent_grid", false))
    }
    var recentVisible by remember { mutableStateOf(true) }
    var memoriesVisible by remember { mutableStateOf(true) }

    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(inlineSearchActive, isTabActive) {
        if (inlineSearchActive && isTabActive) {
            delay(260L)
            runCatching { focusRequester.requestFocus() }
        } else if (!inlineSearchActive) {
            searchQuery = ""
        }
    }

    // Reset inline single-line search if user switches default mode in settings
    LaunchedEffect(searchExpandedByDefault) {
        if (searchExpandedByDefault) {
            setInlineSearchActive(false)
        }
    }

    BackHandler(enabled = isTabActive && (inlineSearchActive || searchQuery.isNotBlank())) {
        searchQuery = ""
        setInlineSearchActive(false)
    }

    val memories by produceState<List<RecentFileRecord>>(
        initialValue = emptyList(),
        recentFiles,
        indexedMedia,
        serverMap,
    ) {
        value = withContext(Dispatchers.Default) {
            val merged = LinkedHashMap<String, RecentFileRecord>()
            (recentFiles + indexedMedia).forEach { rec ->
                if (rec.serverId in serverMap) {
                    val cat = rec.toSmbFileItem().category
                    if ((cat == FileCategory.IMAGE || cat == FileCategory.VIDEO) && rec.id !in merged) {
                        merged[rec.id] = rec
                        if (merged.size >= 12) return@forEach
                    }
                }
            }
            merged.values.take(12)
        }
    }

    val validRecentFiles = remember(recentFiles, serverMap) {
        recentFiles.filter { it.serverId in serverMap }
    }

    var ftsMatchedFiles by remember { mutableStateOf<List<RecentFileRecord>>(emptyList()) }
    LaunchedEffect(searchQuery) {
        val q = searchQuery.trim()
        if (q.isEmpty()) {
            ftsMatchedFiles = emptyList()
        } else {
            delay(120L)
            ftsMatchedFiles = onSearchIndexed(q)
        }
    }

    val searchResults = remember(searchQuery, servers, favorites, recentFiles, indexedMedia, ftsMatchedFiles, serverMap) {
        val q = searchQuery.trim()
        if (q.isEmpty()) {
            null
        } else {
            val matchedServers = servers.filter { it.name.contains(q, ignoreCase = true) }
            val matchedFavs = favorites.filter {
                it.label.contains(q, ignoreCase = true) || it.serverName.contains(q, ignoreCase = true)
            }
            val mergedFiles = LinkedHashMap<String, RecentFileRecord>()
            ftsMatchedFiles.forEach { rec ->
                if (rec.serverId in serverMap) {
                    mergedFiles.putIfAbsent(rec.id, rec)
                }
            }
            (recentFiles + indexedMedia).forEach { rec ->
                if (rec.serverId in serverMap && rec.name.contains(q, ignoreCase = true)) {
                    mergedFiles.putIfAbsent(rec.id, rec)
                }
            }
            HomeSearchResult(
                servers = matchedServers,
                favorites = matchedFavs,
                files = mergedFiles.values.take(40),
            )
        }
    }

    val mediaCounts by produceState<Map<QuickMediaType, Int>>(
        initialValue = emptyMap(),
        recentFiles,
        indexedMedia,
        serverMap,
    ) {
        value = withContext(Dispatchers.Default) {
            val seen = HashSet<String>()
            val counts = EnumMap<QuickMediaType, Int>(QuickMediaType::class.java)
            (recentFiles + indexedMedia).forEach { rec ->
                if (rec.serverId in serverMap && seen.add(rec.id)) {
                    val cat = rec.toSmbFileItem().category
                    val type = when (cat) {
                        FileCategory.IMAGE -> QuickMediaType.PHOTOS
                        FileCategory.VIDEO -> QuickMediaType.VIDEOS
                        FileCategory.DOCUMENT, FileCategory.CODE -> QuickMediaType.DOCUMENTS
                        FileCategory.AUDIO -> QuickMediaType.AUDIO
                        else -> null
                    }
                    if (type != null) {
                        counts[type] = (counts[type] ?: 0) + 1
                    }
                }
            }
            counts
        }
    }

    val baseBg = MaterialTheme.colorScheme.background

    val listState = rememberLazyListState()
    var coldStartFinished by remember { mutableStateOf(false) }
    LaunchedEffect(entranceStarted) {
        if (entranceStarted && !coldStartFinished) {
            delay(420L)
            coldStartFinished = true
        }
    }
    var scrollDirection by remember { mutableStateOf(1) }
    LaunchedEffect(listState) {
        var prevIndex = listState.firstVisibleItemIndex
        var prevOffset = listState.firstVisibleItemScrollOffset
        androidx.compose.runtime.snapshotFlow {
            listState.firstVisibleItemIndex to listState.firstVisibleItemScrollOffset
        }.collect { (idx, off) ->
            if (idx > prevIndex || (idx == prevIndex && off > prevOffset)) {
                scrollDirection = 1
            } else if (idx < prevIndex || (idx == prevIndex && off < prevOffset)) {
                scrollDirection = -1
            }
            prevIndex = idx
            prevOffset = off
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
                            searchActive = inlineSearchActive,
                            query = searchQuery,
                            onQueryChange = { searchQuery = it },
                            placeholder = "搜索文件、目录或设备",
                            onClose = {
                                searchQuery = ""
                                setInlineSearchActive(false)
                            },
                            focusRequester = focusRequester,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(9.dp),
                                modifier = Modifier.collapsingTopBarTitle(collapseProvider),
                            ) {
                                Image(
                                    painter = painterResource(id = R.drawable.ic_brand_logo),
                                    contentDescription = "轻舟图标",
                                    modifier = Modifier
                                        .size(28.dp)
                                        .clip(RoundedCornerShape(8.dp)),
                                )
                                Text(
                                    text = "轻舟",
                                    style = MaterialTheme.typography.titleLarge.copy(
                                        fontWeight = FontWeight.SemiBold,
                                    ),
                                )
                            }
                        }
                    },
                    actions = {
                        if (!useExternalTopActionPill && !(!searchExpandedByDefault && inlineSearchActive)) {
                            AiryTopActionPill {
                                if (!searchExpandedByDefault) {
                                    QingzhouIconButton(
                                        onClick = { setInlineSearchActive(true) },
                                        modifier = Modifier.size(38.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Search,
                                            contentDescription = "搜索文件",
                                            modifier = Modifier.size(20.dp),
                                        )
                                    }
                                }
                                QingzhouIconButton(
                                    onClick = onOpenTransfers,
                                    modifier = Modifier.size(38.dp),
                                ) {
                                    BadgedBox(
                                        badge = {
                                            if (activeTransferCount > 0) {
                                                Badge { Text(activeTransferCount.toString()) }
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
        ) { topContentPadding ->
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val displayedFavCount = if (favoritesExpanded) favorites.size else favorites.size.coerceAtMost(4)
                val favHeightDp = when {
                    favorites.isEmpty() -> 92.dp
                    favoritesGridMode -> (((displayedFavCount + 1) / 2) * 86).dp
                    else -> (displayedFavCount * 74).dp
                }
                val recentHeightDp = when {
                    !recentVisible -> 44.dp
                    validRecentFiles.isEmpty() -> 116.dp
                    recentGridMode -> (((validRecentFiles.size.coerceAtMost(6) + 1) / 2) * 184).dp
                    else -> (validRecentFiles.size.coerceAtMost(6) * 74).dp
                }
                val memHeightDp = if (!memoriesVisible) 44.dp else 172.dp
                val estimatedHomeHeight = topContentPadding + 286.dp + favHeightDp + recentHeightDp + memHeightDp
                val minTailSpacer = if (searchResults != null) {
                    0.dp
                } else {
                    (maxHeight + 56.dp - estimatedHomeHeight).coerceAtLeast(0.dp)
                }
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = topContentPadding - 6.dp,
                    bottom = 116.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                // 0. OPPO/ColorOS-style collapsing large title + live device status pill
                item(key = "home_large_title") {
                    CollapsingLargeTitleHeader(
                        title = "轻舟",
                        collapseProgressProvider = collapseProvider,
                        modifier = Modifier
                            .padding(horizontal = 2.dp)
                            .qingzhouStaggerEntrance(entranceStarted, index = 0, coldStartFinished = coldStartFinished, scrollDirection = scrollDirection),
                    ) {
                        val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
                        val badge = remember(servers, serverProtocols) { resolveHomeDeviceBadge(servers, serverProtocols) }
                        val dotColor = when (badge.tone) {
                            HomeDeviceBadgeTone.ALL_ONLINE -> if (isDark) Color(0xFF34D399) else Color(0xFF10B981)
                            HomeDeviceBadgeTone.PARTIAL_OFFLINE -> if (isDark) Color(0xFFFBBF24) else Color(0xFFD97706)
                            HomeDeviceBadgeTone.ALL_OFFLINE -> if (isDark) Color(0xFFF87171) else Color(0xFFDC2626)
                            else -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
                        }
                        Surface(
                            onClick = onGoToDevicesTab,
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = if (isDark) 0.85f else 0.92f),
                            border = BorderStroke(
                                0.5.dp,
                                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
                            ),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .clip(CircleShape)
                                        .background(dotColor),
                                )
                                Text(
                                    text = badge.label,
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                                    color = if (badge.tone == HomeDeviceBadgeTone.ALL_OFFLINE) {
                                        dotColor
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                )
                            }
                        }
                    }
                }

                // 1. Default-expanded search bar below large title and above shortcuts / favorites
                if (searchExpandedByDefault) {
                    item(key = "home_search_bar") {
                        Box(modifier = Modifier.qingzhouStaggerEntrance(entranceStarted, index = 0, coldStartFinished = coldStartFinished, scrollDirection = scrollDirection)) {
                            HomeExpandedSearchBar(
                                query = searchQuery,
                                onQueryChange = { searchQuery = it },
                                onClear = { searchQuery = "" },
                            )
                        }
                    }
                }

                if (searchResults != null) {
                    if (searchResults.isEmpty) {
                        item(key = "search_empty") {
                            Surface(
                                shape = RoundedCornerShape(20.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                                border = BorderStroke(0.6.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 36.dp, horizontal = 20.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Search,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f),
                                        modifier = Modifier.size(36.dp),
                                    )
                                    Spacer(Modifier.height(10.dp))
                                    Text(
                                        text = "未找到“$searchQuery”相关内容",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    } else {
                        if (searchResults.servers.isNotEmpty()) {
                            item(key = "sr_srv_hdr") {
                                HomeSectionHeader(title = "设备 (${searchResults.servers.size})")
                            }
                            items(searchResults.servers, key = { "sr_srv_${it.id}" }) { srv ->
                                Surface(
                                    onClick = { onOpenServer(srv) },
                                    shape = RoundedCornerShape(18.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                                    border = BorderStroke(0.6.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 14.dp, vertical = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Dns,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(22.dp),
                                        )
                                        Spacer(Modifier.width(12.dp))
                                        Text(
                                            text = srv.name,
                                            style = MaterialTheme.typography.titleSmall,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                            }
                        }
                        if (searchResults.favorites.isNotEmpty()) {
                            item(key = "sr_fav_hdr") {
                                HomeSectionHeader(title = "常用目录 (${searchResults.favorites.size})")
                            }
                            items(searchResults.favorites, key = { "sr_fav_${it.id}" }) { fav ->
                                HomeFavoriteRow(
                                    favorite = fav,
                                    onClick = { onOpenFavorite(fav) },
                                    onRemove = { onRemoveFavorite(fav) },
                                )
                            }
                        }
                        if (searchResults.files.isNotEmpty()) {
                            item(key = "sr_file_hdr") {
                                HomeSectionHeader(title = "文件 (${searchResults.files.size})")
                            }
                            items(searchResults.files, key = { "sr_file_${it.id}" }) { rec ->
                                RecentFileRowCard(
                                    record = rec,
                                    server = serverMap[rec.serverId],
                                    thumbnailLoader = thumbnailLoader,
                                    enableThumbnails = enableThumbnails,
                                    onClick = { onOpenRecentRecord(rec) },
                                    onLocate = { onLocateRecord(rec) },
                                )
                            }
                        }
                    }
                } else {
                    // 2. Four independent compact micro-cards (Photos, Videos, Documents, Audio) with indexed counts
                    item(key = "quick_media_row") {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .qingzhouStaggerEntrance(entranceStarted, index = 1, coldStartFinished = coldStartFinished, scrollDirection = scrollDirection),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                QuickMediaType.entries.forEach { type ->
                                    val pressSource = remember { MutableInteractionSource() }
                                    val count = mediaCounts[type] ?: 0
                                    val isDarkCard = MaterialTheme.colorScheme.background.luminance() < 0.5f
                                    val cardAccent = categoryAccentColor(type, isDarkCard)
                                    val cardShape = RoundedCornerShape(22.dp)
                                    Surface(
                                        onClick = { onActiveCategorySheetChange(type) },
                                        interactionSource = pressSource,
                                        shape = cardShape,
                                        color = MaterialTheme.colorScheme.surfaceContainerLowest.copy(
                                            alpha = if (isDarkCard) 0.88f else 0.92f,
                                        ),
                                        border = BorderStroke(
                                            0.6.dp,
                                            cardAccent.copy(alpha = if (isDarkCard) 0.20f else 0.16f),
                                        ),
                                        modifier = Modifier
                                            .weight(1f)
                                            .qingzhouBouncePress(pressSource, pressedScale = 0.93f),
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .background(
                                                    Brush.verticalGradient(
                                                        colors = listOf(
                                                            cardAccent.copy(alpha = if (isDarkCard) 0.10f else 0.06f),
                                                            Color.Transparent,
                                                        ),
                                                    ),
                                                ),
                                        ) {
                                            Column(
                                                horizontalAlignment = Alignment.CenterHorizontally,
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(vertical = 12.dp, horizontal = 4.dp),
                                            ) {
                                                QuickMediaDuotoneIcon(
                                                    type = type,
                                                    modifier = Modifier.size(40.dp),
                                                )
                                                Spacer(Modifier.height(7.dp))
                                                Text(
                                                    text = type.label,
                                                    style = MaterialTheme.typography.labelMedium.copy(
                                                        fontWeight = FontWeight.SemiBold,
                                                    ),
                                                    color = MaterialTheme.colorScheme.onSurface,
                                                    maxLines = 1,
                                                )
                                                Spacer(Modifier.height(4.dp))
                                                Surface(
                                                    shape = CircleShape,
                                                    color = cardAccent.copy(alpha = if (isDarkCard) 0.14f else 0.09f),
                                                ) {
                                                    Text(
                                                        text = if (count > 0) "$count" else "浏览",
                                                        style = MaterialTheme.typography.labelSmall.copy(
                                                            fontSize = 10.sp,
                                                            fontWeight = FontWeight.Medium,
                                                            fontFeatureSettings = "tnum",
                                                        ),
                                                        color = cardAccent.copy(alpha = if (isDarkCard) 0.92f else 0.85f),
                                                        maxLines = 1,
                                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 1.dp),
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                            AnimatedVisibility(visible = prewarmStatus.isRunning) {
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                                    border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    val reduceMotion = LocalReduceMotion.current
                                    val dotAlpha = if (reduceMotion) {
                                        0.85f
                                    } else {
                                        val pulse = rememberInfiniteTransition(label = "prewarm_dot_pulse")
                                        val animated by pulse.animateFloat(
                                            initialValue = 0.30f,
                                            targetValue = 1.0f,
                                            animationSpec = infiniteRepeatable(
                                                animation = tween(720),
                                                repeatMode = RepeatMode.Reverse,
                                            ),
                                            label = "prewarm_dot_alpha",
                                        )
                                        animated
                                    }
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 14.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.Center,
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(6.dp)
                                                .graphicsLayer { alpha = dotAlpha }
                                                .clip(CircleShape)
                                                .background(MaterialTheme.colorScheme.primary),
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        val prewarmLabel = remember(prewarmStatus) {
                                            val srv = if (
                                                prewarmStatus.totalServers > 1 &&
                                                prewarmStatus.currentServerName.isNotBlank()
                                            ) {
                                                "${prewarmStatus.activeServerIndex}/" +
                                                    "${prewarmStatus.totalServers} · " +
                                                    "${prewarmStatus.currentServerName} · "
                                            } else {
                                                ""
                                            }
                                            if (prewarmStatus.warmedThumbs > 0) {
                                                "正在预热缩略图 (${prewarmStatus.warmedThumbs})…"
                                            } else {
                                                "正在预热媒体索引 ($srv${prewarmStatus.scannedDirs} 个目录)…"
                                            }
                                        }
                                        Text(
                                            text = prewarmLabel,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // 3. Favorite folders (list or 2-column grid)
                    if (favorites.isNotEmpty()) {
                        val collapsedLimit = if (favoritesGridMode) 4 else 3
                        val showExpandToggle = favorites.size > collapsedLimit
                        val visibleFavorites = if (favoritesExpanded || !showExpandToggle) {
                            favorites
                        } else {
                            favorites.take(collapsedLimit)
                        }
                        item(key = "home_fav_header") {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 4.dp)
                                    .qingzhouStaggerEntrance(entranceStarted, index = 2, coldStartFinished = coldStartFinished, scrollDirection = scrollDirection),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "常用目录",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                )
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    if (showExpandToggle) {
                                        Surface(
                                            onClick = { favoritesExpanded = !favoritesExpanded },
                                            shape = CircleShape,
                                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.10f),
                                            border = BorderStroke(0.55.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.24f)),
                                        ) {
                                            Text(
                                                text = if (favoritesExpanded) "收起" else "展开 (${favorites.size})",
                                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                                                color = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                                            )
                                        }
                                    }
                                    QingzhouMicroIconButton(
                                        onClick = {
                                            favoritesGridMode = !favoritesGridMode
                                            homeLayoutPrefs.edit().putBoolean("favorites_grid", favoritesGridMode).apply()
                                        },
                                        active = favoritesGridMode,
                                    ) {
                                        Icon(
                                            imageVector = if (favoritesGridMode) {
                                                Icons.AutoMirrored.Rounded.ViewList
                                            } else {
                                                Icons.Rounded.GridView
                                            },
                                            contentDescription = if (favoritesGridMode) "切换为列表视图" else "切换为方格视图",
                                            modifier = Modifier.size(16.dp),
                                        )
                                    }
                                }
                            }
                        }
                        if (favoritesGridMode && visibleFavorites.size > 1) {
                            val favRows = visibleFavorites.chunked(2)
                            items(favRows, key = { row -> "home_fav_grid_${row.joinToString("_") { it.id }}" }) { row ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .qingzhouStaggerEntrance(entranceStarted, index = 2, coldStartFinished = coldStartFinished, scrollDirection = scrollDirection),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    row.forEach { fav ->
                                        HomeFavoriteGridCard(
                                            favorite = fav,
                                            onClick = { onOpenFavorite(fav) },
                                            onRemove = { onRemoveFavorite(fav) },
                                            modifier = Modifier.weight(1f),
                                        )
                                    }
                                    if (row.size == 1) {
                                        Spacer(Modifier.weight(1f))
                                    }
                                }
                            }
                        } else {
                            items(visibleFavorites, key = { "home_fav_${it.id}" }) { fav ->
                                Box(modifier = Modifier.qingzhouStaggerEntrance(entranceStarted, index = 2, coldStartFinished = coldStartFinished, scrollDirection = scrollDirection)) {
                                    HomeFavoriteRow(
                                        favorite = fav,
                                        onClick = { onOpenFavorite(fav) },
                                        onRemove = { onRemoveFavorite(fav) },
                                    )
                                }
                            }
                        }
                    }

                    // 4. Recently visited files section (list or 2-column grid)
                    val recentGroupIndex = if (favorites.isNotEmpty()) 3 else 2
                    item(key = "home_recent_header") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 4.dp)
                                .qingzhouStaggerEntrance(entranceStarted, index = recentGroupIndex, coldStartFinished = coldStartFinished, scrollDirection = scrollDirection),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "最近",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                if (validRecentFiles.isNotEmpty() && recentVisible) {
                                    Surface(
                                        onClick = onClearRecentFiles,
                                        shape = CircleShape,
                                        color = MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = 0.82f),
                                        border = BorderStroke(0.55.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
                                    ) {
                                        Text(
                                            text = "清空",
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                                        )
                                    }
                                    QingzhouMicroIconButton(
                                        onClick = {
                                            recentGridMode = !recentGridMode
                                            homeLayoutPrefs.edit().putBoolean("recent_grid", recentGridMode).apply()
                                        },
                                        active = recentGridMode,
                                    ) {
                                        Icon(
                                            imageVector = if (recentGridMode) {
                                                Icons.AutoMirrored.Rounded.ViewList
                                            } else {
                                                Icons.Rounded.GridView
                                            },
                                            contentDescription = if (recentGridMode) "切换为列表视图" else "切换为方格视图",
                                            modifier = Modifier.size(16.dp),
                                        )
                                    }
                                }
                                QingzhouMicroIconButton(
                                    onClick = { recentVisible = !recentVisible },
                                    active = !recentVisible,
                                ) {
                                    Icon(
                                        imageVector = if (recentVisible) Icons.Rounded.Visibility else Icons.Rounded.VisibilityOff,
                                        contentDescription = if (recentVisible) "隐藏最近访问" else "显示最近访问",
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                            }
                        }
                    }

                    if (recentVisible) {
                        if (validRecentFiles.isEmpty()) {
                            item(key = "home_recent_empty") {
                                Surface(
                                    onClick = onGoToDevicesTab,
                                    shape = RoundedCornerShape(18.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                                    border = BorderStroke(0.6.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .qingzhouStaggerEntrance(entranceStarted, index = recentGroupIndex, coldStartFinished = coldStartFinished, scrollDirection = scrollDirection),
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 16.dp, vertical = 18.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Dns,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(22.dp),
                                        )
                                        Spacer(Modifier.width(12.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "暂无最近访问的文件",
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = MaterialTheme.colorScheme.onSurface,
                                            )
                                            Text(
                                                text = "前往「设备」浏览并打开文件后会显示在这里",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                    }
                                }
                            }
                        } else if (recentGridMode) {
                            val recentRows = validRecentFiles.take(6).chunked(2)
                            items(recentRows, key = { row -> "recent_grid_${row.joinToString("_") { it.id }}" }) { row ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .qingzhouStaggerEntrance(entranceStarted, index = recentGroupIndex, coldStartFinished = coldStartFinished, scrollDirection = scrollDirection),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    row.forEach { rec ->
                                        RecentFileGridCard(
                                            record = rec,
                                            server = serverMap[rec.serverId],
                                            thumbnailLoader = thumbnailLoader,
                                            enableThumbnails = enableThumbnails,
                                            onClick = { onOpenRecentRecord(rec) },
                                            onCaptureLaunchRect = onCaptureLaunchRect,
                                            onLocate = { onLocateRecord(rec) },
                                            modifier = Modifier.weight(1f),
                                        )
                                    }
                                    if (row.size == 1) {
                                        Spacer(Modifier.weight(1f))
                                    }
                                }
                            }
                        } else {
                            items(validRecentFiles.take(5), key = { "recent_file_${it.id}" }) { rec ->
                                Box(modifier = Modifier.qingzhouStaggerEntrance(entranceStarted, index = recentGroupIndex, coldStartFinished = coldStartFinished, scrollDirection = scrollDirection)) {
                                    RecentFileRowCard(
                                        record = rec,
                                        server = serverMap[rec.serverId],
                                        thumbnailLoader = thumbnailLoader,
                                        enableThumbnails = enableThumbnails,
                                        onClick = { onOpenRecentRecord(rec) },
                                        onCaptureLaunchRect = onCaptureLaunchRect,
                                        onLocate = { onLocateRecord(rec) },
                                    )
                                }
                            }
                        }
                    }

                    // 5. Memories section (horizontal photo & video showcase)
                    val memoriesGroupIndex = recentGroupIndex + 1
                    item(key = "home_memories_header") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 4.dp)
                                .qingzhouStaggerEntrance(entranceStarted, index = memoriesGroupIndex, coldStartFinished = coldStartFinished, scrollDirection = scrollDirection),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "回忆",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                            )
                            QingzhouMicroIconButton(
                                onClick = { memoriesVisible = !memoriesVisible },
                                active = !memoriesVisible,
                            ) {
                                Icon(
                                    imageVector = if (memoriesVisible) Icons.Rounded.Visibility else Icons.Rounded.VisibilityOff,
                                    contentDescription = if (memoriesVisible) "隐藏回忆" else "显示回忆",
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        }
                    }

                    if (memoriesVisible) {
                        item(key = "home_memories_content") {
                            Box(modifier = Modifier.qingzhouStaggerEntrance(entranceStarted, index = memoriesGroupIndex, coldStartFinished = coldStartFinished, scrollDirection = scrollDirection)) {
                            if (memories.isEmpty()) {
                                Surface(
                                    onClick = onGoToDevicesTab,
                                    shape = RoundedCornerShape(20.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                                    border = BorderStroke(0.6.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 18.dp, vertical = 22.dp),
                                    ) {
                                        Text(
                                            text = "精彩瞬间将在这里呈现",
                                            style = MaterialTheme.typography.titleSmall,
                                            color = MaterialTheme.colorScheme.onSurface,
                                        )
                                        Spacer(Modifier.height(4.dp))
                                        Text(
                                            text = "浏览设备中的照片或视频目录后，回忆卡片会自动生成",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            } else {
                                LazyRow(
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    items(memories, key = { "mem_${it.id}" }) { rec ->
                                        MemoryShowcaseCard(
                                            record = rec,
                                            server = serverMap[rec.serverId],
                                            thumbnailLoader = thumbnailLoader,
                                            enableThumbnails = enableThumbnails,
                                            onClick = { onOpenRecentRecord(rec) },
                                            onCaptureLaunchRect = onCaptureLaunchRect,
                                            onLocate = { onLocateRecord(rec) },
                                        )
                                    }
                                }
                            }
                            }
                        }
                        if (minTailSpacer > 0.dp) {
                            item(key = "home_collapse_tail_spacer") {
                                Spacer(Modifier.height(minTailSpacer))
                            }
                        }
                    }
                }
            }
            }
        }
    }
}

private data class HomeSearchResult(
    val servers: List<SmbServer>,
    val favorites: List<FavoriteFolder>,
    val files: List<RecentFileRecord>,
) {
    val isEmpty: Boolean get() = servers.isEmpty() && favorites.isEmpty() && files.isEmpty()
}

@Composable
private fun HomeSectionHeader(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
    )
}

@Composable
private fun HomeExpandedSearchBar(
    query: String,
    onQueryChange: (String) -> Unit,
    onClear: () -> Unit,
) {
    Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(0.6.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)),
        modifier = Modifier
            .fillMaxWidth()
            .height(46.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Rounded.Search,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp),
            )
            Spacer(Modifier.width(10.dp))
            Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                if (query.isEmpty()) {
                    Text(
                        text = "搜索文件、目录或设备",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
                    )
                }
                BasicTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(
                        color = MaterialTheme.colorScheme.onSurface,
                    ),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            if (query.isNotEmpty()) {
                QingzhouIconButton(onClick = onClear, modifier = Modifier.size(28.dp)) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "清空搜索",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(17.dp),
                    )
                }
            }
        }
    }
}
