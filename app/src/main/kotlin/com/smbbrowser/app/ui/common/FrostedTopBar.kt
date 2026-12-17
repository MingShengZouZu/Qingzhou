package com.smbbrowser.app.ui.common

import android.os.Build
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.smbbrowser.app.ui.theme.LocalQingzhouGlass

/**
 * Global flag controlled by Settings -> 外观与动效 -> 减弱动态效果.
 * When true, GPU backdrop blur, infinite breathing/rotation animations, and bouncy springs
 * gracefully downgrade to crisp lightweight transitions for low-end devices.
 */
val LocalReduceMotion = compositionLocalOf { false }

/**
 * Edge-to-edge layout container whose [content] scrolls directly BEHIND [topBar].
 * When [isScrolled] is true, the top header region dynamically displays a real-time
 * GPU-blurred frosted glass capture of the content passing behind it (Android 12+),
 * with a silky translucent fade mask on all API levels.
 */
@Composable
fun FrostedTopBarScaffold(
    isScrolled: Boolean,
    topBarHeight: Dp = 64.dp,
    modifier: Modifier = Modifier,
    topBar: @Composable () -> Unit,
    floatingOverlay: @Composable () -> Unit = {},
    content: @Composable (topContentPadding: Dp) -> Unit,
) {
    val reduceMotion = LocalReduceMotion.current
    val glass = LocalQingzhouGlass.current
    val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val totalHeaderHeight = statusBarTop + topBarHeight
    val featherExtension = 48.dp
    val totalBlurHeight = totalHeaderHeight + featherExtension
    val headerFraction = (totalHeaderHeight.value / totalBlurHeight.value).coerceIn(0.55f, 0.85f)
    val contentLayer: GraphicsLayer = rememberGraphicsLayer()
    val frostAlphaState = animateFloatAsState(
        targetValue = if (isScrolled) 1f else 0f,
        animationSpec = tween(durationMillis = if (reduceMotion) 80 else 220),
        label = "frosted_top_bar_alpha",
    )
    val baseBg = MaterialTheme.colorScheme.background
    val canBlur = !reduceMotion && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val blurFadeMask = remember(headerFraction) { buildBlurFadeMask(headerFraction) }
    val scrimBrush = remember(baseBg, glass.isDark, canBlur, headerFraction) {
        buildFrostedScrimBrush(baseBg, glass.isDark, canBlur, headerFraction)
    }
    val frostSheenBrush = remember(glass.isDark, headerFraction) {
        buildFrostSheenBrush(glass.isDark, headerFraction)
    }

    Box(modifier = modifier.fillMaxSize()) {
        // 1. Main scrollable content: read frostAlphaState ONLY in draw phase (zero recomposition
        //    on scroll start/stop, and zero offscreen GraphicsLayer copy when at rest).
        Box(
            modifier = Modifier
                .fillMaxSize()
                .drawWithContent {
                    if (canBlur && frostAlphaState.value > 0.01f) {
                        contentLayer.record {
                            this@drawWithContent.drawContent()
                        }
                        drawLayer(contentLayer)
                    } else {
                        drawContent()
                    }
                },
        ) {
            content(totalHeaderHeight)
        }

        // 2. Real-time frosted blur backdrop (permanently mounted, alpha driven purely in draw phase)
        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .height(totalBlurHeight)
                .clipToBounds(),
        ) {
            if (canBlur) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            val a = frostAlphaState.value
                            compositingStrategy = if (a > 0.01f) CompositingStrategy.Offscreen else CompositingStrategy.Auto
                            alpha = a
                        }
                        .drawWithContent {
                            if (frostAlphaState.value > 0.01f) {
                                drawContent()
                                drawRect(
                                    brush = blurFadeMask,
                                    blendMode = BlendMode.DstIn,
                                )
                            }
                        },
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .blur(
                                radius = 30.dp,
                                edgeTreatment = BlurredEdgeTreatment.Unbounded,
                            )
                            .drawBehind {
                                if (frostAlphaState.value > 0.01f) {
                                    drawLayer(contentLayer)
                                }
                            },
                    )
                }
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .drawBehind {
                        val a = frostAlphaState.value
                        if (a > 0.005f) {
                            drawRect(brush = scrimBrush, alpha = a)
                            if (canBlur) {
                                drawRect(brush = frostSheenBrush, alpha = a)
                            }
                        }
                    },
            )
        }

        // 3. Always-transparent TopAppBar floating cleanly above the frosted glass
        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth(),
        ) {
            topBar()
        }

        // 4. Optional floating overlays (FAB, etc.)
        floatingOverlay()
    }
}

private fun buildBlurFadeMask(headerFraction: Float): Brush {
    val fullStop = (headerFraction * 0.96f).coerceIn(0.45f, 0.82f)
    val tailSpan = 1f - fullStop
    return Brush.verticalGradient(
        colorStops = arrayOf(
            0.00f to Color.Black,
            fullStop to Color.Black,
            (fullStop + tailSpan * 0.28f) to Color.Black.copy(alpha = 0.78f),
            (fullStop + tailSpan * 0.56f) to Color.Black.copy(alpha = 0.36f),
            (fullStop + tailSpan * 0.80f) to Color.Black.copy(alpha = 0.10f),
            (fullStop + tailSpan * 0.94f) to Color.Black.copy(alpha = 0.02f),
            1.00f to Color.Transparent,
        ),
    )
}

