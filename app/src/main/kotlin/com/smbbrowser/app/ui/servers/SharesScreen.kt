package com.smbbrowser.app.ui.servers

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import com.smbbrowser.app.ui.common.QingzhouIconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.smbbrowser.app.data.model.SmbServer
import com.smbbrowser.app.data.smb.SmbClientManager
import com.smbbrowser.app.data.smb.SmbShareEntry
import com.smbbrowser.app.ui.common.QingzhouDialog
import com.smbbrowser.app.ui.common.QingzhouGhostButton
import com.smbbrowser.app.ui.common.QingzhouPrimaryButton
import com.smbbrowser.app.ui.common.QingzhouTextField
import com.smbbrowser.app.ui.common.QingzhouTonalButton
import com.smbbrowser.app.ui.common.AiryCircleBackButton
import com.smbbrowser.app.ui.common.AiryTopActionPill
import com.smbbrowser.app.ui.common.CollapsingLargeTitleHeader
import com.smbbrowser.app.ui.common.FrostedTopBarScaffold
import com.smbbrowser.app.ui.common.collapsingTopBarTitle
import com.smbbrowser.app.ui.common.largeTitleCollapseProgress
import androidx.compose.ui.platform.LocalDensity
import com.smbbrowser.app.ui.common.QingzhouMotion
import com.smbbrowser.app.ui.common.ShimmerListSkeleton
import com.smbbrowser.app.ui.common.cascadeItem
import com.smbbrowser.app.ui.common.rememberCascadeProgress
import com.smbbrowser.app.ui.theme.FolderAccent
import com.smbbrowser.app.ui.theme.FolderAccentDark
import com.smbbrowser.app.ui.theme.LocalQingzhouGlass
import com.smbbrowser.app.ui.theme.qingzhouGlassSurface
import kotlinx.coroutines.delay
import com.smbbrowser.app.ui.common.QingzhouIcons

