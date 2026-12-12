package com.smbbrowser.app.ui.media

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FolderZip
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material.icons.rounded.Unarchive
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.smbbrowser.app.data.archive.ArchiveCacheProgress
import com.smbbrowser.app.data.archive.ZipArchiveReader
import com.smbbrowser.app.data.archive.ZipDisplayNode
import com.smbbrowser.app.data.archive.ZipEntryMeta
import com.smbbrowser.app.data.archive.ZipExtractProgress
import com.smbbrowser.app.data.model.SmbFileItem
import com.smbbrowser.app.data.model.SmbServer
import com.smbbrowser.app.data.smb.SmbPathUtils
import com.smbbrowser.app.ui.common.AiryCircleBackButton
import com.smbbrowser.app.ui.common.AiryTopActionPill
import com.smbbrowser.app.ui.common.FileCategoryBadge
import com.smbbrowser.app.ui.common.QingzhouSnackbarHost
import com.smbbrowser.app.ui.common.QingzhouDropdownItem
import com.smbbrowser.app.ui.common.QingzhouDropdownMenu
import com.smbbrowser.app.ui.common.QingzhouGhostButton
import com.smbbrowser.app.ui.common.QingzhouPrimaryButton
import com.smbbrowser.app.ui.common.QingzhouProgressBar
import com.smbbrowser.app.ui.common.QingzhouTonalButton
import com.smbbrowser.app.ui.common.ShimmerListSkeleton
import com.smbbrowser.app.ui.common.qingzhouBouncePress
import com.smbbrowser.app.ui.common.QingzhouMotion
import com.smbbrowser.app.ui.common.cascadeItem
import com.smbbrowser.app.ui.common.rememberCascadeProgress
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ZipViewerScreen(
    server: SmbServer,
    item: SmbFileItem,
    zipReader: ZipArchiveReader,
    activeTransferCount: Int = 0,
    onOpenTransfers: () -> Unit = {},
    onDownloadArchive: () -> Unit,
    onOpenExternal: () -> Unit = {},
    onClose: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val listState = rememberLazyListState()

    var entries by remember { mutableStateOf<List<ZipEntryMeta>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }
    var cacheProgress by remember { mutableStateOf<ArchiveCacheProgress?>(null) }
    var loadJob by remember { mutableStateOf<Job?>(null) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var currentDir by remember { mutableStateOf("") }

    var extractJob by remember { mutableStateOf<Job?>(null) }
    var extractProgress by remember { mutableStateOf<ZipExtractProgress?>(null) }
    var extractingEntryPath by remember { mutableStateOf<String?>(null) }
    var moreMenuExpanded by remember { mutableStateOf(false) }

    val totalFilesCount = remember(entries) { entries.count { !it.isDirectory } }
    val totalUncompressedSize = remember(entries) {
        entries.asSequence().filter { !it.isDirectory }.sumOf { it.uncompressedSize }
    }
    val visibleNodes = remember(entries, currentDir) {
        ZipArchiveReader.buildDirectoryListing(entries, currentDir)
    }

    fun loadArchive() {
        loadJob?.cancel()
        isLoading = true
        cacheProgress = null
        errorMessage = null
        loadJob = scope.launch {
            zipReader.readEntries(
                server = server,
                item = item,
                onCacheProgress = { progress -> cacheProgress = progress },
            )
                .onSuccess { list ->
                    entries = list
                    cacheProgress = null
                    isLoading = false
                }
                .onFailure { err ->
                    cacheProgress = null
                    errorMessage = err.localizedMessage ?: "无法读取压缩包内容"
                    isLoading = false
                }
        }
    }

    LaunchedEffect(server.id, server.shareName, item.path) {
        loadArchive()
    }

    LaunchedEffect(currentDir) {
        listState.scrollToItem(0)
    }

    fun navigateUpOrClose() {
        if (currentDir.isNotEmpty()) {
            currentDir = currentDir.substringBeforeLast('/', "")
        } else {
            loadJob?.cancel()
            extractJob?.cancel()
            onClose()
        }
    }

    BackHandler {
        navigateUpOrClose()
    }

    val isExtractingAll = extractProgress != null

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { QingzhouSnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                navigationIcon = {
                    AiryCircleBackButton(onClick = { navigateUpOrClose() })
                },
                title = {
                    Column(modifier = Modifier.padding(start = 6.dp)) {
                        Text(
                            text = item.name,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            modifier = Modifier.basicMarquee(
                                iterations = Int.MAX_VALUE,
                                initialDelayMillis = 1500,
                            ),
                        )
                        val subtitle = when {
                            isLoading -> "正在读取目录索引..."
                            errorMessage != null -> "读取失败"
                            else -> "$totalFilesCount 个文件 · 原大小 ${SmbPathUtils.formatSize(totalUncompressedSize)}"
                        }
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                },
                actions = {
                    AiryTopActionPill {
                        IconButton(
                            enabled = !isLoading && errorMessage == null && totalFilesCount > 0 && !isExtractingAll,
                            onClick = {
                                extractJob?.cancel()
                                extractJob = scope.launch {
                                    extractProgress = ZipExtractProgress(0, totalFilesCount, "")
                                    try {
                                        val res = zipReader.extractAll(
                                            server = server,
                                            archiveItem = item,
                                            entries = entries,
                                        ) { p ->
                                            extractProgress = p
                                        }
                                        res.onSuccess { r ->
                                            val suffix = if (r.skippedEncryptedCount > 0) {
                                                "（跳过 ${r.skippedEncryptedCount} 个加密/不支持项）"
                                            } else {
                                                ""
                                            }
                                            snackbarHostState.showSnackbar(
                                                message = "已解压 ${r.extractedCount} 个文件到 ${r.destinationLabel}$suffix",
                                                duration = SnackbarDuration.Long,
                                            )
                                        }.onFailure { err ->
                                            val msg = if (err is kotlinx.coroutines.CancellationException) {
                                                "已取消解压"
                                            } else {
                                                err.localizedMessage ?: "解压失败"
                                            }
                                            snackbarHostState.showSnackbar(
                                                message = msg,
                                                duration = SnackbarDuration.Short,
                                            )
                                        }
                                    } catch (_: kotlinx.coroutines.CancellationException) {
                                        // Cancelled from transfer panel or inline cancel button
                                    } finally {
                                        extractProgress = null
                                    }
                                }
                            },
                            modifier = Modifier.size(36.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Unarchive,
                                contentDescription = "全部解压到下载目录",
                                tint = if (!isLoading && errorMessage == null && totalFilesCount > 0 && !isExtractingAll) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
                                },
                                modifier = Modifier.size(20.dp),
                            )
                        }
                        Box {
                            IconButton(
                                onClick = { moreMenuExpanded = true },
                                modifier = Modifier.size(36.dp),
                            ) {
                                BadgedBox(
                                    badge = {
                                        if (activeTransferCount > 0) {
                                            Badge { Text(activeTransferCount.toString()) }
                                        }
                                    },
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.MoreVert,
                                        contentDescription = "更多操作",
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                            }
                            QingzhouDropdownMenu(
                                expanded = moreMenuExpanded,
                                onDismissRequest = { moreMenuExpanded = false },
                            ) {
                                QingzhouDropdownItem(
                                    text = "下载原压缩包",
                                    leadingIcon = Icons.Rounded.Download,
                                    onClick = {
                                        moreMenuExpanded = false
                                        onDownloadArchive()
                                    },
                                )
                                val suffix = if (activeTransferCount > 0) " ($activeTransferCount)" else ""
                                QingzhouDropdownItem(
                                    text = "传输面板$suffix",
                                    leadingIcon = Icons.Rounded.SwapVert,
                                    onClick = {
                                        moreMenuExpanded = false
                                        onOpenTransfers()
                                    },
                                )
                                QingzhouDropdownItem(
                                    text = "用其他应用打开",
                                    leadingIcon = Icons.AutoMirrored.Rounded.OpenInNew,
                                    onClick = {
                                        moreMenuExpanded = false
                                        onOpenExternal()
                                    },
                                )
                            }
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                ),
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            ZipBreadcrumbBar(
                archiveName = item.name.substringBeforeLast('.', item.name),
                currentDir = currentDir,
                onNavigate = { currentDir = it },
            )

            extractProgress?.let { p ->
                val pct = (p.fraction * 100f).toInt().coerceIn(0, 100)
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 6.dp),
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                ) {
                    Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Text(
                                        text = "正在解压 (${p.completedFiles}/${p.totalFiles}) · $pct%",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    if (p.speedBytesPerSec > 0L) {
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.8f),
                                        ) {
                                            Text(
                                                text = SmbPathUtils.formatSpeed(p.speedBytesPerSec),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                            )
                                        }
                                    }
                                }
                                val subLine = buildString {
                                    if (p.totalBytes > 0L) {
                                        append(SmbPathUtils.formatSize(p.bytesProcessed))
                                        append(" / ")
                                        append(SmbPathUtils.formatSize(p.totalBytes))
                                    }
                                    if (p.currentFileName.isNotBlank()) {
                                        if (isNotEmpty()) append(" · ")
                                        append(p.currentFileName)
                                    }
                                }
                                if (subLine.isNotEmpty()) {
                                    Text(
                                        text = subLine,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                            QingzhouGhostButton(
                                text = "取消",
                                onClick = {
                                    extractJob?.cancel()
                                    extractProgress = null
                                },
                                leadingIcon = Icons.Rounded.Close,
                                contentColor = MaterialTheme.colorScheme.primary,
                                height = 34.dp,
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        QingzhouProgressBar(
                            progress = p.fraction,
                            height = 7.dp,
                            trackColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f),
                        )
                    }
                }
            }

            when {
                isLoading -> {
                    val cp = cacheProgress
                    if (cp != null && cp.totalBytes > 0L) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(28.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Surface(
                                shape = RoundedCornerShape(22.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                tonalElevation = 1.dp,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(
                                    modifier = Modifier.padding(20.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                ) {
                                    Text(
                                        text = "正在缓冲流式压缩包",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                    Spacer(Modifier.height(6.dp))
                                    val speedLabel = if (cp.speedBytesPerSec > 0L) {
                                        " · ${SmbPathUtils.formatSize(cp.speedBytesPerSec)}/s"
                                    } else {
                                        ""
                                    }
                                    Text(
                                        text = "${SmbPathUtils.formatSize(cp.downloadedBytes)} / ${SmbPathUtils.formatSize(cp.totalBytes)}$speedLabel",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    Spacer(Modifier.height(12.dp))
                                    QingzhouProgressBar(
                                        progress = cp.fraction,
                                        height = 7.dp,
                                        trackColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f),
                                    )
                                    Spacer(Modifier.height(10.dp))
                                    Text(
                                        text = "该格式需顺序解压目录表，缓冲完成后再次打开将直接秒开",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    Spacer(Modifier.height(12.dp))
                                    QingzhouTonalButton(
                                        text = "取消",
                                        onClick = {
                                            loadJob?.cancel()
                                            onClose()
                                        },
                                    )
                                }
                            }
                        }
                    } else {
                        ShimmerListSkeleton(itemCount = 6)
                    }
                }
                errorMessage != null -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(32.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.6f),
                                modifier = Modifier.size(64.dp),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        Icons.Rounded.ErrorOutline,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.size(30.dp),
                                    )
                                }
                            }
                            Spacer(Modifier.height(14.dp))
                            Text(
                                text = errorMessage ?: "无法读取压缩包",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Spacer(Modifier.height(16.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                QingzhouPrimaryButton(
                                    text = "重试",
                                    onClick = { loadArchive() },
                                )
                                QingzhouTonalButton(
                                    text = "外部打开",
                                    onClick = onOpenExternal,
                                    leadingIcon = Icons.AutoMirrored.Rounded.OpenInNew,
                                )
                            }
                        }
                    }
                }
                visibleNodes.isEmpty() -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(32.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                Icons.Rounded.Archive,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                                modifier = Modifier.size(48.dp),
                            )
                            Spacer(Modifier.height(10.dp))
                            Text(
                                text = "此目录为空",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
                else -> {
                    val revealKey = "$currentDir|${visibleNodes.size}"
                    val zipCascade = rememberCascadeProgress(
                        batchKey = revealKey,
                        durationMs = QingzhouMotion.LIST_CASCADE_DURATION_MS,
                    )
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(
                            start = 14.dp,
                            end = 14.dp,
                            top = 8.dp,
                            bottom = 32.dp,
                        ),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        itemsIndexed(
                            items = visibleNodes,
                            key = { _, it -> "${it.isDirectory}:${it.path}" },
                            contentType = { _, it -> if (it.isDirectory) 0 else 1 },
                        ) { index, node ->
                            val isThisExtracting = extractingEntryPath == node.path
                            ZipNodeRow(
                                node = node,
                                isExtracting = isThisExtracting,
                                canExtract = !isExtractingAll && extractingEntryPath == null,
                                modifier = Modifier.cascadeItem(
                                    progressProvider = zipCascade,
                                    index = index,
                                    staggerFraction = QingzhouMotion.LIST_STAGGER_FRACTION,
                                    windowFraction = QingzhouMotion.LIST_WINDOW_FRACTION,
                                    maxAnimatedIndex = 10,
                                    slideX = QingzhouMotion.LIST_SLIDE_X_PX,
                                ),
                                onClick = {
                                    if (node.isDirectory) {
                                        currentDir = node.path
                                    } else {
                                        val entry = node.entry ?: return@ZipNodeRow
                                        if (isExtractingAll || extractingEntryPath != null) return@ZipNodeRow
                                        extractingEntryPath = node.path
                                        scope.launch {
                                            try {
                                                val res = zipReader.extractSingleEntry(server, item, entry)
                                                res.onSuccess { r ->
                                                    snackbarHostState.showSnackbar(
                                                        message = "已提取“${entry.name}”到 ${r.destinationLabel}",
                                                        duration = SnackbarDuration.Short,
                                                    )
                                                }.onFailure { err ->
                                                    val msg = if (err is kotlinx.coroutines.CancellationException) {
                                                        "已取消提取"
                                                    } else {
                                                        err.localizedMessage ?: "提取失败"
                                                    }
                                                    snackbarHostState.showSnackbar(
                                                        message = msg,
                                                        duration = SnackbarDuration.Short,
                                                    )
                                                }
                                            } catch (_: kotlinx.coroutines.CancellationException) {
                                                // Cancelled from transfer panel
                                            } finally {
                                                if (extractingEntryPath == node.path) {
                                                    extractingEntryPath = null
                                                }
                                            }
                                        }
                                    }
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ZipBreadcrumbBar(
    archiveName: String,
    currentDir: String,
    onNavigate: (String) -> Unit,
) {
    val scrollState = rememberScrollState()
    val segments = remember(currentDir) {
        if (currentDir.isBlank()) emptyList() else currentDir.split('/').filter { it.isNotBlank() }
    }
    LaunchedEffect(currentDir) {
        scrollState.animateScrollTo(scrollState.maxValue)
    }
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 6.dp),
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(0.6.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(scrollState)
                .padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            val isRoot = segments.isEmpty()
            Surface(
                shape = CircleShape,
                color = if (isRoot) {
                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                } else {
                    MaterialTheme.colorScheme.surface.copy(alpha = 0f)
                },
                modifier = Modifier
                    .clip(CircleShape)
                    .clickable { onNavigate("") },
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.FolderZip,
                        contentDescription = null,
                        tint = if (isRoot) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(14.dp),
                    )
                    Text(
                        text = archiveName,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (isRoot) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (isRoot) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                    )
                }
            }

            var acc = ""
            segments.forEachIndexed { idx, seg ->
                acc = if (acc.isEmpty()) seg else "$acc/$seg"
                val target = acc
                val isLast = idx == segments.lastIndex
                Icon(
                    imageVector = Icons.Rounded.ChevronRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                    modifier = Modifier.size(16.dp),
                )
                Surface(
                    shape = CircleShape,
                    color = if (isLast) {
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                    } else {
                        MaterialTheme.colorScheme.surface.copy(alpha = 0f)
                    },
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable { onNavigate(target) },
                ) {
                    Text(
                        text = seg,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (isLast) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (isLast) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun ZipNodeRow(
    node: ZipDisplayNode,
    isExtracting: Boolean,
    canExtract: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .qingzhouBouncePress(interactionSource = interactionSource, pressedScale = 0.975f),
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(
            width = 0.6.dp,
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
        ),
        shadowElevation = 0.dp,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(
                    interactionSource = interactionSource,
                    indication = androidx.compose.foundation.LocalIndication.current,
                    enabled = node.isDirectory || canExtract,
                    onClick = onClick,
                )
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (node.isDirectory) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Folder,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(24.dp),
                    )
                }
            } else {
                val entry = node.entry
                FileCategoryBadge(
                    category = entry?.category ?: com.smbbrowser.app.data.model.FileCategory.OTHER,
                    fileName = node.name,
                    containerSize = 44.dp,
                )
            }

            Spacer(Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = node.name,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(2.dp))
                val metaText = if (node.isDirectory) {
                    "${node.childCount} 项"
                } else {
                    val entry = node.entry
                    if (entry == null) {
                        ""
                    } else if (entry.isEncrypted) {
                        "${SmbPathUtils.formatSize(entry.uncompressedSize)} · 已加密"
                    } else {
                        SmbPathUtils.formatSize(entry.uncompressedSize)
                    }
                }
                Text(
                    text = metaText,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            if (node.isDirectory) {
                Icon(
                    imageVector = Icons.Rounded.ChevronRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                    modifier = Modifier.size(20.dp),
                )
            } else if (isExtracting) {
                CircularProgressIndicator(
                    modifier = Modifier.size(20.dp),
                    strokeWidth = 2.dp,
                )
            } else if (node.entry?.isEncrypted == true) {
                Icon(
                    imageVector = Icons.Rounded.Lock,
                    contentDescription = "已加密",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                    modifier = Modifier.size(18.dp),
                )
            } else {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                    modifier = Modifier.size(34.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Download,
                            contentDescription = "提取到本地下载目录",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        }
    }
}
