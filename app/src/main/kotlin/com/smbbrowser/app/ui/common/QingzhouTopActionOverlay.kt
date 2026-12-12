package com.smbbrowser.app.ui.common

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.automirrored.rounded.ViewList
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarOutline
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.smbbrowser.app.AppRoute
import com.smbbrowser.app.data.model.BrowserViewMode
import com.smbbrowser.app.data.model.SortDirection
import com.smbbrowser.app.data.model.SortField
import com.smbbrowser.app.ui.browser.BrowserUiState
import kotlinx.coroutines.delay

/**
 * Floating top-right Dynamic Island action pill shared across Home, Devices, Settings, Shares, and Browser.
 * Decouples one-shot cold-start entrance from contextual search hide/show so toggling search never jumps.
 */
@Composable
fun QingzhouTopActionOverlay(
    currentRoute: AppRoute,
    chromeEntranceStarted: Boolean,
    showTopActionPill: Boolean,
    isSettingsSubPage: Boolean,
    activeTransferCount: Int,
    browserState: BrowserUiState?,
    isCurrentFolderFavorite: Boolean,
    hasSeenHomeFabHint: Boolean,
    onMarkHomeFabHintSeen: () -> Unit,
    onScanLan: () -> Unit,
    onAddServer: () -> Unit,
    onToggleBrowserFavorite: () -> Unit,
    onSelectSortField: (SortField) -> Unit,
    onToggleFoldersFirst: () -> Unit,
    onToggleViewMode: () -> Unit,
    onTriggerSearch: () -> Unit,
    onOpenTransfers: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val reduceMotion = LocalReduceMotion.current
    var deviceAddMenuExpanded by remember { mutableStateOf(false) }
    var browserSortMenuExpanded by remember { mutableStateOf(false) }

    LaunchedEffect(currentRoute) {
        if (currentRoute != AppRoute.DEVICES) deviceAddMenuExpanded = false
        if (currentRoute != AppRoute.BROWSER) browserSortMenuExpanded = false
    }

    val islandColdStart = remember { Animatable(if (reduceMotion) 1f else 0f) }
    LaunchedEffect(chromeEntranceStarted, reduceMotion) {
        if (reduceMotion) {
            islandColdStart.snapTo(1f)
        } else if (chromeEntranceStarted && islandColdStart.value < 1f) {
            delay(45L)
            islandColdStart.animateTo(
                targetValue = 1f,
                animationSpec = spring(dampingRatio = 0.86f, stiffness = 360f),
            )
        }
    }
    val islandDropPx = with(LocalDensity.current) { 18.dp.toPx() }

    Box(
        modifier = modifier
            .statusBarsPadding()
            .padding(top = 13.dp, end = 4.dp)
            .graphicsLayer {
                val p = islandColdStart.value.coerceIn(0f, 1f)
                alpha = p
                val s = 0.90f + 0.10f * p
                scaleX = s
                scaleY = s
                translationY = (1f - p) * (-islandDropPx)
            },
    ) {
        AnimatedVisibility(
            visible = showTopActionPill,
            enter = fadeIn(tween(if (reduceMotion) 60 else 170, easing = EmphasizedDecelerateEasing)),
            exit = fadeOut(tween(if (reduceMotion) 40 else 105)),
        ) {
            val pillExpandEnter = expandHorizontally(
                expandFrom = Alignment.End,
                animationSpec = if (reduceMotion) snap() else spring(dampingRatio = 0.96f, stiffness = 460f),
            ) + fadeIn(
                tween(
                    durationMillis = if (reduceMotion) 60 else 150,
                    delayMillis = if (reduceMotion) 0 else 20,
                    easing = EmphasizedDecelerateEasing,
                ),
            )
            val pillShrinkExit = shrinkHorizontally(
                shrinkTowards = Alignment.End,
                animationSpec = if (reduceMotion) snap() else spring(dampingRatio = 0.96f, stiffness = 500f),
            ) + fadeOut(tween(if (reduceMotion) 50 else 100))

            val showSearchSlot = when (currentRoute) {
                AppRoute.HOME, AppRoute.DEVICES -> true
                AppRoute.SETTINGS -> !isSettingsSubPage
                AppRoute.BROWSER -> browserState != null
                else -> false
            }
            val showTransfersSlot = currentRoute in setOf(
                AppRoute.HOME,
                AppRoute.DEVICES,
                AppRoute.SHARES,
                AppRoute.BROWSER,
            )

            AiryTopActionPill {
                // Slot 1 (Devices only): Add / Scan LAN
                AnimatedVisibility(
                    visible = currentRoute == AppRoute.DEVICES,
                    enter = pillExpandEnter,
                    exit = pillShrinkExit,
                ) {
                    Box {
                        val addRotation by animateFloatAsState(
                            targetValue = if (deviceAddMenuExpanded) 45f else 0f,
                            animationSpec = if (reduceMotion) snap() else spring(dampingRatio = 0.80f, stiffness = 460f),
                            label = "device_add_rotation",
                        )
                        AiryPillActionButton(
                            onClick = {
                                if (!hasSeenHomeFabHint) {
                                    onMarkHomeFabHintSeen()
                                }
                                deviceAddMenuExpanded = !deviceAddMenuExpanded
                            },
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = "添加或扫描设备",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier
                                    .size(21.dp)
                                    .graphicsLayer { rotationZ = addRotation },
                            )
                        }
                        QingzhouDropdownMenu(
                            expanded = deviceAddMenuExpanded,
                            onDismissRequest = { deviceAddMenuExpanded = false },
                        ) {
                            QingzhouDropdownItem(
                                text = "扫描局域网设备",
                                leadingIcon = Icons.Rounded.Radar,
                                onClick = {
                                    deviceAddMenuExpanded = false
                                    onScanLan()
                                },
                            )
                            QingzhouDropdownItem(
                                text = "手动添加服务器",
                                leadingIcon = Icons.Rounded.Dns,
                                onClick = {
                                    deviceAddMenuExpanded = false
                                    onAddServer()
                                },
                            )
                        }
                    }
                }

                // Slot 2 (Browser only): Favorite / Sort / View Mode
                AnimatedVisibility(
                    visible = currentRoute == AppRoute.BROWSER && browserState != null,
                    enter = pillExpandEnter,
                    exit = pillShrinkExit,
                ) {
                    if (browserState != null) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            AiryPillActionButton(
                                onClick = onToggleBrowserFavorite,
                                width = 38.dp,
                            ) {
                                Icon(
                                    imageVector = if (isCurrentFolderFavorite) Icons.Rounded.Star else Icons.Rounded.StarOutline,
                                    contentDescription = if (isCurrentFolderFavorite) "取消收藏目录" else "收藏当前目录",
                                    tint = if (isCurrentFolderFavorite) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                            Box {
                                AiryPillActionButton(
                                    onClick = { browserSortMenuExpanded = true },
                                    width = 38.dp,
                                ) {
                                    Icon(Icons.AutoMirrored.Rounded.Sort, contentDescription = "排序", modifier = Modifier.size(20.dp))
                                }
                                QingzhouDropdownMenu(
                                    expanded = browserSortMenuExpanded,
                                    onDismissRequest = { browserSortMenuExpanded = false },
                                ) {
                                    SortField.entries.forEach { field ->
                                        val isSelected = browserState.sortConfig.field == field
                                        val suffix = if (isSelected) {
                                            if (browserState.sortConfig.direction == SortDirection.ASC) " ↑" else " ↓"
                                        } else {
                                            ""
                                        }
                                        QingzhouDropdownItem(
                                            text = "${field.label}$suffix",
                                            selected = isSelected,
                                            onClick = {
                                                onSelectSortField(field)
                                                browserSortMenuExpanded = false
                                            },
                                        )
                                    }
                                    QingzhouDropdownDivider()
                                    QingzhouDropdownItem(
                                        text = "文件夹优先",
                                        selected = browserState.sortConfig.foldersFirst,
                                        onClick = {
                                            onToggleFoldersFirst()
                                            browserSortMenuExpanded = false
                                        },
                                    )
                                }
                            }
                            AiryPillActionButton(
                                onClick = onToggleViewMode,
                                width = 38.dp,
                            ) {
                                Icon(
                                    imageVector = if (browserState.viewMode == BrowserViewMode.LIST) {
                                        Icons.Rounded.GridView
                                    } else {
                                        Icons.AutoMirrored.Rounded.ViewList
                                    },
                                    contentDescription = "切换视图",
                                    modifier = Modifier.size(19.dp),
                                )
                            }
                        }
                    }
                }

                // Anchored Slot A (Home / Devices / Settings root / Browser): Contextual Search
                AnimatedVisibility(
                    visible = showSearchSlot,
                    enter = pillExpandEnter,
                    exit = pillShrinkExit,
                ) {
                    AiryPillActionButton(
                        onClick = onTriggerSearch,
                        width = if (currentRoute == AppRoute.BROWSER) 38.dp else 42.dp,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = when (currentRoute) {
                                AppRoute.DEVICES -> "搜索设备"
                                AppRoute.SETTINGS -> "搜索设置"
                                else -> "搜索文件"
                            },
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }

                // Anchored Slot B (Home / Devices / Shares / Browser): Transfers Panel
                AnimatedVisibility(
                    visible = showTransfersSlot,
                    enter = pillExpandEnter,
                    exit = pillShrinkExit,
                ) {
                    AiryPillActionButton(
                        onClick = onOpenTransfers,
                        width = if (currentRoute == AppRoute.BROWSER) 38.dp else 42.dp,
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
        }
    }
}
