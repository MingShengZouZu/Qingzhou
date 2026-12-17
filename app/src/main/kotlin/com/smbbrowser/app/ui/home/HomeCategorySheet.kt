package com.smbbrowser.app.ui.home

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import com.smbbrowser.app.ui.common.QingzhouIconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.smbbrowser.app.data.media.ThumbnailLoader
import com.smbbrowser.app.data.model.FileCategory
import com.smbbrowser.app.data.model.SmbServer
import com.smbbrowser.app.data.storage.RecentFileRecord
import com.smbbrowser.app.ui.common.FileCategoryBadge
import com.smbbrowser.app.ui.common.QingzhouDropdownItem
import com.smbbrowser.app.ui.common.QingzhouDropdownMenu
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

internal data class CategoryFilterOption(
    val id: String,
    val label: String,
    val predicate: (RecentFileRecord) -> Boolean,
)

internal fun categoryAccentColor(type: QuickMediaType, isDark: Boolean): Color = when (type) {
    QuickMediaType.PHOTOS -> if (isDark) Color(0xFF34D399) else Color(0xFF059669)
    QuickMediaType.VIDEOS -> if (isDark) Color(0xFFFB7185) else Color(0xFFE11D48)
    QuickMediaType.DOCUMENTS -> if (isDark) Color(0xFF60A5FA) else Color(0xFF2563EB)
    QuickMediaType.AUDIO -> if (isDark) Color(0xFFA78BFA) else Color(0xFF7C3AED)
}

