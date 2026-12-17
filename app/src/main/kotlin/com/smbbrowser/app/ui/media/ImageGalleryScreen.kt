package com.smbbrowser.app.ui.media

import android.graphics.BitmapFactory
import android.media.ExifInterface
import android.util.LruCache
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.BrokenImage
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.smbbrowser.app.data.model.SmbFileItem
import com.smbbrowser.app.data.model.SmbServer
import com.smbbrowser.app.data.smb.SmbClientManager
import com.smbbrowser.app.data.smb.SmbPathUtils
import com.smbbrowser.app.ui.common.QingzhouIconButton
import com.smbbrowser.app.ui.common.QingzhouSheetDialog
import com.smbbrowser.app.ui.common.QingzhouSpinner
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayInputStream
import java.util.Locale

private data class ImageDetailInfo(
    val width: Int,
    val height: Int,
    val mimeType: String? = null,
    val dateTaken: String? = null,
    val cameraModel: String? = null,
    val shootingParams: String? = null,
)

@Composable
fun ImageGalleryScreen(
    server: SmbServer,
    images: List<SmbFileItem>,
    initialIndex: Int,
    smbClient: SmbClientManager,
    onDownload: (SmbFileItem) -> Unit,
    onOpenExternal: (SmbFileItem) -> Unit = {},
    onClose: () -> Unit,
) {
    BackHandler(onBack = onClose)

    val safeInitial = initialIndex.coerceIn(0, (images.size - 1).coerceAtLeast(0))
    val pagerState = rememberPagerState(initialPage = safeInitial, pageCount = { images.size })
    val bitmapCache = remember { LruCache<String, ImageBitmap>(12) }
    val detailCache = remember { mutableStateMapOf<String, ImageDetailInfo>() }
    var showChrome by remember { mutableStateOf(true) }
    var showInfoSheet by remember { mutableStateOf(false) }

    val currentImage = images.getOrNull(pagerState.currentPage)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black),
    ) {
        HorizontalPager(
            state = pagerState,
            modifier = Modifier.fillMaxSize(),
            beyondViewportPageCount = 1,
        ) { page ->
            val item = images[page]
            GalleryPage(
                server = server,
                item = item,
                smbClient = smbClient,
                cache = bitmapCache,
                onDetailDecoded = { detail -> detailCache[item.path] = detail },
                onToggleChrome = { showChrome = !showChrome },
            )
        }

        AnimatedVisibility(
            visible = showChrome,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.TopCenter),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color.Black.copy(alpha = 0.72f), Color.Transparent),
                        ),
                    )
                    .statusBarsPadding()
                    .padding(horizontal = 8.dp, vertical = 8.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    QingzhouIconButton(onClick = onClose, size = 42.dp) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "关闭",
                            tint = Color.White,
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = currentImage?.name.orEmpty(),
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (currentImage != null) {
                            Text(
                                text = "${pagerState.currentPage + 1} / ${images.size} · ${SmbPathUtils.formatSize(currentImage.size)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.78f),
                            )
                        }
                    }
                    if (currentImage != null) {
                        QingzhouIconButton(onClick = { showInfoSheet = true }, size = 42.dp) {
                            Icon(
                                imageVector = Icons.Rounded.Info,
                                contentDescription = "图片详细信息",
                                tint = Color.White,
                            )
                        }
                        QingzhouIconButton(onClick = { onOpenExternal(currentImage) }, size = 42.dp) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                                contentDescription = "用其他应用打开",
                                tint = Color.White,
                            )
                        }
                        QingzhouIconButton(onClick = { onDownload(currentImage) }, size = 42.dp) {
                            Icon(
                                imageVector = Icons.Rounded.Download,
                                contentDescription = "下载图片",
                                tint = Color.White,
                            )
                        }
                    }
                }
            }
        }
    }

    if (showInfoSheet && currentImage != null) {
        val detail = detailCache[currentImage.path]
        QingzhouSheetDialog(
            onDismissRequest = { showInfoSheet = false },
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 22.dp)
                    .padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = "图片详细信息",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                ImageInfoRow("文件名", currentImage.name)
                if (detail != null && detail.width > 0 && detail.height > 0) {
                    val mp = (detail.width.toDouble() * detail.height.toDouble()) / 1_000_000.0
                    val mpText = if (mp >= 0.1) String.format(Locale.US, " (%.1f MP)", mp) else ""
                    ImageInfoRow("分辨率", "${detail.width} × ${detail.height}$mpText")
                }
                ImageInfoRow("文件大小", SmbPathUtils.formatSize(currentImage.size))
                val fmt = currentImage.extension.uppercase().ifEmpty {
                    detail?.mimeType?.substringAfter('/')?.uppercase() ?: "未知"
                }
                ImageInfoRow("格式", fmt)
                detail?.dateTaken?.let { ImageInfoRow("拍摄时间", it) }
                if (currentImage.lastModifiedMillis > 0L) {
                    ImageInfoRow("修改时间", SmbPathUtils.formatTimestamp(currentImage.lastModifiedMillis))
                }
                detail?.cameraModel?.let { ImageInfoRow("拍摄设备", it) }
                detail?.shootingParams?.let { ImageInfoRow("拍摄参数", it) }
                ImageInfoRow("远程路径", "${server.shareName}/${currentImage.path}")
            }
        }
    }
}