private fun buildFrostedScrimBrush(
    baseBg: Color,
    isDark: Boolean,
    canBlur: Boolean,
    headerFraction: Float,
): Brush {
    val fullStop = (headerFraction * 0.94f).coerceIn(0.45f, 0.82f)
    val tailSpan = 1f - fullStop
    val frostTint = if (isDark) Color(0xFF0A101D) else Color(0xFFF7FAFF)
    val topScrim = if (!canBlur) 0.94f else if (isDark) 0.54f else 0.58f
    val midScrim = if (!canBlur) 0.82f else if (isDark) 0.44f else 0.48f
    val lowScrim = if (!canBlur) 0.42f else if (isDark) 0.20f else 0.22f
    val tailScrim = if (!canBlur) 0.10f else if (isDark) 0.045f else 0.055f
    return Brush.verticalGradient(
        colorStops = arrayOf(
            0.00f to frostTint.copy(alpha = topScrim),
            fullStop to frostTint.copy(alpha = midScrim),
            (fullStop + tailSpan * 0.48f) to baseBg.copy(alpha = lowScrim),
            (fullStop + tailSpan * 0.80f) to baseBg.copy(alpha = tailScrim),
            1.00f to Color.Transparent,
        ),
    )
}

private fun buildFrostSheenBrush(
    isDark: Boolean,
    headerFraction: Float,
): Brush {
    val sheenColor = if (isDark) Color(0xFF9AC8FF) else Color.White
    val sheenAlpha = if (isDark) 0.075f else 0.24f
    return Brush.verticalGradient(
        colorStops = arrayOf(
            0.00f to sheenColor.copy(alpha = sheenAlpha),
            (headerFraction * 0.85f) to sheenColor.copy(alpha = sheenAlpha * 0.45f),
            1.00f to Color.Transparent,
        ),
    )
}

/**
 * Computes a continuous 0f..1f collapse progress for ColorOS / OPPO-style large titles.
 * Designed to be invoked inside draw-phase [graphicsLayer] blocks (zero recomposition per scroll pixel).
 */
fun LazyListState.largeTitleCollapseProgress(collapseRangePx: Float): Float {
    if (collapseRangePx <= 0f) return 0f
    return if (firstVisibleItemIndex > 0) 1f
    else (firstVisibleItemScrollOffset / collapseRangePx).coerceIn(0f, 1f)
}

fun LazyGridState.largeTitleCollapseProgress(collapseRangePx: Float): Float {
    if (collapseRangePx <= 0f) return 0f
    return if (firstVisibleItemIndex > 0) 1f
    else (firstVisibleItemScrollOffset / collapseRangePx).coerceIn(0f, 1f)
}

fun ScrollState.largeTitleCollapseProgress(collapseRangePx: Float): Float {
    if (collapseRangePx <= 0f) return 0f
    return (value / collapseRangePx).coerceIn(0f, 1f)
}

/**
 * Draw-phase modifier for compact TopAppBar titles that smoothly float in and settle
 * as the large scrolling title collapses into the top bar.
 */
fun Modifier.collapsingTopBarTitle(
    collapseProgressProvider: () -> Float,
): Modifier = this.graphicsLayer {
    val p = collapseProgressProvider().coerceIn(0f, 1f)
    val reveal = ((p - 0.42f) / 0.58f).coerceIn(0f, 1f)
    transformOrigin = TransformOrigin(0f, 0.5f)
    // Monotonically shrink into resting compact size (1.12 -> 1.0) so scrolling further
    // never makes the title bounce/enlarge back up, while keeping the smooth alpha fade-in.
    val s = 1.12f - 0.12f * reveal
    scaleX = s
    scaleY = s
    translationY = 6.dp.toPx() * (1f - reveal)
    alpha = reveal
}

/**
 * ColorOS / OPPO File Manager-inspired large title header placed as the first item in a
 * scrollable screen. Smoothly scales down and fades into the compact TopAppBar on scroll
 * with zero per-pixel recomposition.
 */
@Composable
fun CollapsingLargeTitleHeader(
    title: String,
    collapseProgressProvider: () -> Float,
    modifier: Modifier = Modifier,
    trailingContent: @Composable RowScope.() -> Unit = {},
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 2.dp, bottom = 8.dp)
            .graphicsLayer {
                val p = collapseProgressProvider().coerceIn(0f, 1f)
                transformOrigin = TransformOrigin(0f, 0.5f)
                val s = 1f - 0.22f * p
                scaleX = s
                scaleY = s
                translationY = (-10.dp.toPx()) * p
                alpha = (1f - p * 1.55f).coerceIn(0f, 1f)
            },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.headlineLarge.copy(
                fontSize = 31.sp,
                lineHeight = 36.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.5).sp,
            ),
            color = MaterialTheme.colorScheme.onBackground,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false),
        )
        trailingContent()
    }
}