private val sharesMemoryCache = mutableMapOf<String, List<SmbShareEntry>>()
private val ShareCardShape = RoundedCornerShape(22.dp)
private val ShareBadgeShape = RoundedCornerShape(14.dp)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SharesScreen(
    server: SmbServer,
    smbClient: SmbClientManager,
    activeTransferCount: Int,
    onSelectShare: (String) -> Unit,
    onBack: () -> Unit,
    onOpenTransfers: () -> Unit,
    useExternalTopActionPill: Boolean = false,
) {
    var reloadKey by remember { mutableIntStateOf(0) }
    val cachedInitial = remember(server.id) { sharesMemoryCache[server.id] }
    var isLoading by remember(server.id) { mutableStateOf(cachedInitial == null) }
    var isRefreshing by remember { mutableStateOf(false) }
    var shares by remember(server.id) { mutableStateOf(cachedInitial ?: emptyList()) }
    var errorMessage by remember(server.id) { mutableStateOf<String?>(null) }
    var showManualDialog by remember { mutableStateOf(false) }

    BackHandler(onBack = onBack)

    LaunchedEffect(server.id, reloadKey) {
        val isSilentRevalidate = reloadKey == 0 && shares.isNotEmpty()
        if (isSilentRevalidate) {
            // Let the unified 420ms cascade entrance finish cleanly before silent background refresh
            delay(520L)
        } else if (shares.isEmpty()) {
            isLoading = true
        } else {
            isRefreshing = true
        }
        errorMessage = null
        val res = smbClient.listShares(server)
        res.onSuccess { list ->
            sharesMemoryCache[server.id] = list
            if (!isSilentRevalidate || list != shares) {
                shares = list
            }
            errorMessage = null
        }.onFailure { err ->
            if (!isSilentRevalidate) {
                errorMessage = err.localizedMessage ?: "无法获取共享列表"
            }
        }
        isLoading = false
        isRefreshing = false
    }

    val listState = rememberLazyListState()
    val collapseRangePx = with(LocalDensity.current) { 54.dp.toPx() }
    val collapseProvider = remember(listState, collapseRangePx) {
        { listState.largeTitleCollapseProgress(collapseRangePx) }
    }
    val hasLargeTitle = errorMessage == null && (isLoading || shares.isNotEmpty())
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
                    navigationIcon = {
                        AiryCircleBackButton(onClick = onBack)
                    },
                    title = {
                        Text(
                            text = server.name,
                            style = MaterialTheme.typography.titleLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .padding(start = 6.dp)
                                .then(
                                    if (hasLargeTitle) {
                                        Modifier.collapsingTopBarTitle(collapseProvider)
                                    } else {
                                        Modifier
                                    },
                                ),
                        )
                    },
                    actions = {
                        if (!useExternalTopActionPill) {
                        AiryTopActionPill {
                            QingzhouIconButton(onClick = onOpenTransfers, modifier = Modifier.size(38.dp)) {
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
            },
        ) { topContentPadding ->
            PullToRefreshBox(
                isRefreshing = isRefreshing,
                onRefresh = { reloadKey++ },
                modifier = Modifier.fillMaxSize(),
            ) {
                when {
                    isLoading -> {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(top = topContentPadding - 4.dp),
                        ) {
                            CollapsingLargeTitleHeader(
                                title = server.name,
                                collapseProgressProvider = { 0f },
                                modifier = Modifier.padding(horizontal = 18.dp),
                            )
                            ShimmerListSkeleton(itemCount = 5)
                        }
                    }
                    errorMessage != null -> {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(start = 32.dp, end = 32.dp, top = topContentPadding, bottom = 32.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Icon(
                            imageVector = QingzhouIcons.ErrorOutline,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(48.dp),
                        )
                        Spacer(Modifier.height(14.dp))
                        Text("无法获取共享列表", style = MaterialTheme.typography.titleLarge)
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = errorMessage!!,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                        Spacer(Modifier.height(20.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            QingzhouPrimaryButton(
                                text = "重试",
                                onClick = { reloadKey++ },
                                leadingIcon = QingzhouIcons.Refresh,
                            )
                            QingzhouTonalButton(
                                text = "手动输入共享名",
                                onClick = { showManualDialog = true },
                            )
                        }
                    }
                }
                shares.isEmpty() -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(32.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Icon(
                            imageVector = QingzhouIcons.FolderShared,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
                            modifier = Modifier.size(52.dp),
                        )
                        Spacer(Modifier.height(14.dp))
                        Text("未发现可见的共享文件夹", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "请在电脑上为文件夹开启共享，或手动输入隐藏共享名",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                        Spacer(Modifier.height(20.dp))
                        QingzhouTonalButton(
                            text = "手动输入共享名",
                            onClick = { showManualDialog = true },
                        )
                    }
                }
                else -> {
                    val revealKey = "${server.id}:$reloadKey"
                    val shareCascade = rememberCascadeProgress(
                        batchKey = revealKey,
                        durationMs = QingzhouMotion.LIST_CASCADE_DURATION_MS,
                    )
                    val g = LocalQingzhouGlass.current
                    val folderTint = if (g.isDark) FolderAccentDark else FolderAccent
                    val chevronTint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(
                            start = 16.dp,
                            end = 16.dp,
                            top = topContentPadding - 4.dp,
                            bottom = 32.dp,
                        ),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        item(key = "shares_large_title", contentType = 0) {
                            CollapsingLargeTitleHeader(
                                title = server.name,
                                collapseProgressProvider = collapseProvider,
                                modifier = Modifier.padding(horizontal = 2.dp),
                            )
                        }
                        item(key = "header", contentType = 0) {
                            Text(
                                text = "共享目录 (${shares.size})",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp),
                            )
                        }
                        itemsIndexed(
                            items = shares,
                            key = { _, it -> it.name },
                            contentType = { _, _ -> 1 },
                        ) { index, share ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .cascadeItem(
                                        progressProvider = shareCascade,
                                        index = index,
                                        staggerFraction = QingzhouMotion.LIST_STAGGER_FRACTION,
                                        windowFraction = QingzhouMotion.LIST_WINDOW_FRACTION,
                                        maxAnimatedIndex = 10,
                                        slideX = QingzhouMotion.LIST_SLIDE_X_PX,
                                    )
                                    .qingzhouGlassSurface(shape = ShareCardShape)
                                    .clickable { onSelectShare(share.name) }
                                    .padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(44.dp)
                                        .background(folderTint.copy(alpha = if (g.isDark) 0.14f else 0.11f), ShareBadgeShape)
                                        .border(0.7.dp, folderTint.copy(alpha = if (g.isDark) 0.26f else 0.16f), ShareBadgeShape),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = QingzhouIcons.FolderShared,
                                        contentDescription = null,
                                        tint = folderTint,
                                        modifier = Modifier.size(24.dp),
                                    )
                                }
                                Spacer(Modifier.width(14.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = share.name,
                                        style = MaterialTheme.typography.titleMedium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    if (share.remark.isNotBlank()) {
                                        Spacer(Modifier.height(2.dp))
                                        Text(
                                            text = share.remark,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                                Icon(
                                    imageVector = QingzhouIcons.ChevronRight,
                                    contentDescription = null,
                                    tint = chevronTint,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
    }

    if (showManualDialog) {
        var manualName by remember { mutableStateOf("") }
        QingzhouDialog(
            onDismissRequest = { showManualDialog = false },
            title = "手动输入共享名",
            icon = QingzhouIcons.FolderShared,
            actions = {
                QingzhouGhostButton(
                    text = "取消",
                    onClick = { showManualDialog = false },
                )
                QingzhouPrimaryButton(
                    text = "打开",
                    onClick = {
                        showManualDialog = false
                        onSelectShare(manualName.trim().trim('/', '\\'))
                    },
                    enabled = manualName.isNotBlank(),
                )
            },
        ) {
            QingzhouTextField(
                value = manualName,
                onValueChange = { manualName = it },
                label = "共享文件夹名称",
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}
