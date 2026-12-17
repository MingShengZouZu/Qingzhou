package com.smbbrowser.app.ui.browser

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import com.smbbrowser.app.ui.common.QingzhouIconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import com.smbbrowser.app.data.media.ThumbnailLoader
import com.smbbrowser.app.data.model.FileCategory
import com.smbbrowser.app.data.model.SmbFileItem
import com.smbbrowser.app.data.model.SmbServer
import com.smbbrowser.app.data.smb.SmbPathUtils
import com.smbbrowser.app.ui.common.AiryStatusView
import com.smbbrowser.app.ui.common.FileCategoryBadge
import com.smbbrowser.app.ui.common.QingzhouIcons
import com.smbbrowser.app.ui.common.QingzhouMediaIcons
import com.smbbrowser.app.ui.theme.LocalQingzhouGlass
import com.smbbrowser.app.ui.theme.qingzhouGlassSurface

private val CardCornerShape = RoundedCornerShape(22.dp)

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun FileListRow(
    server: SmbServer,
    item: SmbFileItem,
    thumbnailLoader: ThumbnailLoader,
    enableThumbnails: Boolean,
    selected: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onMoreClick: () -> Unit,
    onCaptureLaunchRect: (Float, Float, Float, Float) -> Unit = { _, _, _, _ -> },
    isScrollingProvider: () -> Boolean = { false },
    modifier: Modifier = Modifier,
) {
    val rootView = LocalView.current
    val coordsRef = remember { arrayOfNulls<LayoutCoordinates>(1) }
    val needsThumb = enableThumbnails && item.supportsThumbnail
    var thumbnail by remember(server.id, server.shareName, item.path, needsThumb) {
        mutableStateOf<ImageBitmap?>(
            if (needsThumb) thumbnailLoader.getFromMemory(server, item) else null,
        )
    }
    if (needsThumb && thumbnail == null) {
        LaunchedEffect(server.id, server.shareName, item.path) {
            // Pause uncached SMB thumbnail decode while user is actively flinging
            if (isScrollingProvider()) {
                snapshotFlow { isScrollingProvider() }.first { !it }
                delay(60L)
            } else {
                delay(120L)
            }
            thumbnail = thumbnailLoader.loadThumbnail(server, item)
        }
    }

    val g = LocalQingzhouGlass.current
    val selectedBg = if (g.isDark) g.primaryBtnTop else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.62f)
    val selectedBorder = if (g.isDark) g.primaryBtnBorder else MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (selected) {
                    Modifier
                        .clip(CardCornerShape)
                        .background(selectedBg)
                        .border(width = 1.dp, color = selectedBorder, shape = CardCornerShape)
                } else {
                    Modifier.qingzhouGlassSurface(shape = CardCornerShape)
                },
            )
            .then(
                if (!item.isDirectory) {
                    Modifier.onGloballyPositioned { coords -> coordsRef[0] = coords }
                } else {
                    Modifier
                },
            )
            .combinedClickable(
                onClick = {
                    if (!item.isDirectory) {
                        val coords = coordsRef[0]
                        if (coords != null && coords.isAttached) {
                            val w = rootView.width.toFloat().coerceAtLeast(1f)
                            val h = rootView.height.toFloat().coerceAtLeast(1f)
                            val bounds = coords.boundsInRoot()
                            onCaptureLaunchRect(
                                (bounds.left / w).coerceIn(0f, 0.96f),
                                (bounds.top / h).coerceIn(0f, 0.96f),
                                (bounds.right / w).coerceIn(0.04f, 1f),
                                (bounds.bottom / h).coerceIn(0.04f, 1f),
                            )
                        }
                    }
                    onClick()
                },
                onLongClick = onLongClick,
            )
            .padding(start = 12.dp, top = 11.dp, bottom = 11.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
            Box {
                val bmp = thumbnail
                if (bmp != null) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(12.dp)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Image(
                            bitmap = bmp,
                            contentDescription = item.name,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                        if (item.category == FileCategory.VIDEO) {
                            Box(
                                modifier = Modifier
                                    .size(20.dp)
                                    .clip(CircleShape)
                                    .background(Color.Black.copy(alpha = 0.55f)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = QingzhouMediaIcons.Play,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(14.dp),
                                )
                            }
                        }
                    }
                } else {
                    FileCategoryBadge(category = item.category, fileName = item.name)
                }
                if (selected) {
                    Icon(
                        imageVector = QingzhouIcons.CheckCircle,
                        contentDescription = "已选中",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .size(18.dp)
                            .align(Alignment.BottomEnd),
                    )
                }
            }

            Spacer(Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.name,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(2.dp))
                val meta = remember(item.isDirectory, item.size, item.lastModifiedMillis) {
                    buildString {
                        if (item.isDirectory) {
                            append("文件夹")
                        } else {
                            append(SmbPathUtils.formatSize(item.size))
                        }
                        val ts = SmbPathUtils.formatTimestamp(item.lastModifiedMillis)
                        if (ts.isNotEmpty()) {
                            append(" · ")
                            append(ts)
                        }
                    }
                }
                Text(
                    text = meta,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

        QingzhouIconButton(onClick = onMoreClick) {
            Icon(
                imageVector = QingzhouIcons.MoreVert,
                contentDescription = "更多操作",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun FileGridCard(
    server: SmbServer,
    item: SmbFileItem,
    thumbnailLoader: ThumbnailLoader,
    enableThumbnails: Boolean,
    selected: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onCaptureLaunchRect: (Float, Float, Float, Float) -> Unit = { _, _, _, _ -> },
    isScrollingProvider: () -> Boolean = { false },
    modifier: Modifier = Modifier,
) {
    val rootView = LocalView.current
    val coordsRef = remember { arrayOfNulls<LayoutCoordinates>(1) }
    val needsThumb = enableThumbnails && item.supportsThumbnail
    var thumbnail by remember(server.id, server.shareName, item.path, needsThumb) {
        mutableStateOf<ImageBitmap?>(
            if (needsThumb) thumbnailLoader.getFromMemory(server, item) else null,
        )
    }
    if (needsThumb && thumbnail == null) {
        LaunchedEffect(server.id, server.shareName, item.path) {
            if (isScrollingProvider()) {
                snapshotFlow { isScrollingProvider() }.first { !it }
                delay(60L)
            } else {
                delay(120L)
            }
            thumbnail = thumbnailLoader.loadThumbnail(server, item)
        }
    }

    val g = LocalQingzhouGlass.current
    val selectedBg = if (g.isDark) g.primaryBtnTop else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.62f)
    val borderColor = if (selected) {
        if (g.isDark) g.primaryBtnBorder else MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
    } else {
        g.rimStart.copy(alpha = if (g.isDark) 0.30f else 0.78f)
    }

    val bmp = thumbnail
    val isFullBleedMedia = bmp != null &&
        (item.category == FileCategory.IMAGE || item.category == FileCategory.VIDEO || item.category == FileCategory.AUDIO)

    if (isFullBleedMedia) {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .height(178.dp)
                .clip(CardCornerShape)
                .background(MaterialTheme.colorScheme.surfaceContainerLow)
                .border(width = if (selected) 1.5.dp else 0.6.dp, color = borderColor, shape = CardCornerShape)
                .onGloballyPositioned { coords -> coordsRef[0] = coords }
                .combinedClickable(
                    onClick = {
                        val coords = coordsRef[0]
                        if (coords != null && coords.isAttached) {
                            val w = rootView.width.toFloat().coerceAtLeast(1f)
                            val h = rootView.height.toFloat().coerceAtLeast(1f)
                            val bounds = coords.boundsInRoot()
                            onCaptureLaunchRect(
                                (bounds.left / w).coerceIn(0f, 0.96f),
                                (bounds.top / h).coerceIn(0f, 0.96f),
                                (bounds.right / w).coerceIn(0.04f, 1f),
                                (bounds.bottom / h).coerceIn(0.04f, 1f),
                            )
                        }
                        onClick()
                    },
                    onLongClick = onLongClick,
                ),
        ) {
            Image(
                bitmap = bmp,
                contentDescription = item.name,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(78.dp)
                    .align(Alignment.BottomCenter)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.78f)),
                        ),
                    ),
            )
            if (item.category == FileCategory.VIDEO) {
                Box(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.55f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = QingzhouMediaIcons.Play,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(24.dp),
                    )
                }
            }
            if (selected) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)),
                )
                Icon(
                    imageVector = QingzhouIcons.CheckCircle,
                    contentDescription = "已选中",
                    tint = Color.White,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(8.dp)
                        .size(22.dp),
                )
            }
            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 9.dp),
            ) {
                Text(
                    text = item.name,
                    style = MaterialTheme.typography.labelLarge,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = remember(item.size) { SmbPathUtils.formatSize(item.size) },
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.82f),
                    maxLines = 1,
                )
            }
        }
        return
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (selected) {
                    Modifier
                        .clip(CardCornerShape)
                        .background(selectedBg)
                        .border(width = 1.dp, color = borderColor, shape = CardCornerShape)
                } else {
                    Modifier.qingzhouGlassSurface(shape = CardCornerShape)
                },
            )
            .then(
                if (!item.isDirectory) {
                    Modifier.onGloballyPositioned { coords -> coordsRef[0] = coords }
                } else {
                    Modifier
                },
            )
            .combinedClickable(
                onClick = {
                    if (!item.isDirectory) {
                        val coords = coordsRef[0]
                        if (coords != null && coords.isAttached) {
                            val w = rootView.width.toFloat().coerceAtLeast(1f)
                            val h = rootView.height.toFloat().coerceAtLeast(1f)
                            val bounds = coords.boundsInRoot()
                            onCaptureLaunchRect(
                                (bounds.left / w).coerceIn(0f, 0.96f),
                                (bounds.top / h).coerceIn(0f, 0.96f),
                                (bounds.right / w).coerceIn(0.04f, 1f),
                                (bounds.bottom / h).coerceIn(0.04f, 1f),
                            )
                        }
                    }
                    onClick()
                },
                onLongClick = onLongClick,
            )
            .padding(10.dp),
        horizontalAlignment = Alignment.Start,
    ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(114.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerLow),
                contentAlignment = Alignment.Center,
            ) {
                FileCategoryBadge(
                    category = item.category,
                    fileName = item.name,
                    containerSize = 54.dp,
                    iconSize = 30.dp,
                    cornerRadius = 16.dp,
                )
                if (selected) {
                    Icon(
                        imageVector = QingzhouIcons.CheckCircle,
                        contentDescription = "已选中",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(8.dp)
                            .size(22.dp),
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            Text(
                text = item.name,
                style = MaterialTheme.typography.titleSmall,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .padding(horizontal = 4.dp)
                    .height(40.dp),
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = if (item.isDirectory) "文件夹" else remember(item.size) { SmbPathUtils.formatSize(item.size) },
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
    }
}


@Composable
internal fun BrowserErrorView(
    message: String,
    onRetry: () -> Unit,
) {
    AiryStatusView(
        icon = QingzhouIcons.ErrorOutline,
        iconBg = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.75f),
        iconTint = MaterialTheme.colorScheme.error,
        title = "无法读取目录",
        subtitle = message,
        actionLabel = "重新连接",
        onAction = onRetry,
    )
}

@Composable
internal fun BrowserEmptyView(isFiltered: Boolean) {
    AiryStatusView(
        icon = QingzhouIcons.FolderOff,
        iconBg = MaterialTheme.colorScheme.surfaceContainerHigh,
        iconTint = MaterialTheme.colorScheme.onSurfaceVariant,
        title = if (isFiltered) "没有匹配的文件" else "此文件夹为空",
        subtitle = if (isFiltered) "请更换搜索关键词" else "",
    )
}