@Composable
private fun ImageInfoRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(76.dp),
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.End,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun GalleryPage(
    server: SmbServer,
    item: SmbFileItem,
    smbClient: SmbClientManager,
    cache: LruCache<String, ImageBitmap>,
    onDetailDecoded: (ImageDetailInfo) -> Unit,
    onToggleChrome: () -> Unit,
) {
    var bitmap by remember(item.path) { mutableStateOf(cache.get(item.path)) }
    var errorText by remember(item.path) { mutableStateOf<String?>(null) }
    var scale by remember(item.path) { mutableFloatStateOf(1f) }
    var offset by remember(item.path) { mutableStateOf(Offset.Zero) }

    LaunchedEffect(item.path) {
        if (bitmap != null) return@LaunchedEffect
        errorText = null
        val res = smbClient.readFileBytes(server, item.path)
        res.onSuccess { bytes ->
            val (decoded, detail) = withContext(Dispatchers.Default) {
                decodeSampledBitmapWithDetail(bytes, maxDimension = 2048)
            }
            if (detail != null) {
                onDetailDecoded(detail)
            }
            if (decoded != null) {
                cache.put(item.path, decoded)
                bitmap = decoded
            } else {
                errorText = "不支持此图片格式"
            }
        }.onFailure { err ->
            errorText = err.localizedMessage ?: "图片加载失败"
        }
    }

    val transformState = rememberTransformableState { zoomChange, panChange, _ ->
        val nextScale = (scale * zoomChange).coerceIn(1f, 5f)
        scale = nextScale
        offset = if (nextScale > 1.01f) {
            offset + panChange
        } else {
            Offset.Zero
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(item.path) {
                detectTapGestures(
                    onTap = { onToggleChrome() },
                    onDoubleTap = {
                        if (scale > 1.2f) {
                            scale = 1f
                            offset = Offset.Zero
                        } else {
                            scale = 2.5f
                        }
                    },
                )
            }
            .then(
                if (scale > 1.01f) Modifier.transformable(state = transformState) else Modifier,
            ),
        contentAlignment = Alignment.Center,
    ) {
        when {
            bitmap != null -> {
                Image(
                    bitmap = bitmap!!,
                    contentDescription = item.name,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            scaleX = scale
                            scaleY = scale
                            translationX = offset.x
                            translationY = offset.y
                        },
                )
            }
            errorText != null -> {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        imageVector = Icons.Rounded.BrokenImage,
                        contentDescription = null,
                        tint = Color.White.copy(alpha = 0.6f),
                        modifier = Modifier.size(48.dp),
                    )
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = errorText!!,
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White.copy(alpha = 0.8f),
                    )
                }
            }
            else -> {
                QingzhouSpinner(
                    size = 34.dp,
                    strokeWidth = 3.dp,
                    color = Color.White,
                    trackColor = Color.White.copy(alpha = 0.22f),
                )
            }
        }
    }
}