internal fun buildCategoryFilterOptions(type: QuickMediaType): List<CategoryFilterOption> {
    fun extOf(rec: RecentFileRecord): String =
        rec.name.substringAfterLast('.', "").lowercase()

    return when (type) {
        QuickMediaType.PHOTOS -> {
            val jpg = setOf("jpg", "jpeg")
            val png = setOf("png")
            val webp = setOf("webp")
            val gif = setOf("gif")
            val heif = setOf("heic", "heif", "avif")
            val raw = setOf("dng", "raw", "cr2", "cr3", "nef", "arw", "orf", "rw2")
            val bmpSvg = setOf("bmp", "svg", "ico", "tif", "tiff")
            val known = jpg + png + webp + gif + heif + raw + bmpSvg
            listOf(
                CategoryFilterOption("ALL", "全部") { true },
                CategoryFilterOption("JPG", "JPG") { extOf(it) in jpg },
                CategoryFilterOption("PNG", "PNG") { extOf(it) in png },
                CategoryFilterOption("WEBP", "WebP") { extOf(it) in webp },
                CategoryFilterOption("GIF", "GIF 动图") { extOf(it) in gif },
                CategoryFilterOption("HEIF", "HEIC / AVIF") { extOf(it) in heif },
                CategoryFilterOption("RAW", "RAW 原片") { extOf(it) in raw },
                CategoryFilterOption("VECTOR", "BMP / 矢量") { extOf(it) in bmpSvg },
                CategoryFilterOption("OTHER", "其他图片") { extOf(it) !in known },
            )
        }
        QuickMediaType.VIDEOS -> {
            val mp4 = setOf("mp4", "m4v")
            val mkv = setOf("mkv")
            val mov = setOf("mov")
            val webm = setOf("webm")
            val avi = setOf("avi", "wmv", "asf")
            val stream = setOf("flv", "ts", "m2ts", "mts", "rmvb", "rm", "3gp")
            val known = mp4 + mkv + mov + webm + avi + stream
            listOf(
                CategoryFilterOption("ALL", "全部") { true },
                CategoryFilterOption("MP4", "MP4") { extOf(it) in mp4 },
                CategoryFilterOption("MKV", "MKV") { extOf(it) in mkv },
                CategoryFilterOption("MOV", "MOV") { extOf(it) in mov },
                CategoryFilterOption("WEBM", "WebM") { extOf(it) in webm },
                CategoryFilterOption("AVI", "AVI / WMV") { extOf(it) in avi },
                CategoryFilterOption("STREAM", "FLV / TS") { extOf(it) in stream },
                CategoryFilterOption("OTHER", "其他视频") { extOf(it) !in known },
            )
        }
        QuickMediaType.DOCUMENTS -> {
            val pdf = setOf("pdf")
            val word = setOf("doc", "docx", "rtf", "odt")
            val excel = setOf("xls", "xlsx", "csv", "tsv", "ods")
            val ppt = setOf("ppt", "pptx", "odp", "key")
            val md = setOf("md", "markdown")
            val txt = setOf("txt", "log", "lrc", "srt", "ass", "vtt")
            val code = setOf(
                "kt", "java", "py", "js", "ts", "tsx", "jsx", "c", "cpp", "h", "hpp",
                "go", "rs", "swift", "json", "xml", "yaml", "yml", "toml", "ini",
                "properties", "gradle", "sh", "bat", "ps1", "html", "css", "sql",
            )
            val known = pdf + word + excel + ppt + md + txt + code
            listOf(
                CategoryFilterOption("ALL", "全部") { true },
                CategoryFilterOption("PDF", "PDF") { extOf(it) in pdf },
                CategoryFilterOption("WORD", "Word") { extOf(it) in word },
                CategoryFilterOption("EXCEL", "表格 / CSV") { extOf(it) in excel },
                CategoryFilterOption("PPT", "PPT 演示") { extOf(it) in ppt },
                CategoryFilterOption("MD", "Markdown") { extOf(it) in md },
                CategoryFilterOption("TXT", "纯文本 / 字幕") { extOf(it) in txt },
                CategoryFilterOption("CODE", "代码 / 配置") { extOf(it) in code },
                CategoryFilterOption("OTHER", "电子书 / 其他") { extOf(it) !in known },
            )
        }
        QuickMediaType.AUDIO -> {
            val flac = setOf("flac")
            val wav = setOf("wav", "aiff", "aif")
            val hifi = setOf("ape", "alac", "dsf", "dff", "wv")
            val mp3 = setOf("mp3")
            val aac = setOf("aac", "m4a")
            val ogg = setOf("ogg", "opus", "oga")
            val known = flac + wav + hifi + mp3 + aac + ogg
            listOf(
                CategoryFilterOption("ALL", "全部") { true },
                CategoryFilterOption("FLAC", "FLAC 无损") { extOf(it) in flac },
                CategoryFilterOption("WAV", "WAV / AIFF") { extOf(it) in wav },
                CategoryFilterOption("HIFI", "APE / DSD") { extOf(it) in hifi },
                CategoryFilterOption("MP3", "MP3") { extOf(it) in mp3 },
                CategoryFilterOption("AAC", "AAC / M4A") { extOf(it) in aac },
                CategoryFilterOption("OGG", "OGG / OPUS") { extOf(it) in ogg },
                CategoryFilterOption("OTHER", "其他音频") { extOf(it) !in known },
            )
        }
    }
}

