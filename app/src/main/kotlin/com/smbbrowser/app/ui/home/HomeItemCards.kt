package com.smbbrowser.app.ui.home

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.FolderSpecial
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.smbbrowser.app.data.media.ThumbnailLoader
import com.smbbrowser.app.data.model.FavoriteFolder
import com.smbbrowser.app.data.model.FileCategory
import com.smbbrowser.app.data.model.SmbServer
import com.smbbrowser.app.data.smb.SmbPathUtils
import com.smbbrowser.app.data.storage.RecentFileRecord
import com.smbbrowser.app.ui.common.FileCategoryBadge
import com.smbbrowser.app.ui.common.QingzhouDropdownItem
import com.smbbrowser.app.ui.common.QingzhouDropdownMenu
import com.smbbrowser.app.ui.common.QingzhouMicroIconButton
import com.smbbrowser.app.ui.common.qingzhouBouncePress
import kotlinx.coroutines.delay

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun HomeFavoriteRow(
    favorite: FavoriteFolder,
    onClick: () -> Unit,
    onRemove: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    var menuExpanded by remember { mutableStateOf(false) }
    Box(modifier = Modifier.fillMaxWidth()) {
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLowest,
            border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
            modifier = Modifier
                .fillMaxWidth()
                .qingzhouBouncePress(interaction, pressedScale = 0.965f)
                .clip(RoundedCornerShape(18.dp))
                .combinedClickable(
                    interactionSource = interaction,
                    indication = LocalIndication.current,
                    onClick = onClick,
                    onLongClick = { menuExpanded = true },
                ),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 13.dp, top = 11.dp, bottom = 11.dp, end = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .background(
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f),
                            RoundedCornerShape(12.dp),
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.FolderSpecial,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp),
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = favorite.label,
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "${favorite.serverName} / ${favorite.shareName}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Icon(
                    imageVector = Icons.Rounded.ChevronRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f),
                    modifier = Modifier.size(18.dp),
                )
            }
        }
        QingzhouDropdownMenu(
            expanded = menuExpanded,
            onDismissRequest = { menuExpanded = false },
        ) {
            QingzhouDropdownItem(
                text = "打开目录",
                leadingIcon = Icons.Rounded.FolderOpen,
                onClick = {
                    menuExpanded = false
                    onClick()
                },
            )
            QingzhouDropdownItem(
                text = "取消常用目录",
                leadingIcon = Icons.Rounded.DeleteOutline,
                destructive = true,
                onClick = {
                    menuExpanded = false
                    onRemove()
                },
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun HomeFavoriteGridCard(
    favorite: FavoriteFolder,
    onClick: () -> Unit,
    onRemove: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interaction = remember { MutableInteractionSource() }
    var menuExpanded by remember { mutableStateOf(false) }
    Box(modifier = modifier) {
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLowest,
            border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
            modifier = Modifier
                .fillMaxWidth()
                .qingzhouBouncePress(interaction, pressedScale = 0.955f)
                .clip(RoundedCornerShape(18.dp))
                .combinedClickable(
                    interactionSource = interaction,
                    indication = LocalIndication.current,
                    onClick = onClick,
                    onLongClick = { menuExpanded = true },
                ),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 11.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .background(
                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f),
                                RoundedCornerShape(11.dp),
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.FolderSpecial,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(19.dp),
                        )
                    }
                    Icon(
                        imageVector = Icons.Rounded.ChevronRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.42f),
                        modifier = Modifier.size(16.dp),
                    )
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    text = favorite.label,
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(1.dp))
                Text(
                    text = "${favorite.serverName} / ${favorite.shareName}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        QingzhouDropdownMenu(
            expanded = menuExpanded,
            onDismissRequest = { menuExpanded = false },
        ) {
            QingzhouDropdownItem(
                text = "打开目录",
                leadingIcon = Icons.Rounded.FolderOpen,
                onClick = {
                    menuExpanded = false
                    onClick()
                },
            )
            QingzhouDropdownItem(
                text = "取消常用目录",
                leadingIcon = Icons.Rounded.DeleteOutline,
                destructive = true,
                onClick = {
                    menuExpanded = false
                    onRemove()
                },
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun RecentFileGridCard(
    record: RecentFileRecord,
    server: SmbServer?,
    thumbnailLoader: ThumbnailLoader,
    enableThumbnails: Boolean,
    onClick: () -> Unit,
    onCaptureLaunchRect: (Float, Float, Float, Float) -> Unit = { _, _, _, _ -> },
    onLocate: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val fileItem = remember(record) { record.toSmbFileItem() }
    val shareServer = remember(server, record.shareName) {
        server?.copy(shareName = record.shareName)
    }
    val needsThumb = enableThumbnails && shareServer != null && fileItem.supportsThumbnail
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

    val interaction = remember { MutableInteractionSource() }
    var menuExpanded by remember { mutableStateOf(false) }
    val cardShape = RoundedCornerShape(18.dp)
    val rootView = LocalView.current.rootView
    val coordsRef = remember { arrayOfNulls<LayoutCoordinates>(1) }
    Box(modifier = modifier) {
        Surface(
            shape = cardShape,
            color = MaterialTheme.colorScheme.surfaceContainerLowest,
            border = BorderStroke(0.6.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
            modifier = Modifier
                .fillMaxWidth()
                .qingzhouBouncePress(interaction, pressedScale = 0.955f)
                .clip(cardShape)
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
                    onLongClick = { if (onLocate != null) menuExpanded = true },
                ),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(8.dp),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(100.dp)
                        .clip(RoundedCornerShape(13.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerLow),
                    contentAlignment = Alignment.Center,
                ) {
                val bmp = thumb
                if (bmp != null) {
                    Image(
                        bitmap = bmp,
                        contentDescription = record.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                    if (fileItem.category == FileCategory.VIDEO) {
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.55f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PlayArrow,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }
                } else {
                    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
                    val (gradStart, gradEnd) = when (fileItem.category) {
                        FileCategory.AUDIO -> if (isDark) Color(0xFF2E1E3B) to Color(0xFF1F192E) else Color(0xFFF3E8FF) to Color(0xFFEDE9FE)
                        FileCategory.DOCUMENT -> if (isDark) Color(0xFF1B2B44) to Color(0xFF182235) else Color(0xFFE0F2FE) to Color(0xFFDBEAFE)
                        FileCategory.ARCHIVE -> if (isDark) Color(0xFF35281B) to Color(0xFF261E18) else Color(0xFFFEF3C7) to Color(0xFFFFEDD5)
                        FileCategory.VIDEO -> if (isDark) Color(0xFF3B2123) to Color(0xFF28191D) else Color(0xFFFFE4E6) to Color(0xFFFEE2E2)
                        FileCategory.IMAGE -> if (isDark) Color(0xFF18312B) to Color(0xFF152524) else Color(0xFFD1FAE5) to Color(0xFFCCFBF1)
                        else -> if (isDark) Color(0xFF242832) to Color(0xFF1D2028) else Color(0xFFF1F5F9) to Color(0xFFE2E8F0)
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Brush.linearGradient(listOf(gradStart, gradEnd))),
                        contentAlignment = Alignment.Center,
                    ) {
                        FileCategoryBadge(
                            category = fileItem.category,
                            fileName = record.name,
                            containerSize = 50.dp,
                            iconSize = 26.dp,
                            cornerRadius = 15.dp,
                        )
                        val ext = record.name.substringAfterLast('.', "").uppercase()
                        if (ext.isNotEmpty() && ext.length <= 5) {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = if (isDark) Color.Black.copy(alpha = 0.38f) else Color.White.copy(alpha = 0.78f),
                                modifier = Modifier
                                    .align(Alignment.TopStart)
                                    .padding(7.dp),
                            ) {
                                Text(
                                    text = ext,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = 0.4.sp,
                                    ),
                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.8f),
                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp),
                                )
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            Text(
                text = record.name,
                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 2.dp),
            )
            Spacer(Modifier.height(2.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "${SmbPathUtils.formatRecentTimestamp(record.visitedAt)} · ${record.serverName}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (onLocate != null) {
                    Box(
                        modifier = Modifier
                            .size(22.dp)
                            .clip(CircleShape)
                            .clickable(onClick = onLocate),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.FolderOpen,
                            contentDescription = "定位所在文件夹",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
                            modifier = Modifier.size(14.dp),
                        )
                    }
                }
            }
        }
        }
        if (onLocate != null) {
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
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun RecentFileRowCard(
    record: RecentFileRecord,
    server: SmbServer?,
    thumbnailLoader: ThumbnailLoader,
    enableThumbnails: Boolean,
    onClick: () -> Unit,
    onCaptureLaunchRect: (Float, Float, Float, Float) -> Unit = { _, _, _, _ -> },
    onLocate: (() -> Unit)? = null,
) {
    val fileItem = remember(record) { record.toSmbFileItem() }
    val shareServer = remember(server, record.shareName) {
        server?.copy(shareName = record.shareName)
    }
    val needsThumb = enableThumbnails && shareServer != null && fileItem.supportsThumbnail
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

    val cardInteraction = remember { MutableInteractionSource() }
    var menuExpanded by remember { mutableStateOf(false) }
    val rowShape = RoundedCornerShape(18.dp)
    val rootView = LocalView.current.rootView
    val coordsRef = remember { arrayOfNulls<LayoutCoordinates>(1) }
    Box(modifier = Modifier.fillMaxWidth()) {
        Surface(
            shape = rowShape,
            border = BorderStroke(0.6.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
            color = MaterialTheme.colorScheme.surfaceContainerLowest,
            modifier = Modifier
                .fillMaxWidth()
                .qingzhouBouncePress(cardInteraction, pressedScale = 0.96f)
                .clip(rowShape)
                .onGloballyPositioned { coordsRef[0] = it }
                .combinedClickable(
                    interactionSource = cardInteraction,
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
                    onLongClick = { if (onLocate != null) menuExpanded = true },
                ),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 14.dp, end = if (onLocate != null) 6.dp else 14.dp, top = 11.dp, bottom = 11.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
            val bmp = thumb
            if (bmp != null) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(12.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    Image(
                        bitmap = bmp,
                        contentDescription = record.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                    if (fileItem.category == FileCategory.VIDEO) {
                        Box(
                            modifier = Modifier
                                .size(20.dp)
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.55f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PlayArrow,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(13.dp),
                            )
                        }
                    }
                }
            } else {
                FileCategoryBadge(
                    category = fileItem.category,
                    fileName = record.name,
                    containerSize = 44.dp,
                    iconSize = 22.dp,
                    cornerRadius = 12.dp,
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = record.name,
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "${SmbPathUtils.formatRecentTimestamp(record.visitedAt)}  位置：${record.locationLabel}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (onLocate != null) {
                QingzhouMicroIconButton(
                    onClick = onLocate,
                    size = 32.dp,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.FolderOpen,
                        contentDescription = "定位所在文件夹",
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
        }
        }
        if (onLocate != null) {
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
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun MemoryShowcaseCard(
    record: RecentFileRecord,
    server: SmbServer?,
    thumbnailLoader: ThumbnailLoader,
    enableThumbnails: Boolean,
    onClick: () -> Unit,
    onCaptureLaunchRect: (Float, Float, Float, Float) -> Unit = { _, _, _, _ -> },
    onLocate: (() -> Unit)? = null,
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
            delay(100L)
            thumb = thumbnailLoader.loadThumbnail(shareServer, fileItem)
        }
    }

    val displayTitle = remember(record.name) { record.name.substringBeforeLast('.') }
    val dateLabel = remember(record.lastModifiedMillis, record.visitedAt) {
        val ts = if (record.lastModifiedMillis > 0L) record.lastModifiedMillis else record.visitedAt
        SmbPathUtils.formatRecentTimestamp(ts)
    }

    val pressSource = remember { MutableInteractionSource() }
    val isPressed by pressSource.collectIsPressedAsState()
    val cardScale by animateFloatAsState(
        targetValue = if (isPressed) 0.96f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = 460f,
        ),
        label = "memory_card_scale",
    )

    var menuExpanded by remember { mutableStateOf(false) }
    val rootView = LocalView.current.rootView
    val coordsRef = remember { arrayOfNulls<LayoutCoordinates>(1) }
    Box {
    Box(
        modifier = Modifier
            .width(214.dp)
            .height(136.dp)
            .graphicsLayer {
                scaleX = cardScale
                scaleY = cardScale
            }
            .clip(RoundedCornerShape(18.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .onGloballyPositioned { coordsRef[0] = it }
            .combinedClickable(
                interactionSource = pressSource,
                indication = null,
                onClick = {
                    coordsRef[0]?.takeIf { it.isAttached }?.let { c ->
                        val w = rootView.width.toFloat().coerceAtLeast(1f)
                        val h = rootView.height.toFloat().coerceAtLeast(1f)
                        val b = c.boundsInRoot()
                        onCaptureLaunchRect(b.left / w, b.top / h, b.right / w, b.bottom / h)
                    }
                    onClick()
                },
                onLongClick = { if (onLocate != null) menuExpanded = true },
            ),
    ) {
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
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.linearGradient(
                            colors = listOf(
                                MaterialTheme.colorScheme.primaryContainer,
                                MaterialTheme.colorScheme.secondaryContainer,
                            ),
                        ),
                    ),
                contentAlignment = Alignment.Center,
            ) {
                FileCategoryBadge(
                    category = fileItem.category,
                    containerSize = 48.dp,
                    iconSize = 26.dp,
                    cornerRadius = 14.dp,
                )
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(74.dp)
                .align(Alignment.BottomCenter)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.78f)),
                    ),
                ),
        )

        if (fileItem.category == FileCategory.VIDEO) {
            Surface(
                shape = CircleShape,
                color = Color.Black.copy(alpha = 0.46f),
                border = BorderStroke(0.7.dp, Color.White.copy(alpha = 0.42f)),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(10.dp)
                    .size(28.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = "视频",
                        tint = Color.White,
                        modifier = Modifier.size(17.dp),
                    )
                }
            }
        }

        if (onLocate != null) {
            Surface(
                onClick = onLocate,
                shape = CircleShape,
                color = Color.Black.copy(alpha = 0.42f),
                border = BorderStroke(0.6.dp, Color.White.copy(alpha = 0.36f)),
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(9.dp)
                    .size(28.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.FolderOpen,
                        contentDescription = "定位所在文件夹",
                        tint = Color.White,
                        modifier = Modifier.size(15.dp),
                    )
                }
            }
        }

        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
        ) {
            Text(
                text = displayTitle,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = "$dateLabel · ${record.serverName}",
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.82f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
    if (onLocate != null) {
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
}