private fun decodeSampledBitmapWithDetail(
    bytes: ByteArray,
    maxDimension: Int,
): Pair<ImageBitmap?, ImageDetailInfo?> {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
    val detail = extractImageDetail(bytes, bounds)
    var sampleSize = 1
    while (bounds.outWidth / sampleSize > maxDimension || bounds.outHeight / sampleSize > maxDimension) {
        sampleSize *= 2
    }
    val opts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
    val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)?.asImageBitmap()
    return bmp to detail
}

private fun extractImageDetail(bytes: ByteArray, bounds: BitmapFactory.Options): ImageDetailInfo? {
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
    var dateTaken: String? = null
    var cameraModel: String? = null
    var shootingParams: String? = null
    runCatching {
        val exif = ExifInterface(ByteArrayInputStream(bytes))
        dateTaken = exif.getAttribute(ExifInterface.TAG_DATETIME_ORIGINAL)
            ?.takeIf { it.isNotBlank() }
            ?: exif.getAttribute(ExifInterface.TAG_DATETIME)?.takeIf { it.isNotBlank() }
        val make = exif.getAttribute(ExifInterface.TAG_MAKE)?.trim().orEmpty()
        val model = exif.getAttribute(ExifInterface.TAG_MODEL)?.trim().orEmpty()
        cameraModel = when {
            model.isNotEmpty() && make.isNotEmpty() && !model.startsWith(make, ignoreCase = true) -> "$make $model"
            model.isNotEmpty() -> model
            make.isNotEmpty() -> make
            else -> null
        }
        val parts = buildList {
            exif.getAttribute(ExifInterface.TAG_FOCAL_LENGTH)?.let { raw ->
                parseRational(raw)?.let { fl -> add(String.format(Locale.US, "%.0fmm", fl)) }
            }
            exif.getAttribute(ExifInterface.TAG_F_NUMBER)?.let { raw ->
                raw.toDoubleOrNull()?.let { f -> add(String.format(Locale.US, "f/%.1f", f)) }
            }
            exif.getAttribute(ExifInterface.TAG_EXPOSURE_TIME)?.let { raw ->
                raw.toDoubleOrNull()?.let { exp ->
                    if (exp > 0 && exp < 1.0) {
                        add("1/${(1.0 / exp).toInt()}s")
                    } else if (exp >= 1.0) {
                        add(String.format(Locale.US, "%.1fs", exp))
                    }
                }
            }
            @Suppress("DEPRECATION")
            exif.getAttribute(ExifInterface.TAG_ISO_SPEED_RATINGS)
                ?.takeIf { it.isNotBlank() }
                ?.let { iso -> add("ISO $iso") }
        }
        if (parts.isNotEmpty()) {
            shootingParams = parts.joinToString(" · ")
        }
    }
    return ImageDetailInfo(
        width = bounds.outWidth,
        height = bounds.outHeight,
        mimeType = bounds.outMimeType,
        dateTaken = dateTaken,
        cameraModel = cameraModel,
        shootingParams = shootingParams,
    )
}

private fun parseRational(value: String): Double? {
    val parts = value.split('/')
    if (parts.size == 2) {
        val num = parts[0].toDoubleOrNull() ?: return null
        val den = parts[1].toDoubleOrNull() ?: return null
        return if (den != 0.0) num / den else null
    }
    return value.toDoubleOrNull()
}
