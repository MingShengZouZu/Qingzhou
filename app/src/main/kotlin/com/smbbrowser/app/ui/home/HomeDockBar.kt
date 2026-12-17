package com.smbbrowser.app.ui.home

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.smbbrowser.app.HomeTab
import com.smbbrowser.app.ui.common.LocalReduceMotion
import com.smbbrowser.app.ui.common.QingzhouIcons
import com.smbbrowser.app.ui.theme.LocalQingzhouGlass
import kotlin.math.roundToInt

/**
 * Fluid floating Dock bar with continuous spring-gliding indicator, long-press
 * scrubbing with haptics, and tactile press/lift icon scaling.
 * Asymmetric Day / Night liquid glass:
 * - Day: sunlit snow-crystal dock with sculpted ceramic ink-indigo active pill.
 * - Night: smoked obsidian crystal dock with moonlit sapphire glass pill,
 *   bottom starlight light-well glow, and luminous indicator filament.
 */
@Composable
fun QingzhouFloatingDock(
    activeTab: HomeTab,
    onSelectTab: (HomeTab) -> Unit,
    showSettingsBadge: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val g = LocalQingzhouGlass.current
    val isDark = g.isDark
    val reduceMotion = LocalReduceMotion.current
    val slotWidth = 84.dp
    val slotGap = 6.dp
    val pillHeight = 48.dp

    val activeIndex = HomeTab.entries.indexOf(activeTab).coerceAtLeast(0)
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current
    val currentActiveTab by rememberUpdatedState(activeTab)
    val currentOnSelectTab by rememberUpdatedState(onSelectTab)
    val slotWidthPx = with(density) { slotWidth.toPx() }
    val slotStridePx = with(density) { (slotWidth + slotGap).toPx() }
    val maxIndicatorPx = slotStridePx * (HomeTab.entries.size - 1)

    var isScrubbing by remember { mutableStateOf(false) }
    var scrubOffsetPx by remember { mutableFloatStateOf(slotStridePx * activeIndex) }

    val indicatorOffsetPx by animateFloatAsState(
        targetValue = if (isScrubbing) scrubOffsetPx else slotStridePx * activeIndex,
        animationSpec = if (reduceMotion || isScrubbing) snap() else spring(
            dampingRatio = 0.74f,
            stiffness = 400f,
        ),
        label = "dock_sliding_pill_x",
    )
    val pillScrubScale by animateFloatAsState(
        targetValue = if (!reduceMotion && isScrubbing) 1.07f else 1f,
        animationSpec = if (reduceMotion) snap() else spring(dampingRatio = 0.72f, stiffness = 420f),
        label = "dock_pill_scrub_scale",
    )

    val dockShape = CircleShape
    val shadowBaseColor = if (isDark) Color.Black else Color(0xFF142842)
    val dockFillBrush = Brush.verticalGradient(listOf(g.dockTop, g.dockBottom))
    val dockRimBrush = Brush.linearGradient(listOf(g.rimStart, g.rimMid, g.rimEnd))

    Box(
        modifier = modifier.padding(horizontal = 6.dp, vertical = 5.dp),
    ) {
        Box(
            modifier = Modifier
                .drawBehind {
                    val corner = CornerRadius(size.height / 2f, size.height / 2f)
                    val spread = 3.dp.toPx()
                    val offsetY = 3.dp.toPx()
                    drawRoundRect(
                        color = shadowBaseColor.copy(alpha = if (isDark) 0.34f else 0.08f),
                        topLeft = Offset(-spread, offsetY - spread * 0.35f),
                        size = Size(size.width + spread * 2f, size.height + spread * 1.2f),
                        cornerRadius = CornerRadius(corner.x + spread, corner.y + spread),
                    )
                }
                .clip(dockShape)
                .background(dockFillBrush, dockShape)
                .drawWithContent {
                    drawContent()
                    val inset = size.width * 0.14f
                    drawLine(
                        brush = Brush.horizontalGradient(
                            colors = listOf(Color.Transparent, g.topSheen, Color.Transparent),
                            startX = inset,
                            endX = size.width - inset,
                        ),
                        start = Offset(inset, 0.8.dp.toPx()),
                        end = Offset(size.width - inset, 0.8.dp.toPx()),
                        strokeWidth = 0.9.dp.toPx(),
                    )
                }
                .border(width = 0.85.dp, brush = dockRimBrush, shape = dockShape),
        ) {
            Box(
                modifier = Modifier
                    .padding(horizontal = 8.dp, vertical = 7.dp)
                    .pointerInput(slotStridePx, slotWidthPx, maxIndicatorPx) {
                        var fingerX = 0f
                        detectDragGesturesAfterLongPress(
                            onDragStart = { startOffset ->
                                isScrubbing = true
                                fingerX = startOffset.x
                                scrubOffsetPx = (fingerX - slotWidthPx * 0.5f).coerceIn(0f, maxIndicatorPx)
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                val targetIdx = (fingerX / slotStridePx).toInt().coerceIn(0, HomeTab.entries.lastIndex)
                                val targetTab = HomeTab.entries[targetIdx]
                                if (targetTab != currentActiveTab) {
                                    currentOnSelectTab(targetTab)
                                }
                            },
                            onDrag = { change, dragAmount ->
                                change.consume()
                                fingerX += dragAmount.x
                                scrubOffsetPx = (fingerX - slotWidthPx * 0.5f).coerceIn(0f, maxIndicatorPx)
                                val targetIdx = (fingerX / slotStridePx).toInt().coerceIn(0, HomeTab.entries.lastIndex)
                                val targetTab = HomeTab.entries[targetIdx]
                                if (targetTab != currentActiveTab) {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    currentOnSelectTab(targetTab)
                                }
                            },
                            onDragEnd = { isScrubbing = false },
                            onDragCancel = { isScrubbing = false },
                        )
                    },
            ) {
                // Continuous spring-gliding liquid capsule indicator (asymmetric Day vs Night)
                val pillFillBrush = if (isDark) {
                    Brush.verticalGradient(
                        colors = listOf(
                            g.dockIndicatorFill.copy(alpha = if (isScrubbing) 0.28f else 0.18f),
                            g.dockIndicatorFill.copy(alpha = 0.09f),
                        ),
                    )
                } else {
                    Brush.verticalGradient(listOf(g.primaryBtnTop, g.primaryBtnBottom))
                }
                Box(
                    modifier = Modifier
                        .offset { IntOffset(indicatorOffsetPx.roundToInt(), 0) }
                        .width(slotWidth)
                        .height(pillHeight)
                        .graphicsLayer {
                            scaleX = pillScrubScale
                            scaleY = pillScrubScale
                        }
                        .clip(CircleShape)
                        .background(pillFillBrush, CircleShape)
                        .drawBehind {
                            if (isDark) {
                                // Night starlight light-well glow rising from bottom arc of the active slot
                                drawCircle(
                                    brush = Brush.radialGradient(
                                        colors = listOf(g.dockIndicatorGlow, Color.Transparent),
                                        center = Offset(size.width * 0.5f, size.height * 1.05f),
                                        radius = size.width * 0.52f,
                                    ),
                                    radius = size.width * 0.52f,
                                    center = Offset(size.width * 0.5f, size.height * 1.05f),
                                )
                            }
                        }
                        .drawWithContent {
                            drawContent()
                            if (isDark) {
                                // Crisp glowing starlight filament bar along bottom center
                                val barW = 22.dp.toPx()
                                val barH = 2.4.dp.toPx()
                                drawRoundRect(
                                    color = Color(0xFFA8D8FF),
                                    topLeft = Offset((size.width - barW) / 2f, size.height - barH - 2.dp.toPx()),
                                    size = Size(barW, barH),
                                    cornerRadius = CornerRadius(barH / 2f, barH / 2f),
                                )
                            } else {
                                val inset = size.width * 0.18f
                                drawLine(
                                    brush = Brush.horizontalGradient(
                                        colors = listOf(Color.Transparent, Color.White.copy(alpha = 0.34f), Color.Transparent),
                                        startX = inset,
                                        endX = size.width - inset,
                                    ),
                                    start = Offset(inset, 0.9.dp.toPx()),
                                    end = Offset(size.width - inset, 0.9.dp.toPx()),
                                    strokeWidth = 0.9.dp.toPx(),
                                )
                            }
                        }
                        .border(
                            width = if (isDark) 0.85.dp else 0.7.dp,
                            color = if (isScrubbing && isDark) Color(0x70A8D8FF) else g.dockIndicatorBorder,
                            shape = CircleShape,
                        ),
                )

                Row(
                    horizontalArrangement = Arrangement.spacedBy(slotGap),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    HomeTab.entries.forEach { tab ->
                        val selected = tab == activeTab
                        val interactionSource = remember { MutableInteractionSource() }
                        val pressed by interactionSource.collectIsPressedAsState()

                        val contentColor by animateColorAsState(
                            targetValue = if (selected) g.dockActiveContent else g.dockInactiveContent,
                            animationSpec = spring(stiffness = 400f),
                            label = "dock_fg_${tab.name}",
                        )
                        val scale by animateFloatAsState(
                            targetValue = when {
                                reduceMotion -> 1f
                                pressed -> 0.90f
                                selected -> 1.04f
                                else -> 1f
                            },
                            animationSpec = if (reduceMotion) snap() else spring(
                                dampingRatio = 0.68f,
                                stiffness = 460f,
                            ),
                            label = "dock_scale_${tab.name}",
                        )
                        val liftY by animateDpAsState(
                            targetValue = if (!reduceMotion && selected) (-1.5).dp else 0.dp,
                            animationSpec = if (reduceMotion) snap() else spring(
                                dampingRatio = 0.72f,
                                stiffness = 420f,
                            ),
                            label = "dock_lift_${tab.name}",
                        )

                        val icon = when (tab) {
                            HomeTab.HOME -> if (selected) QingzhouIcons.HomeActive else QingzhouIcons.Home
                            HomeTab.DEVICES -> if (selected) QingzhouIcons.ServerActive else QingzhouIcons.Server
                            HomeTab.SETTINGS -> if (selected) QingzhouIcons.SettingsActive else QingzhouIcons.Settings
                        }

                        Box(
                            modifier = Modifier
                                .width(slotWidth)
                                .height(pillHeight)
                                .clip(CircleShape)
                                .clickable(
                                    interactionSource = interactionSource,
                                    indication = LocalIndication.current,
                                ) { onSelectTab(tab) },
                            contentAlignment = Alignment.Center,
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center,
                                modifier = Modifier.graphicsLayer {
                                    scaleX = scale
                                    scaleY = scale
                                    translationY = liftY.toPx()
                                },
                            ) {
                                Box {
                                    Icon(
                                        imageVector = icon,
                                        contentDescription = tab.label,
                                        tint = contentColor,
                                        modifier = Modifier.size(21.dp),
                                    )
                                    if (tab == HomeTab.SETTINGS && showSettingsBadge) {
                                        Box(
                                            modifier = Modifier
                                                .align(Alignment.TopEnd)
                                                .offset(x = 3.dp, y = (-1).dp)
                                                .size(7.dp)
                                                .clip(CircleShape)
                                                .background(Color(0xFFE0526C)),
                                        )
                                    }
                                }
                                Spacer(Modifier.height(1.5.dp))
                                Text(
                                    text = tab.label,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                    ),
                                    color = contentColor,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

enum class QuickMediaType(val label: String) {
    PHOTOS("图片"),
    VIDEOS("视频"),
    DOCUMENTS("文档"),
    AUDIO("音频"),
}

/**
 * Clean 1.7dp Duotone Glass vector emblem for the 4 Home aggregation categories
 * (Photos / Videos / Documents / Audio) — no nested box-in-box clutter.
 */
@Composable
fun QuickMediaDuotoneIcon(
    type: QuickMediaType,
    modifier: Modifier = Modifier.size(28.dp),
) {
    val g = LocalQingzhouGlass.current
    val accent = categoryAccentColor(type, g.isDark)
    val vec = when (type) {
        QuickMediaType.PHOTOS -> QingzhouIcons.Image
        QuickMediaType.VIDEOS -> QingzhouIcons.Video
        QuickMediaType.DOCUMENTS -> QingzhouIcons.Document
        QuickMediaType.AUDIO -> QingzhouIcons.Audio
    }
    Box(
        modifier = modifier,
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = vec,
            contentDescription = null,
            tint = accent,
            modifier = Modifier.size(26.dp),
        )
    }
}
