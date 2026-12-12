package com.smbbrowser.app.ui.home

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Dns
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import com.smbbrowser.app.HomeTab
import com.smbbrowser.app.ui.common.LocalReduceMotion

/**
 * Fluid floating macOS/ColorOS-inspired Dock bar with a continuous spring-gliding
 * tinted pill indicator, semantic per-tab accents, and tactile press/lift physics.
 */
@Composable
fun QingzhouFloatingDock(
    activeTab: HomeTab,
    onSelectTab: (HomeTab) -> Unit,
    showSettingsBadge: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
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

    val activeAccent = MaterialTheme.colorScheme.primary
    val pillFill by animateColorAsState(
        targetValue = activeAccent.copy(alpha = if (isDark) 0.22f else 0.12f),
        animationSpec = spring(stiffness = 360f),
        label = "dock_pill_fill",
    )

    val dockShape = CircleShape
    val shadowBaseColor = if (isDark) Color.Black else Color(0xFF0F172A)
    val rimBrush = remember(isDark) {
        Brush.verticalGradient(
            colors = if (isDark) {
                listOf(Color.White.copy(alpha = 0.22f), Color.White.copy(alpha = 0.06f))
            } else {
                listOf(Color.White.copy(alpha = 0.95f), Color(0xFFC5D0E4).copy(alpha = 0.55f))
            },
        )
    }

    // Reserve outer shadow room INSIDE layout bounds so AnimatedVisibility's
    // offscreen fade/scale layer never clips the rounded shadow into a rectangle.
    Box(
        modifier = modifier.padding(horizontal = 6.dp, vertical = 5.dp),
    ) {
    Surface(
        modifier = Modifier.drawBehind {
            val corner = CornerRadius(size.height / 2f, size.height / 2f)
            val spread = 2.5.dp.toPx()
            val offsetY = 2.5.dp.toPx()
            drawRoundRect(
                color = shadowBaseColor.copy(alpha = if (isDark) 0.22f else 0.06f),
                topLeft = Offset(-spread, offsetY - spread * 0.35f),
                size = Size(size.width + spread * 2f, size.height + spread * 1.2f),
                cornerRadius = CornerRadius(corner.x + spread, corner.y + spread),
            )
        },
        shape = dockShape,
        color = MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = if (isDark) 0.84f else 0.88f),
        border = BorderStroke(width = 0.7.dp, brush = rimBrush),
        shadowElevation = 0.dp,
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
            // Continuous spring-gliding liquid capsule indicator with subtle specular hairline
            val pillBorderAlpha = if (isScrubbing) {
                if (isDark) 0.46f else 0.34f
            } else {
                if (isDark) 0.28f else 0.18f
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
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                pillFill.copy(alpha = (pillFill.alpha * 1.22f).coerceAtMost(0.32f)),
                                pillFill.copy(alpha = pillFill.alpha * 0.78f),
                            ),
                        ),
                    )
                    .border(0.6.dp, activeAccent.copy(alpha = pillBorderAlpha), CircleShape),
            )

            Row(
                horizontalArrangement = Arrangement.spacedBy(slotGap),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                HomeTab.entries.forEach { tab ->
                    val selected = tab == activeTab
                    val interactionSource = remember { MutableInteractionSource() }
                    val pressed by interactionSource.collectIsPressedAsState()

                    val tabAccent = MaterialTheme.colorScheme.primary
                    val contentColor by animateColorAsState(
                        targetValue = if (selected) {
                            tabAccent
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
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
                        HomeTab.HOME -> if (selected) Icons.Rounded.Home else Icons.Outlined.Home
                        HomeTab.DEVICES -> if (selected) Icons.Rounded.Dns else Icons.Outlined.Dns
                        HomeTab.SETTINGS -> if (selected) Icons.Rounded.Settings else Icons.Outlined.Settings
                    }

                    Box(
                        modifier = Modifier
                            .width(slotWidth)
                            .height(pillHeight)
                            .clip(CircleShape)
                            .clickable(
                                interactionSource = interactionSource,
                                indication = androidx.compose.foundation.LocalIndication.current,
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
                                            .background(Color(0xFFEF4444)),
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
 * Flagship-grade layered squircle icons for the 4 Home aggregation categories
 * (Photos / Videos / Documents / Audio), featuring soft jewel gradients, subtle
 * glass inner rim highlights, and sculpted multi-layer emblems for Light & Dark themes.
 */
@Composable
fun QuickMediaDuotoneIcon(
    type: QuickMediaType,
    modifier: Modifier = Modifier.size(44.dp),
) {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val corner = CornerRadius(w * 0.32f, h * 0.32f)

        val palette = when (type) {
            QuickMediaType.PHOTOS -> IconPalette(
                bgTop = if (isDark) Color(0xFF065F46).copy(alpha = 0.55f) else Color(0xFFD1FAE5),
                bgBottom = if (isDark) Color(0xFF0E7490).copy(alpha = 0.42f) else Color(0xFFE0F7FA),
                primaryStart = if (isDark) Color(0xFF34D399) else Color(0xFF10B981),
                primaryEnd = if (isDark) Color(0xFF06B6D4) else Color(0xFF059669),
                secondary = if (isDark) Color(0xFF2DD4BF).copy(alpha = 0.48f) else Color(0xFF34D399).copy(alpha = 0.45f),
                accent = if (isDark) Color(0xFFFCD34D) else Color(0xFFF59E0B),
            )
            QuickMediaType.VIDEOS -> IconPalette(
                bgTop = if (isDark) Color(0xFF9F1239).copy(alpha = 0.52f) else Color(0xFFFFE4E6),
                bgBottom = if (isDark) Color(0xFF9A3412).copy(alpha = 0.40f) else Color(0xFFFFEDD5),
                primaryStart = if (isDark) Color(0xFFFB7185) else Color(0xFFF43F5E),
                primaryEnd = if (isDark) Color(0xFFFB923C) else Color(0xFFEA580C),
                secondary = if (isDark) Color(0xFFFDA4AF).copy(alpha = 0.32f) else Color(0xFFFB7185).copy(alpha = 0.24f),
                accent = if (isDark) Color(0xFFFDE047) else Color(0xFFFFFFFF),
            )
            QuickMediaType.DOCUMENTS -> IconPalette(
                bgTop = if (isDark) Color(0xFF1E3A8A).copy(alpha = 0.56f) else Color(0xFFDBEAFE),
                bgBottom = if (isDark) Color(0xFF075985).copy(alpha = 0.42f) else Color(0xFFE0F2FE),
                primaryStart = if (isDark) Color(0xFF60A5FA) else Color(0xFF3B82F6),
                primaryEnd = if (isDark) Color(0xFF38BDF8) else Color(0xFF1D4ED8),
                secondary = if (isDark) Color(0xFF38BDF8).copy(alpha = 0.42f) else Color(0xFF60A5FA).copy(alpha = 0.36f),
                accent = if (isDark) Color(0xFFE0F2FE) else Color(0xFFFFFFFF),
            )
            QuickMediaType.AUDIO -> IconPalette(
                bgTop = if (isDark) Color(0xFF4C1D95).copy(alpha = 0.56f) else Color(0xFFEDE9FE),
                bgBottom = if (isDark) Color(0xFF831843).copy(alpha = 0.42f) else Color(0xFFFCE7F3),
                primaryStart = if (isDark) Color(0xFFA78BFA) else Color(0xFF8B5CF6),
                primaryEnd = if (isDark) Color(0xFFF472B6) else Color(0xFFDB2777),
                secondary = if (isDark) Color(0xFFC084FC).copy(alpha = 0.36f) else Color(0xFFA855F7).copy(alpha = 0.24f),
                accent = if (isDark) Color(0xFFFBCFE8) else Color(0xFFEC4899),
            )
        }

        // 1. Soft luminous gradient squircle base
        drawRoundRect(
            brush = Brush.linearGradient(
                colors = listOf(palette.bgTop, palette.bgBottom),
                start = Offset(0f, 0f),
                end = Offset(w, h),
            ),
            topLeft = Offset.Zero,
            size = Size(w, h),
            cornerRadius = corner,
        )
        // 2. Subtle inner radial glow for depth
        drawRoundRect(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color.White.copy(alpha = if (isDark) 0.10f else 0.48f),
                    Color.Transparent,
                ),
                center = Offset(w * 0.25f, h * 0.18f),
                radius = w * 0.72f,
            ),
            topLeft = Offset.Zero,
            size = Size(w, h),
            cornerRadius = corner,
        )
        // 3. Delicate hairline border rim
        drawRoundRect(
            color = palette.primaryStart.copy(alpha = if (isDark) 0.30f else 0.20f),
            topLeft = Offset(0.8f, 0.8f),
            size = Size(w - 1.6f, h - 1.6f),
            cornerRadius = corner,
            style = Stroke(width = 1.2f),
        )

        val pad = w * 0.18f
        val iw = w - pad * 2f
        val ih = h - pad * 2f
        fun px(x: Float) = pad + iw * x
        fun py(y: Float) = pad + ih * y

        val primaryBrush = Brush.linearGradient(
            colors = listOf(palette.primaryStart, palette.primaryEnd),
            start = Offset(px(0.1f), py(0.1f)),
            end = Offset(px(0.9f), py(0.9f)),
        )

        when (type) {
            QuickMediaType.PHOTOS -> {
                // Soft rounded landscape frame backdrop
                drawRoundRect(
                    color = palette.primaryStart.copy(alpha = if (isDark) 0.16f else 0.12f),
                    topLeft = Offset(px(0.06f), py(0.14f)),
                    size = Size(iw * 0.88f, ih * 0.72f),
                    cornerRadius = CornerRadius(iw * 0.22f, iw * 0.22f),
                )
                // Warm golden sun + soft halo
                drawCircle(
                    color = palette.accent.copy(alpha = 0.28f),
                    radius = iw * 0.16f,
                    center = Offset(px(0.71f), py(0.32f)),
                )
                drawCircle(
                    color = palette.accent,
                    radius = iw * 0.105f,
                    center = Offset(px(0.71f), py(0.32f)),
                )
                // Back secondary peak
                val backPeak = Path().apply {
                    moveTo(px(0.42f), py(0.82f))
                    lineTo(px(0.67f), py(0.48f))
                    quadraticTo(px(0.71f), py(0.43f), px(0.75f), py(0.48f))
                    lineTo(px(0.92f), py(0.78f))
                    quadraticTo(px(0.93f), py(0.82f), px(0.88f), py(0.82f))
                    close()
                }
                drawPath(backPeak, color = palette.secondary)
                // Main sculpted emerald-teal mountain
                val mainPeak = Path().apply {
                    moveTo(px(0.12f), py(0.82f))
                    quadraticTo(px(0.07f), py(0.82f), px(0.09f), py(0.77f))
                    lineTo(px(0.35f), py(0.31f))
                    quadraticTo(px(0.39f), py(0.24f), px(0.43f), py(0.31f))
                    lineTo(px(0.69f), py(0.77f))
                    quadraticTo(px(0.71f), py(0.82f), px(0.66f), py(0.82f))
                    close()
                }
                drawPath(mainPeak, brush = primaryBrush)
            }

            QuickMediaType.VIDEOS -> {
                // Soft layered cinema frame
                drawRoundRect(
                    color = palette.secondary,
                    topLeft = Offset(px(0.04f), py(0.14f)),
                    size = Size(iw * 0.92f, ih * 0.72f),
                    cornerRadius = CornerRadius(iw * 0.24f, iw * 0.24f),
                )
                // Vibrant gradient cinema screen pill
                drawRoundRect(
                    brush = primaryBrush,
                    topLeft = Offset(px(0.10f), py(0.20f)),
                    size = Size(iw * 0.80f, ih * 0.60f),
                    cornerRadius = CornerRadius(iw * 0.20f, iw * 0.20f),
                )
                // Crisp rounded white play triangle centered optically
                val playTri = Path().apply {
                    moveTo(px(0.43f), py(0.37f))
                    lineTo(px(0.65f), py(0.50f))
                    lineTo(px(0.43f), py(0.63f))
                    close()
                }
                drawPath(
                    path = playTri,
                    color = Color.White,
                )
                drawPath(
                    path = playTri,
                    color = Color.White,
                    style = Stroke(width = iw * 0.06f, join = StrokeJoin.Round, cap = StrokeCap.Round),
                )
            }

            QuickMediaType.DOCUMENTS -> {
                // Offset translucent back sheet for layered depth
                drawRoundRect(
                    color = palette.secondary,
                    topLeft = Offset(px(0.30f), py(0.20f)),
                    size = Size(iw * 0.58f, ih * 0.68f),
                    cornerRadius = CornerRadius(iw * 0.16f, iw * 0.16f),
                )
                // Sculpted front document sheet
                drawRoundRect(
                    brush = primaryBrush,
                    topLeft = Offset(px(0.12f), py(0.12f)),
                    size = Size(iw * 0.60f, ih * 0.76f),
                    cornerRadius = CornerRadius(iw * 0.16f, iw * 0.16f),
                )
                // Crisp rounded luminous text bars
                val barStroke = (iw * 0.085f).coerceAtLeast(2.2f)
                drawLine(
                    color = palette.accent,
                    start = Offset(px(0.25f), py(0.38f)),
                    end = Offset(px(0.58f), py(0.38f)),
                    strokeWidth = barStroke,
                    cap = StrokeCap.Round,
                )
                drawLine(
                    color = palette.accent.copy(alpha = 0.88f),
                    start = Offset(px(0.25f), py(0.54f)),
                    end = Offset(px(0.54f), py(0.54f)),
                    strokeWidth = barStroke,
                    cap = StrokeCap.Round,
                )
                drawLine(
                    color = palette.accent.copy(alpha = 0.70f),
                    start = Offset(px(0.25f), py(0.70f)),
                    end = Offset(px(0.43f), py(0.70f)),
                    strokeWidth = barStroke,
                    cap = StrokeCap.Round,
                )
            }

            QuickMediaType.AUDIO -> {
                // Soft vinyl/aura halo behind note
                drawCircle(
                    color = palette.secondary,
                    radius = iw * 0.42f,
                    center = Offset(px(0.50f), py(0.52f)),
                )
                // Solid gradient top beam
                val beam = Path().apply {
                    moveTo(px(0.35f), py(0.21f))
                    lineTo(px(0.80f), py(0.12f))
                    lineTo(px(0.80f), py(0.29f))
                    lineTo(px(0.35f), py(0.38f))
                    close()
                }
                drawPath(beam, brush = primaryBrush)
                // Crisp stems
                val stemStroke = (iw * 0.095f).coerceAtLeast(2.4f)
                drawLine(
                    brush = primaryBrush,
                    start = Offset(px(0.38f), py(0.26f)),
                    end = Offset(px(0.38f), py(0.72f)),
                    strokeWidth = stemStroke,
                    cap = StrokeCap.Round,
                )
                drawLine(
                    brush = primaryBrush,
                    start = Offset(px(0.77f), py(0.18f)),
                    end = Offset(px(0.77f), py(0.63f)),
                    strokeWidth = stemStroke,
                    cap = StrokeCap.Round,
                )
                // Sculpted filled note heads with tiny highlight dot
                drawCircle(
                    brush = primaryBrush,
                    radius = iw * 0.14f,
                    center = Offset(px(0.28f), py(0.74f)),
                )
                drawCircle(
                    color = Color.White.copy(alpha = 0.35f),
                    radius = iw * 0.045f,
                    center = Offset(px(0.25f), py(0.71f)),
                )
                drawCircle(
                    brush = primaryBrush,
                    radius = iw * 0.14f,
                    center = Offset(px(0.67f), py(0.65f)),
                )
                drawCircle(
                    color = Color.White.copy(alpha = 0.35f),
                    radius = iw * 0.045f,
                    center = Offset(px(0.64f), py(0.62f)),
                )
            }
        }
    }
}

private data class IconPalette(
    val bgTop: Color,
    val bgBottom: Color,
    val primaryStart: Color,
    val primaryEnd: Color,
    val secondary: Color,
    val accent: Color,
)