@Composable
fun CategoryMediaSheet(
    type: QuickMediaType,
    records: List<RecentFileRecord>,
    serverMap: Map<String, SmbServer>,
    thumbnailLoader: ThumbnailLoader,
    enableThumbnails: Boolean,
    initialScroll: Pair<Int, Int>,
    onScrollChange: (Int, Int) -> Unit,
    onOpenRecord: (RecentFileRecord) -> Unit,
    onCaptureLaunchRect: (Float, Float, Float, Float) -> Unit = { _, _, _, _ -> },
    onLocateRecord: (RecentFileRecord) -> Unit,
    onGoToDevices: () -> Unit,
    onDismiss: () -> Unit,
    isTopMost: Boolean = true,
    sheetModifier: Modifier = Modifier,
    modifier: Modifier = Modifier,
) {
    BackHandler(enabled = isTopMost, onBack = onDismiss)
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val accent = categoryAccentColor(type, isDark)
    val scope = rememberCoroutineScope()
    val dismissThresholdPx = with(LocalDensity.current) { 96.dp.toPx() }
    var searchQuery by remember(type) { mutableStateOf("") }
    var selectedFilterId by remember(type) { mutableStateOf("ALL") }
    val dragOffsetY = remember { Animatable(0f) }
    LaunchedEffect(type) { dragOffsetY.snapTo(0f) }

    val availableFilters = remember(type, records) {
        val allOptions = buildCategoryFilterOptions(type)
        allOptions.filter { opt -> opt.id == "ALL" || records.any(opt.predicate) }
    }
    val activeFilter = availableFilters.firstOrNull { it.id == selectedFilterId } ?: availableFilters.first()

    val displayedRecords = remember(records, searchQuery, activeFilter) {
        val q = searchQuery.trim().lowercase()
        records.filter { rec ->
            activeFilter.predicate(rec) && (
                q.isEmpty() ||
                    rec.name.lowercase().contains(q) ||
                    rec.path.lowercase().contains(q) ||
                    rec.serverName.lowercase().contains(q)
                )
        }
    }
    val isFiltering = searchQuery.isNotBlank() || activeFilter.id != "ALL"

    val sheetDragModifier = Modifier.pointerInput(onDismiss, dismissThresholdPx) {
        detectVerticalDragGestures(
            onDragEnd = {
                if (dragOffsetY.value >= dismissThresholdPx) {
                    // Do NOT snap back to 0 — let AnimatedVisibility exit smoothly from current finger position
                    onDismiss()
                } else {
                    scope.launch {
                        dragOffsetY.animateTo(
                            targetValue = 0f,
                            animationSpec = spring(dampingRatio = 0.82f, stiffness = 420f),
                        )
                    }
                }
            },
            onDragCancel = {
                scope.launch {
                    dragOffsetY.animateTo(
                        targetValue = 0f,
                        animationSpec = spring(dampingRatio = 0.82f, stiffness = 420f),
                    )
                }
            },
            onVerticalDrag = { _, dragAmount ->
                scope.launch {
                    dragOffsetY.snapTo((dragOffsetY.value + dragAmount).coerceAtLeast(0f))
                }
            },
        )
    }

    // In-window Qingzhou bottom sheet: full-screen scrim fades cleanly in place (never slides),
    // while sheetModifier drives pure vertical slide on the card itself (zero RenderNode elevation jump).
    Box(modifier = modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.42f))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss,
                ),
        )
        Surface(
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
            color = MaterialTheme.colorScheme.background,
            border = BorderStroke(
                width = 0.7.dp,
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = if (isDark) 0.42f else 0.65f),
            ),
            shadowElevation = 0.dp,
            modifier = sheetModifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .graphicsLayer { translationY = dragOffsetY.value.coerceAtLeast(0f) }
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {},
                ),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding(),
            ) {
                // Generous top drag zone (handle + title header) so swipe-down-to-dismiss feels effortless
                Column(modifier = Modifier.fillMaxWidth().then(sheetDragModifier)) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 12.dp, bottom = 6.dp),
                    contentAlignment = Alignment.Center,
                ) {
                Box(
                    modifier = Modifier
                        .width(36.dp)
                        .height(4.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
                )
            }
            // Airy header matching Qingzhou's rounded-pill language
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    QuickMediaDuotoneIcon(type = type, modifier = Modifier.size(38.dp))
                    Column {
                        Text(
                            text = type.label,
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = if (isFiltering) {
                                "筛选 ${displayedRecords.size} / ${records.size} 项 · 长按可定位目录"
                            } else {
                                "共 ${records.size} 项 · 长按可定位目录"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Surface(
                    onClick = onGoToDevices,
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                    border = BorderStroke(0.6.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Dns,
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(15.dp),
                        )
                        Text(
                            text = "去设备",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }
                }

            if (records.isNotEmpty()) {
                // Compact pill search bar
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                    border = BorderStroke(
                        width = if (searchQuery.isNotEmpty()) 0.9.dp else 0.6.dp,
                        color = if (searchQuery.isNotEmpty()) {
                            accent.copy(alpha = 0.45f)
                        } else {
                            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)
                        },
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp)
                        .height(40.dp),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = null,
                            tint = if (searchQuery.isNotEmpty()) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                            if (searchQuery.isEmpty()) {
                                Text(
                                    text = "在${type.label}中快筛文件名或路径",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
                                )
                            }
                            BasicTextField(
                                value = searchQuery,
                                onValueChange = { searchQuery = it },
                                singleLine = true,
                                textStyle = MaterialTheme.typography.bodySmall.copy(
                                    color = MaterialTheme.colorScheme.onSurface,
                                ),
                                cursorBrush = SolidColor(accent),
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                        if (searchQuery.isNotEmpty()) {
                            QingzhouIconButton(
                                onClick = { searchQuery = "" },
                                modifier = Modifier.size(26.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "清空",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(15.dp),
                                )
                            }
                        }
                    }
                }

                // Quick-filter chips (only shown when > 1 bucket exists)
                if (availableFilters.size > 1) {
                    LazyRow(
                        modifier = Modifier.fillMaxWidth(),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(availableFilters, key = { it.id }) { option ->
                            val selected = option.id == activeFilter.id
                            val count = remember(records, option) {
                                if (option.id == "ALL") records.size else records.count(option.predicate)
                            }
                            Surface(
                                onClick = { selectedFilterId = option.id },
                                shape = CircleShape,
                                modifier = Modifier.testTag("category_filter_${option.id}"),
                                color = if (selected) {
                                    accent.copy(alpha = if (isDark) 0.20f else 0.12f)
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainerLowest
                                },
                                border = BorderStroke(
                                    width = if (selected) 0.8.dp else 0.6.dp,
                                    color = if (selected) {
                                        accent.copy(alpha = if (isDark) 0.42f else 0.30f)
                                    } else {
                                        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.60f)
                                    },
                                ),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                ) {
                                    Text(
                                        text = option.label,
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                        ),
                                        color = if (selected) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    Text(
                                        text = "$count",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (selected) {
                                            accent.copy(alpha = 0.82f)
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f)
                                        },
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (records.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                    border = BorderStroke(0.6.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 20.dp),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 32.dp, horizontal = 20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        QuickMediaDuotoneIcon(type = type, modifier = Modifier.size(48.dp))
                        Spacer(Modifier.height(12.dp))
                        Text(
                            text = "暂无已索引的${type.label}文件",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "前往「设备」浏览对应文件夹后，这里会自动聚合展示",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            } else if (displayedRecords.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 44.dp, horizontal = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = "没有匹配的${type.label}",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(10.dp))
                    Surface(
                        onClick = {
                            searchQuery = ""
                            selectedFilterId = "ALL"
                        },
                        shape = CircleShape,
                        color = accent.copy(alpha = if (isDark) 0.18f else 0.11f),
                    ) {
                        Text(
                            text = "清除筛选条件",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                            color = accent,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                        )
                    }
                }
            } else if (type == QuickMediaType.PHOTOS || type == QuickMediaType.VIDEOS) {
                val gridState = rememberLazyGridState(
                    initialFirstVisibleItemIndex = initialScroll.first,
                    initialFirstVisibleItemScrollOffset = initialScroll.second,
                )
                LaunchedEffect(gridState, isFiltering) {
                    if (!isFiltering) {
                        snapshotFlow { gridState.firstVisibleItemIndex to gridState.firstVisibleItemScrollOffset }
                            .collect { (index, offset) -> onScrollChange(index, offset) }
                    }
                }
                LazyVerticalGrid(
                    state = gridState,
                    columns = GridCells.Fixed(3),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 240.dp, max = 510.dp),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    gridItems(displayedRecords, key = { "cat_grid_${it.id}" }) { rec ->
                        CategoryMediaGridTile(
                            record = rec,
                            server = serverMap[rec.serverId],
                            thumbnailLoader = thumbnailLoader,
                            enableThumbnails = enableThumbnails,
                            onClick = { onOpenRecord(rec) },
                            onCaptureLaunchRect = onCaptureLaunchRect,
                            onLocate = { onLocateRecord(rec) },
                        )
                    }
                }
            } else {
                val listState = rememberLazyListState(
                    initialFirstVisibleItemIndex = initialScroll.first,
                    initialFirstVisibleItemScrollOffset = initialScroll.second,
                )
                LaunchedEffect(listState, isFiltering) {
                    if (!isFiltering) {
                        snapshotFlow { listState.firstVisibleItemIndex to listState.firstVisibleItemScrollOffset }
                            .collect { (index, offset) -> onScrollChange(index, offset) }
                    }
                }
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 240.dp, max = 510.dp),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(displayedRecords, key = { "cat_${it.id}" }) { rec ->
                        RecentFileRowCard(
                            record = rec,
                            server = serverMap[rec.serverId],
                            thumbnailLoader = thumbnailLoader,
                            enableThumbnails = enableThumbnails,
                            onClick = { onOpenRecord(rec) },
                            onCaptureLaunchRect = onCaptureLaunchRect,
                            onLocate = { onLocateRecord(rec) },
                        )
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
        }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun CategoryMediaGridTile(
    record: RecentFileRecord,
    server: SmbServer?,
    thumbnailLoader: ThumbnailLoader,
    enableThumbnails: Boolean,
    onClick: () -> Unit,
    onCaptureLaunchRect: (Float, Float, Float, Float) -> Unit = { _, _, _, _ -> },
    onLocate: () -> Unit,
) {
    val fileItem = remember(record) { record.toSmbFileItem() }
    val shareServer = remember(server, record.shareName) {
        server?.copy(shareName = record.shareName)
    }
    val needsThumb = enableThumbnails && shareServer != null
    var thumb by remember(record.id, needsThumb) {
        mutableStateOf<ImageBitmap?>(
            if (needsThumb) thumbnailLoader.getFromMemory(shareServer, fileItem) else null,
        )
    }
    if (needsThumb && thumb == null) {
        LaunchedEffect(record.id) {
            delay(80L)
            thumb = thumbnailLoader.loadThumbnail(shareServer, fileItem)
        }
    }

    val tileShape = RoundedCornerShape(16.dp)
    var menuExpanded by remember { mutableStateOf(false) }
    val interaction = remember { MutableInteractionSource() }
    val rootView = LocalView.current.rootView
    val coordsRef = remember { arrayOfNulls<LayoutCoordinates>(1) }
    Box(modifier = Modifier.fillMaxWidth()) {
        Surface(
            shape = tileShape,
            color = MaterialTheme.colorScheme.surfaceContainerLowest,
            border = BorderStroke(0.6.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(tileShape)
                .onGloballyPositioned { coordsRef[0] = it }
                .combinedClickable(
                    interactionSource = interaction,
                    indication = LocalIndication.current,
                    onClick = {
                        coordsRef[0]?.takeIf { it.isAttached }?.let { c ->
                            val w = rootView.width.toFloat().coerceAtLeast(1f)
                            val h = rootView.height.toFloat().coerceAtLeast(1f)
                            val b = c.boundsInRoot()
                            onCaptureLaunchRect(b.left / w, b.top / h, b.right / w, b.bottom / h)
                        }
                        onClick()
                    },
                    onLongClick = { menuExpanded = true },
                ),
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
            val bmp = thumb
            if (bmp != null) {
                Image(
                    bitmap = bmp,
                    contentDescription = record.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    FileCategoryBadge(
                        category = fileItem.category,
                        fileName = record.name,
                        containerSize = 44.dp,
                        iconSize = 22.dp,
                        cornerRadius = 13.dp,
                    )
                }
            }

            if (fileItem.category == FileCategory.VIDEO) {
                Surface(
                    shape = CircleShape,
                    color = Color.Black.copy(alpha = 0.48f),
                    border = BorderStroke(0.6.dp, Color.White.copy(alpha = 0.42f)),
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp)
                        .size(22.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = "视频",
                            tint = Color.White,
                            modifier = Modifier.size(14.dp),
                        )
                    }
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(34.dp)
                    .align(Alignment.BottomCenter)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.66f)),
                        ),
                    ),
            )
            Text(
                text = record.name.substringBeforeLast('.'),
                style = MaterialTheme.typography.labelSmall,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(horizontal = 8.dp, vertical = 5.dp),
            )
        }
        }
        QingzhouDropdownMenu(
            expanded = menuExpanded,
            onDismissRequest = { menuExpanded = false },
        ) {
            QingzhouDropdownItem(
                text = "定位所在文件夹",
                leadingIcon = Icons.Rounded.FolderOpen,
                onClick = {
                    menuExpanded = false
                    onLocate()
                },
            )
        }
    }
}
