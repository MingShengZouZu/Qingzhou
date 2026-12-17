package com.smbbrowser.app.ui.media

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color as AndroidColor
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import android.util.LruCache
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material3.Card
import com.smbbrowser.app.ui.common.QingzhouPrimaryButton
import androidx.compose.material3.CardDefaults
import com.smbbrowser.app.ui.common.QingzhouSpinner
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import com.smbbrowser.app.ui.common.QingzhouIconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.smbbrowser.app.data.model.SmbFileItem
import com.smbbrowser.app.data.model.SmbServer
import com.smbbrowser.app.data.smb.SmbPathUtils
import com.smbbrowser.app.data.transfer.TransferManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File

private class PdfRenderSession(
    val pfd: ParcelFileDescriptor,
    val renderer: PdfRenderer,
) {
    val mutex = Mutex()
    val pageCount: Int get() = renderer.pageCount

    fun closeQuietly() {
        runCatching { renderer.close() }
        runCatching { pfd.close() }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PdfViewerScreen(
    server: SmbServer,
    item: SmbFileItem,
    transferManager: TransferManager,
    onDownload: () -> Unit,
    onOpenExternal: () -> Unit = {},
    onClose: () -> Unit,
) {
    BackHandler(onBack = onClose)

    var session by remember { mutableStateOf<PdfRenderSession?>(null) }
    var isLoading by remember { mutableStateOf(true) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var reloadNonce by remember { mutableIntStateOf(0) }
    var zoomScale by remember { mutableFloatStateOf(1f) }
    var panOffsetX by remember { mutableFloatStateOf(0f) }
    var viewportSize by remember { mutableStateOf(IntSize.Zero) }

    val pageCache = remember(server.id, server.shareName, item.path) {
        object : LruCache<Int, Pair<ImageBitmap, Float>>(8) {}
    }

    LaunchedEffect(server.id, server.shareName, item.path, reloadNonce) {
        isLoading = true
        errorMessage = null
        session?.closeQuietly()
        session = null
        pageCache.evictAll()

        val downloaded = transferManager.downloadToCacheForOpen(server, item)
        downloaded.onSuccess { localFile ->
            val opened = withContext(Dispatchers.IO) { openPdfSession(localFile) }
            opened.onSuccess { s ->
                session = s
                isLoading = false
            }.onFailure { err ->
                errorMessage = err.localizedMessage ?: "无法解析此 PDF 文件"
                isLoading = false
            }
        }.onFailure { err ->
            errorMessage = err.localizedMessage ?: "PDF 缓存下载失败"
            isLoading = false
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            session?.closeQuietly()
            session = null
            pageCache.evictAll()
        }
    }

    val listState = rememberLazyListState()
    val currentPage by remember {
        derivedStateOf { listState.firstVisibleItemIndex + 1 }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        topBar = {
            TopAppBar(
                navigationIcon = {
                    QingzhouIconButton(onClick = onClose) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "关闭")
                    }
                },
                title = {
                    Column {
                        Text(
                            text = item.name,
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        val count = session?.pageCount ?: 0
                        val sub = if (count > 0) {
                            "${SmbPathUtils.formatSize(item.size)} · 共 $count 页"
                        } else {
                            SmbPathUtils.formatSize(item.size)
                        }
                        Text(
                            text = sub,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
                actions = {
                    QingzhouIconButton(onClick = onOpenExternal) {
                        Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = "用其他应用打开")
                    }
                    QingzhouIconButton(onClick = onDownload) {
                        Icon(Icons.Rounded.Download, contentDescription = "下载 PDF")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                ),
            )
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .onSizeChanged { viewportSize = it }
                .pointerInput(Unit) {
                    detectTapGestures(
                        onDoubleTap = {
                            if (zoomScale > 1.2f) {
                                zoomScale = 1f
                                panOffsetX = 0f
                            } else {
                                zoomScale = 2.0f
                            }
                        },
                    )
                }
                .pointerInput(Unit) {
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false)
                        do {
                            val event = awaitPointerEvent()
                            val pressedCount = event.changes.count { it.pressed }
                            if (pressedCount >= 2) {
                                val zoomChange = event.calculateZoom()
                                val panChange = event.calculatePan()
                                if (zoomChange != 1f || panChange.x != 0f) {
                                    val nextScale = (zoomScale * zoomChange).coerceIn(1f, 4f)
                                    val maxPanX = ((viewportSize.width * (nextScale - 1f)) / 2f).coerceAtLeast(0f)
                                    zoomScale = nextScale
                                    panOffsetX = if (nextScale <= 1.01f) {
                                        0f
                                    } else {
                                        (panOffsetX + panChange.x).coerceIn(-maxPanX, maxPanX)
                                    }
                                    event.changes.forEach { it.consume() }
                                }
                            } else if (pressedCount == 1 && zoomScale > 1.02f) {
                                val panChange = event.calculatePan()
                                if (kotlin.math.abs(panChange.x) > kotlin.math.abs(panChange.y) * 1.15f) {
                                    val maxPanX = ((viewportSize.width * (zoomScale - 1f)) / 2f).coerceAtLeast(0f)
                                    panOffsetX = (panOffsetX + panChange.x).coerceIn(-maxPanX, maxPanX)
                                    event.changes.forEach { it.consume() }
                                }
                            }
                        } while (event.changes.any { it.pressed })
                    }
                },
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
                            text = "正在加载 PDF 文档...",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                errorMessage != null -> {
                    Column(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(32.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ErrorOutline,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                        )
                        Text(
                            text = errorMessage!!,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        QingzhouPrimaryButton(
                            text = "重试",
                            onClick = { reloadNonce++ },
                        )
                    }
                }
                session != null -> {
                    val activeSession = session!!
                    LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer(
                                scaleX = zoomScale,
                                scaleY = zoomScale,
                                translationX = panOffsetX,
                            ),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        items(activeSession.pageCount, key = { it }) { pageIndex ->
                            PdfPageCard(
                                session = activeSession,
                                pageIndex = pageIndex,
                                pageCache = pageCache,
                            )
                        }
                    }

                    if (activeSession.pageCount > 0) {
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = Color.Black.copy(alpha = 0.65f),
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(bottom = 20.dp),
                        ) {
                            Text(
                                text = "$currentPage / ${activeSession.pageCount}",
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PdfPageCard(
    session: PdfRenderSession,
    pageIndex: Int,
    pageCache: LruCache<Int, Pair<ImageBitmap, Float>>,
) {
    var rendered by remember(pageIndex) { mutableStateOf(pageCache.get(pageIndex)) }

    LaunchedEffect(session, pageIndex) {
        if (rendered != null) return@LaunchedEffect
        val pair = withContext(Dispatchers.IO) {
            session.mutex.withLock {
                runCatching {
                    session.renderer.openPage(pageIndex).use { page ->
                        val targetWidth = 1440
                        val scale = targetWidth.toFloat() / page.width.coerceAtLeast(1)
                        val targetHeight = (page.height * scale).toInt().coerceAtLeast(1)
                        val bitmap = Bitmap.createBitmap(targetWidth, targetHeight, Bitmap.Config.ARGB_8888)
                        Canvas(bitmap).drawColor(AndroidColor.WHITE)
                        page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        val ratio = page.width.toFloat() / page.height.coerceAtLeast(1).toFloat()
                        bitmap.asImageBitmap() to ratio.coerceIn(0.4f, 2.5f)
                    }
                }.getOrNull()
            }
        }
        if (pair != null) {
            pageCache.put(pageIndex, pair)
            rendered = pair
        }
    }

    Card(
        shape = RoundedCornerShape(10.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        val current = rendered
        if (current != null) {
            Image(
                bitmap = current.first,
                contentDescription = "第 ${pageIndex + 1} 页",
                contentScale = ContentScale.FillWidth,
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(current.second),
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(0.707f)
                    .background(MaterialTheme.colorScheme.surfaceContainerLowest),
                contentAlignment = Alignment.Center,
            ) {
                QingzhouSpinner(size = 34.dp, strokeWidth = 3.dp)
            }
        }
    }
}

private fun openPdfSession(file: File): Result<PdfRenderSession> = runCatching {
    val pfd = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
    val renderer = PdfRenderer(pfd)
    PdfRenderSession(pfd, renderer)
}
