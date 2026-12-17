package com.smbbrowser.app.ui.media

import android.annotation.SuppressLint
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Color as AndroidColor
import android.view.MotionEvent
import android.webkit.JavascriptInterface
import android.webkit.WebSettings
import android.webkit.WebView
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.FormatListBulleted
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Slideshow
import androidx.compose.material.icons.rounded.TextDecrease
import androidx.compose.material.icons.rounded.TextIncrease
import com.smbbrowser.app.ui.common.QingzhouSpinner
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import com.smbbrowser.app.ui.common.QingzhouIconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.smbbrowser.app.data.model.SmbFileItem
import com.smbbrowser.app.data.model.SmbServer
import com.smbbrowser.app.data.transfer.ExternalFileOpener
import com.smbbrowser.app.data.transfer.TransferManager
import com.smbbrowser.plugin.sdk.OfficePluginService
import com.smbbrowser.app.ui.common.QingzhouChip
import com.smbbrowser.app.ui.common.QingzhouPrimaryButton
import com.smbbrowser.app.ui.common.QingzhouSearchField
import com.smbbrowser.app.ui.common.QingzhouSnackbarHost
import com.smbbrowser.app.ui.common.QingzhouTonalButton
import com.smbbrowser.plugin.sdk.PluginOfficeDocument
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/**
 * In-app Office viewer rendered seamlessly inside Qingzhou Core,
 * delegating OOXML parsing & HTML rendering to the dynamically loaded .dex OfficePluginService.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OfficeViewerScreen(
    server: SmbServer,
    item: SmbFileItem,
    officePlugin: OfficePluginService,
    transferManager: TransferManager,
    onDownload: () -> Unit,
    onEditAsText: (() -> Unit)? = null,
    onClose: () -> Unit,
) {
    BackHandler { onClose() }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val darkTheme = MaterialTheme.colorScheme.background.let {
        (0.299f * it.red + 0.587f * it.green + 0.114f * it.blue) < 0.5f
    }

    var isLoading by remember(item.path) { mutableStateOf(true) }
    var errorMessage by remember(item.path) { mutableStateOf<String?>(null) }
    var cachedFile by remember(item.path) { mutableStateOf<File?>(null) }
    var parsedDoc by remember(item.path) { mutableStateOf<PluginOfficeDocument?>(null) }

    var wordFontScale by remember(item.path) { mutableIntStateOf(100) }
    var activeSheetIndex by remember(item.path) { mutableIntStateOf(0) }
    var showExcelSearch by remember(item.path) { mutableStateOf(false) }
    var excelSearchQuery by remember(item.path) { mutableStateOf("") }
    var selectedCellRef by remember(item.path) { mutableStateOf<String?>(null) }
    var selectedCellText by remember(item.path) { mutableStateOf("") }
    var activeSlideIndex by remember(item.path) { mutableIntStateOf(0) }
    var pptOutlineMode by remember(item.path) { mutableStateOf(false) }

    LaunchedEffect(server.id, server.shareName, item.path) {
        isLoading = true
        errorMessage = null
        parsedDoc = null
        val dl = transferManager.downloadToCacheForOpen(server, item)
        dl.onFailure { err ->
            errorMessage = err.message ?: "无法读取文件"
            isLoading = false
        }.onSuccess { localFile ->
            cachedFile = localFile
            val parsed = withContext(Dispatchers.Default) {
                runCatching { officePlugin.parse(localFile, item.name) }
            }
            parsed.onSuccess { doc ->
                parsedDoc = doc
                isLoading = false
            }.onFailure { err ->
                errorMessage = err.message ?: "文档解析失败"
                isLoading = false
            }
        }
    }

    val openExternal: () -> Unit = {
        val file = cachedFile
        if (file != null && file.exists()) {
            ExternalFileOpener.openLocalFile(context, file, item.name).onFailure {
                scope.launch { snackbarHostState.showSnackbar("未找到可打开此类型文档的应用") }
            }
        } else {
            scope.launch { snackbarHostState.showSnackbar("文档尚未缓存完成，请稍候") }
        }
    }

    val subtitle = when (val doc = parsedDoc) {
        is PluginOfficeDocument.Word -> buildString {
            append("Word")
            if (doc.paragraphCount > 0) append(" · ${doc.paragraphCount} 段")
            if (doc.tableCount > 0) append(" · ${doc.tableCount} 表格")
            if (doc.imageCount > 0) append(" · ${doc.imageCount} 图")
        }
        is PluginOfficeDocument.Spreadsheet -> {
            val s = doc.sheets.getOrNull(activeSheetIndex)
            val prefix = if (doc.isCsv) item.extension.uppercase() else "Excel"
            if (s != null) "$prefix · ${s.totalRows} 行 × ${s.totalCols} 列" else prefix
        }
        is PluginOfficeDocument.Presentation -> "PPT · 第 ${activeSlideIndex + 1} / ${doc.slides.size} 页"
        is PluginOfficeDocument.LegacyBinary -> "旧版 Office (.${doc.extension})"
        null -> item.officeKind?.label ?: "办公文档"
    }

    Scaffold(
        snackbarHost = { QingzhouSnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = item.name,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                        )
                    }
                },
                navigationIcon = {
                    QingzhouIconButton(onClick = onClose) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "返回")
                    }
                },
                actions = {
                    when (val doc = parsedDoc) {
                        is PluginOfficeDocument.Word -> {
                            QingzhouIconButton(
                                onClick = { wordFontScale = (wordFontScale - 10).coerceAtLeast(80) },
                                enabled = wordFontScale > 80,
                            ) {
                                Icon(Icons.Rounded.TextDecrease, contentDescription = "缩小字号")
                            }
                            QingzhouIconButton(
                                onClick = { wordFontScale = (wordFontScale + 10).coerceAtMost(150) },
                                enabled = wordFontScale < 150,
                            ) {
                                Icon(Icons.Rounded.TextIncrease, contentDescription = "放大字号")
                            }
                        }
                        is PluginOfficeDocument.Spreadsheet -> {
                            if (doc.isCsv && onEditAsText != null) {
                                QingzhouIconButton(onClick = onEditAsText) {
                                    Icon(Icons.Rounded.Edit, contentDescription = "文本编辑")
                                }
                            }
                            QingzhouIconButton(onClick = {
                                showExcelSearch = !showExcelSearch
                                if (!showExcelSearch) excelSearchQuery = ""
                            }) {
                                Icon(Icons.Rounded.Search, contentDescription = "表内搜索")
                            }
                        }
                        is PluginOfficeDocument.Presentation -> {
                            QingzhouIconButton(onClick = { pptOutlineMode = !pptOutlineMode }) {
                                Icon(
                                    imageVector = if (pptOutlineMode) Icons.Rounded.Slideshow else Icons.AutoMirrored.Rounded.FormatListBulleted,
                                    contentDescription = if (pptOutlineMode) "切回幻灯片画布" else "大纲视图",
                                )
                            }
                        }
                        else -> Unit
                    }
                    if (cachedFile != null) {
                        QingzhouIconButton(onClick = openExternal) {
                            Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = "用其他应用打开")
                        }
                    }
                    QingzhouIconButton(onClick = onDownload) {
                        Icon(Icons.Rounded.Download, contentDescription = "下载")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                ),
            )
        },
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            when {
                isLoading -> {
                    Column(
                        modifier = Modifier.align(Alignment.Center),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        QingzhouSpinner(size = 34.dp, strokeWidth = 3.dp)
                        Spacer(Modifier.height(12.dp))
                        Text(
                            text = "正在解析办公文档…",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                errorMessage != null -> {
                    OfficeFallbackCard(
                        title = "内置预览未能解析此文档",
                        description = errorMessage ?: "可使用系统已安装的办公应用直接打开。",
                        canOpenExternal = cachedFile != null,
                        onOpenExternal = openExternal,
                        onDownload = onDownload,
                        modifier = Modifier.align(Alignment.Center),
                    )
                }
                parsedDoc is PluginOfficeDocument.LegacyBinary -> {
                    val legacy = parsedDoc as PluginOfficeDocument.LegacyBinary
                    OfficeFallbackCard(
                        title = "旧版二进制格式 (.${legacy.extension})",
                        description = "轻舟 Office 插件支持现代 .docx / .xlsx / .pptx / .csv 高还原预览。旧版 Office 97-2003 文件可一键调用 WPS 或 Office 打开。",
                        canOpenExternal = cachedFile != null,
                        onOpenExternal = openExternal,
                        onDownload = onDownload,
                        modifier = Modifier.align(Alignment.Center),
                    )
                }
                parsedDoc is PluginOfficeDocument.Word -> {
                    val word = parsedDoc as PluginOfficeDocument.Word
                    val html = remember(word, darkTheme, wordFontScale) {
                        officePlugin.renderWordHtml(word, darkTheme, wordFontScale)
                    }
                    OfficeHtmlWebView(
                        html = html,
                        enableJsBridge = false,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
                parsedDoc is PluginOfficeDocument.Spreadsheet -> {
                    val spread = parsedDoc as PluginOfficeDocument.Spreadsheet
                    val safeIdx = activeSheetIndex.coerceIn(0, (spread.sheets.size - 1).coerceAtLeast(0))
                    val activeSheet = spread.sheets.getOrNull(safeIdx)
                    Column(modifier = Modifier.fillMaxSize()) {
                        if (showExcelSearch) {
                            QingzhouSearchField(
                                value = excelSearchQuery,
                                onValueChange = { excelSearchQuery = it },
                                placeholder = "搜索当前工作表单元格…",
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            )
                        }
                        if (selectedCellRef != null) {
                            Surface(
                                color = MaterialTheme.colorScheme.secondaryContainer,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = MaterialTheme.colorScheme.primary,
                                    ) {
                                        Text(
                                            text = selectedCellRef.orEmpty(),
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.onPrimary,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                        )
                                    }
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = selectedCellText.ifEmpty { "(空单元格)" },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f),
                                    )
                                    QingzhouIconButton(
                                        onClick = {
                                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                            cm?.setPrimaryClip(ClipData.newPlainText(selectedCellRef ?: "cell", selectedCellText))
                                            scope.launch { snackbarHostState.showSnackbar("已复制单元格 ${selectedCellRef.orEmpty()}") }
                                        },
                                        modifier = Modifier.size(32.dp),
                                    ) {
                                        Icon(Icons.Rounded.ContentCopy, contentDescription = "复制单元格", modifier = Modifier.size(18.dp))
                                    }
                                    QingzhouIconButton(
                                        onClick = { selectedCellRef = null },
                                        modifier = Modifier.size(32.dp),
                                    ) {
                                        Icon(Icons.Rounded.Close, contentDescription = "关闭", modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        }
                        if (activeSheet != null) {
                            val html = remember(activeSheet, darkTheme, excelSearchQuery) {
                                officePlugin.renderSheetHtml(activeSheet, darkTheme, excelSearchQuery)
                            }
                            OfficeHtmlWebView(
                                html = html,
                                enableJsBridge = true,
                                onCellSelected = { ref, text ->
                                    selectedCellRef = ref
                                    selectedCellText = text
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f),
                            )
                        }
                        if (activeSheet?.truncated == true || spread.sheets.size > 1) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .navigationBarsPadding(),
                            ) {
                                Column {
                                    if (activeSheet?.truncated == true) {
                                        Text(
                                            text = "表格较大，已快速渲染前 1200 行 × 50 列，完整浏览可点右上角用其他应用打开",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                                        )
                                    }
                                    if (spread.sheets.size > 1) {
                                        LazyRow(
                                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        ) {
                                            itemsIndexed(spread.sheets) { idx, sheet ->
                                                QingzhouChip(
                                                    selected = idx == safeIdx,
                                                    onClick = {
                                                        activeSheetIndex = idx
                                                        selectedCellRef = null
                                                    },
                                                    label = sheet.name,
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                parsedDoc is PluginOfficeDocument.Presentation -> {
                    val pres = parsedDoc as PluginOfficeDocument.Presentation
                    val safeIdx = activeSlideIndex.coerceIn(0, (pres.slides.size - 1).coerceAtLeast(0))
                    if (pptOutlineMode) {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            itemsIndexed(pres.slides) { idx, slide ->
                                Surface(
                                    onClick = {
                                        activeSlideIndex = idx
                                        pptOutlineMode = false
                                    },
                                    shape = RoundedCornerShape(18.dp),
                                    color = if (idx == safeIdx) {
                                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                                    } else {
                                        MaterialTheme.colorScheme.surfaceContainerLow
                                    },
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Column(modifier = Modifier.padding(14.dp)) {
                                        Text(
                                            text = "第 ${slide.index} 页",
                                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                            color = MaterialTheme.colorScheme.primary,
                                        )
                                        Spacer(Modifier.height(6.dp))
                                        if (slide.outlineLines.isEmpty()) {
                                            Text(
                                                text = "（纯图片或装饰幻灯片，点击查看画布）",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        } else {
                                            slide.outlineLines.forEach { line ->
                                                Text(
                                                    text = line,
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    modifier = Modifier.padding(vertical = 2.dp),
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    } else {
                        val slide = pres.slides[safeIdx]
                        val html = remember(slide, pres.aspectRatio, darkTheme) {
                            officePlugin.renderPptSlideHtml(slide, pres.aspectRatio, darkTheme)
                        }
                        Column(modifier = Modifier.fillMaxSize()) {
                            OfficeHtmlWebView(
                                html = html,
                                enableJsBridge = false,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f),
                            )
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .navigationBarsPadding(),
                            ) {
                                Column {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 12.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        QingzhouIconButton(
                                            onClick = { if (safeIdx > 0) activeSlideIndex = safeIdx - 1 },
                                            enabled = safeIdx > 0,
                                        ) {
                                            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, contentDescription = "上一页")
                                        }
                                        Text(
                                            text = "第 ${safeIdx + 1} / ${pres.slides.size} 页 · 双指可缩放",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                        QingzhouIconButton(
                                            onClick = { if (safeIdx < pres.slides.lastIndex) activeSlideIndex = safeIdx + 1 },
                                            enabled = safeIdx < pres.slides.lastIndex,
                                        ) {
                                            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = "下一页")
                                        }
                                    }
                                    if (pres.slides.size > 1) {
                                        LazyRow(
                                            contentPadding = PaddingValues(start = 12.dp, end = 12.dp, bottom = 8.dp),
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        ) {
                                            itemsIndexed(pres.slides) { idx, _ ->
                                                QingzhouChip(
                                                    selected = idx == safeIdx,
                                                    onClick = { activeSlideIndex = idx },
                                                    label = "${idx + 1}",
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
        }
    }
}

@Composable
private fun OfficeFallbackCard(
    title: String,
    description: String,
    canOpenExternal: Boolean,
    onOpenExternal: () -> Unit,
    onDownload: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = modifier
            .padding(horizontal = 24.dp)
            .fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Icon(
                imageVector = Icons.Rounded.Description,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(48.dp),
            )
            Spacer(Modifier.height(14.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(20.dp))
            if (canOpenExternal) {
                QingzhouPrimaryButton(
                    text = "用其他应用打开",
                    onClick = onOpenExternal,
                    leadingIcon = Icons.AutoMirrored.Rounded.OpenInNew,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(10.dp))
            }
            QingzhouTonalButton(
                text = "下载到本地",
                onClick = onDownload,
                leadingIcon = Icons.Rounded.Download,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun OfficeHtmlWebView(
    html: String,
    enableJsBridge: Boolean,
    onCellSelected: ((String, String) -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val lastHtml = remember { mutableStateOf("") }
    AndroidView(
        modifier = modifier,
        factory = { ctx ->
            object : WebView(ctx) {
                override fun onTouchEvent(event: MotionEvent): Boolean {
                    if (event.pointerCount >= 2) {
                        parent?.requestDisallowInterceptTouchEvent(true)
                    }
                    return super.onTouchEvent(event)
                }
            }.apply {
                setBackgroundColor(AndroidColor.TRANSPARENT)
                settings.apply {
                    javaScriptEnabled = enableJsBridge
                    setSupportZoom(true)
                    builtInZoomControls = true
                    displayZoomControls = false
                    useWideViewPort = true
                    loadWithOverviewMode = false
                    allowFileAccess = false
                    allowContentAccess = false
                    blockNetworkLoads = true
                    cacheMode = WebSettings.LOAD_NO_CACHE
                }
                if (enableJsBridge && onCellSelected != null) {
                    addJavascriptInterface(
                        object {
                            @JavascriptInterface
                            fun onCellSelected(ref: String, text: String) {
                                post { onCellSelected(ref, text) }
                            }
                        },
                        "QingzhouOffice",
                    )
                }
            }
        },
        update = { webView ->
            if (lastHtml.value != html) {
                lastHtml.value = html
                webView.loadDataWithBaseURL(null, html, "text/html", "UTF-8", null)
            }
        },
    )
}
