package com.smbbrowser.app.ui.common

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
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
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.smbbrowser.app.ui.theme.LocalQingzhouGlass
import kotlinx.coroutines.delay

/** Material 3 Emphasized Decelerate easing for silky, progressive entrances. */
val EmphasizedDecelerateEasing = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1.0f)

/** Material 3 Emphasized Accelerate easing for crisp, non-sluggish exits. */
val EmphasizedAccelerateEasing = CubicBezierEasing(0.3f, 0.0f, 0.8f, 0.15f)

/**
 * Unified motion timing tokens shared across Servers, Shares, Browser, and Archive screens
 * so page fade/slide transitions and list waterfall entrances feel 100% consistent.
 */
object QingzhouMotion {
    const val PAGE_ENTER_MS = 260
    const val PAGE_EXIT_MS = 220
    const val PAGE_FADE_IN_MS = 220
    const val PAGE_FADE_OUT_MS = 180
    const val LIST_CASCADE_DURATION_MS = 420
    const val LIST_STAGGER_FRACTION = 0.056f
    const val LIST_WINDOW_FRACTION = 0.44f
    const val LIST_SLIDE_X_PX = 36f
    const val LIST_SLIDE_Y_PX = 64f
    const val GRID_STAGGER_FRACTION = 0.044f
    const val GRID_SLIDE_X_PX = 30f
}

/**
 * Single-timeline cascade driver: ONE coroutine per directory load drives all visible rows
 * directly on the GPU render thread (zero per-item coroutine scheduling jitter, 120fps locked).
 */
@Composable
fun rememberCascadeProgress(
    batchKey: Any?,
    durationMs: Int = QingzhouMotion.LIST_CASCADE_DURATION_MS,
): () -> Float {
    val progress = remember(batchKey) { Animatable(0f) }
    LaunchedEffect(batchKey) {
        progress.snapTo(0f)
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(
                durationMillis = durationMs,
                easing = LinearEasing,
            ),
        )
    }
    return remember(progress) { { progress.value } }
}

/**
 * Applies a single-timeline GPU cascade transform to item [index].
 * Each item applies its own [EmphasizedDecelerateEasing] curve on the GPU render thread
 * (zero UI-thread cost, full lush waterfall rhythm).
 */
fun Modifier.cascadeItem(
    progressProvider: () -> Float,
    index: Int,
    staggerFraction: Float = QingzhouMotion.LIST_STAGGER_FRACTION,
    windowFraction: Float = QingzhouMotion.LIST_WINDOW_FRACTION,
    maxAnimatedIndex: Int = 10,
    slideX: Float = 0f,
): Modifier {
    if (index > maxAnimatedIndex) return this
    return this.graphicsLayer {
        val raw = progressProvider()
        val start = index * staggerFraction
        val local = ((raw - start) / windowFraction).coerceIn(0f, 1f)
        val eased = EmphasizedDecelerateEasing.transform(local)
        val inv = 1f - eased
        alpha = eased
        translationX = inv * slideX
        translationY = inv * QingzhouMotion.LIST_SLIDE_Y_PX
        val sc = 0.94f + 0.06f * eased
        scaleX = sc
        scaleY = sc
    }
}

@Composable
fun AiryCircleBackButton(
    onClick: () -> Unit,
    contentDescription: String = "返回",
    modifier: Modifier = Modifier,
) {
    val g = LocalQingzhouGlass.current
    val interactionSource = remember { MutableInteractionSource() }
    val fillBrush = Brush.verticalGradient(listOf(g.pillTop, g.pillBottom))
    val rimBrush = Brush.linearGradient(listOf(g.rimStart, g.rimMid, g.rimEnd))
    Box(
        modifier = modifier
            .padding(start = 10.dp)
            .size(38.dp)
            .qingzhouBouncePress(interactionSource, pressedScale = 0.90f)
            .clip(CircleShape)
            .background(fillBrush, CircleShape)
            .border(width = 0.8.dp, brush = rimBrush, shape = CircleShape)
            .clickable(
                interactionSource = interactionSource,
                indication = QingzhouShapeDiffusionIndication,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
            contentDescription = contentDescription,
            tint = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.size(20.dp),
        )
    }
}

@Composable
fun AiryTopActionPill(
    modifier: Modifier = Modifier,
    content: @Composable RowScope.() -> Unit,
) {
    val g = LocalQingzhouGlass.current
    val fillBrush = Brush.verticalGradient(listOf(g.pillTop, g.pillBottom))
    val rimBrush = Brush.linearGradient(listOf(g.rimStart, g.rimMid, g.rimEnd))
    // Dynamic Island liquid glass capsule — deliberately clean without inner icon dividers.
    Box(
        modifier = modifier
            .padding(end = 10.dp)
            .clip(CircleShape)
            .background(fillBrush, CircleShape)
            .border(width = 0.8.dp, brush = rimBrush, shape = CircleShape),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 3.dp, vertical = 3.dp),
            content = content,
        )
    }
}

/**
 * Oval/capsule action button designed to sit concentrically inside [AiryTopActionPill].
 * Replaces Material3's circular unbounded [IconButton] ripple with Qingzhou's
 * shape-conforming oval diffusion animation.
 */
@Composable
fun AiryPillActionButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    width: Dp = 42.dp,
    height: Dp = 34.dp,
    content: @Composable () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    Box(
        modifier = modifier
            .size(width = width, height = height)
            .clip(CircleShape)
            .clickable(
                interactionSource = interactionSource,
                indication = QingzhouShapeDiffusionIndication,
                onClick = onClick,
            )
            .qingzhouBouncePress(interactionSource, pressedScale = 0.90f),
        contentAlignment = Alignment.Center,
    ) {
        content()
    }
}

/**
 * Animated 3-bar equalizer waveform indicator for background audio playback.
 */
@Composable
fun LiveAudioWaveform(
    isPlaying: Boolean,
    color: Color = MaterialTheme.colorScheme.primary,
    modifier: Modifier = Modifier,
) {
    val transition = rememberInfiniteTransition(label = "audio_wave")
    val bar1 by transition.animateFloat(
        initialValue = 0.35f,
        targetValue = 0.95f,
        animationSpec = infiniteRepeatable(
            animation = tween(520, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "wave_b1",
    )
    val bar2 by transition.animateFloat(
        initialValue = 0.9f,
        targetValue = 0.3f,
        animationSpec = infiniteRepeatable(
            animation = tween(420, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "wave_b2",
    )
    val bar3 by transition.animateFloat(
        initialValue = 0.45f,
        targetValue = 0.85f,
        animationSpec = infiniteRepeatable(
            animation = tween(600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "wave_b3",
    )

    val h1 = if (isPlaying) (16f * bar1).dp else 6.dp
    val h2 = if (isPlaying) (16f * bar2).dp else 10.dp
    val h3 = if (isPlaying) (16f * bar3).dp else 7.dp

    Row(
        modifier = modifier.height(16.dp),
        horizontalArrangement = Arrangement.spacedBy(2.5.dp),
        verticalAlignment = Alignment.Bottom,
    ) {
        Box(
            Modifier
                .width(3.dp)
                .height(h1)
                .clip(CircleShape)
                .background(color),
        )
        Box(
            Modifier
                .width(3.dp)
                .height(h2)
                .clip(CircleShape)
                .background(color),
        )
        Box(
            Modifier
                .width(3.dp)
                .height(h3)
                .clip(CircleShape)
                .background(color),
        )
    }
}

/**
 * Delayed, zero-recomposition breathing skeleton.
 * Waits [delayBeforeShowMs] before mounting anything so fast LAN SMB loads (<260ms)
 * skip the skeleton completely with zero allocation, zero flash, and zero teardown hitch.
 */
@Composable
fun ShimmerListSkeleton(
    itemCount: Int = 6,
    delayBeforeShowMs: Long = 260L,
    modifier: Modifier = Modifier,
) {
    var shouldShow by remember { mutableStateOf(false) }
    LaunchedEffect(delayBeforeShowMs) {
        if (delayBeforeShowMs > 0L) {
            delay(delayBeforeShowMs)
        }
        shouldShow = true
    }
    if (!shouldShow) {
        Box(modifier = modifier.fillMaxSize())
        return
    }

    val fadeIn = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        fadeIn.animateTo(1f, tween(200, easing = EmphasizedDecelerateEasing))
    }
    val transition = rememberInfiniteTransition(label = "skeleton_breathe")
    val breatheAlpha = transition.animateFloat(
        initialValue = 0.45f,
        targetValue = 0.92f,
        animationSpec = infiniteRepeatable(
            animation = tween(900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "breathe_alpha",
    )
    val placeholderColor = MaterialTheme.colorScheme.surfaceContainerHigh

    Column(
        modifier = modifier
            .fillMaxSize()
            .graphicsLayer { alpha = fadeIn.value }
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        repeat(itemCount) { idx ->
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                shadowElevation = 0.5.dp,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .padding(14.dp)
                        .graphicsLayer { alpha = breatheAlpha.value },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .clip(CircleShape)
                            .background(placeholderColor),
                    )
                    Spacer(Modifier.width(14.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(if (idx % 2 == 0) 0.62f else 0.48f)
                                .height(12.dp)
                                .clip(CircleShape)
                                .background(placeholderColor),
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(if (idx % 2 == 0) 0.36f else 0.28f)
                                .height(9.dp)
                                .clip(CircleShape)
                                .background(placeholderColor),
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun AiryStatusView(
    icon: ImageVector,
    iconBg: Color,
    iconTint: Color,
    title: String,
    subtitle: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 32.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(72.dp)
                    .clip(CircleShape)
                    .background(iconBg),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.size(34.dp),
                )
            }
            Spacer(Modifier.height(2.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                textAlign = TextAlign.Center,
            )
            if (subtitle.isNotBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
            if (actionLabel != null && onAction != null) {
                Spacer(Modifier.height(4.dp))
                QingzhouPrimaryButton(
                    text = actionLabel,
                    onClick = onAction,
                )
            }
        }
    }
}

/**
 * Action item for [QingzhouSpeedDialFab], ordered from bottom (index 0, nearest to `+`)
 * to top (index N-1, farthest from `+`).
 */
data class SpeedDialAction(
    val label: String,
    val icon: ImageVector,
    val containerColor: Color,
    val contentColor: Color,
    val onClick: () -> Unit,
)

private val SpeedDialLabelShape = RoundedCornerShape(14.dp)

/**
 * Shared circular Speed-Dial FAB whose action pills physically emerge FROM INSIDE
 * the circular `+` button (zIndex behind the `+` button, scaled up from its exact center)
 * and retract straight BACK INTO the `+` button in reverse order when collapsed.
 */
@Composable
fun QingzhouSpeedDialFab(
    expanded: Boolean,
    onToggle: () -> Unit,
    actions: List<SpeedDialAction>,
    collapsedContentDescription: String,
    expandedContentDescription: String = "收起菜单",
    modifier: Modifier = Modifier,
) {
    val reduceMotion = LocalReduceMotion.current
    val progress = remember { Animatable(if (expanded) 1f else 0f) }
    var isExpanding by remember { mutableStateOf(expanded) }
    val entrance = remember { Animatable(if (reduceMotion) 1f else 0f) }

    LaunchedEffect(Unit) {
        if (reduceMotion) {
            entrance.snapTo(1f)
            return@LaunchedEffect
        }
        entrance.snapTo(0f)
        entrance.animateTo(
            targetValue = 1f,
            animationSpec = spring(
                dampingRatio = 0.60f,
                stiffness = 340f,
            ),
        )
    }

    LaunchedEffect(expanded) {
        isExpanding = expanded
        if (expanded) {
            progress.animateTo(
                targetValue = 1f,
                animationSpec = tween(
                    durationMillis = 300,
                    easing = LinearEasing,
                ),
            )
        } else {
            progress.animateTo(
                targetValue = 0f,
                animationSpec = tween(
                    durationMillis = 220,
                    easing = LinearEasing,
                ),
            )
        }
    }

    val density = LocalDensity.current
    val showMenu = expanded || progress.value > 0.005f
    val mainInteraction = remember { MutableInteractionSource() }

    Box(
        modifier = modifier,
        contentAlignment = Alignment.BottomEnd,
    ) {
        if (showMenu) {
            val slideUpPx = with(density) { 14.dp.toPx() }
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                border = BorderStroke(0.6.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
                shadowElevation = 2.dp,
                modifier = Modifier
                    .padding(bottom = 62.dp)
                    .zIndex(1f)
                    .graphicsLayer {
                        val raw = progress.value.coerceIn(0f, 1f)
                        val eased = if (isExpanding) {
                            EmphasizedDecelerateEasing.transform(raw)
                        } else {
                            1f - EmphasizedAccelerateEasing.transform(1f - raw)
                        }
                        transformOrigin = TransformOrigin(0.88f, 1f)
                        val sc = 0.86f + 0.14f * eased
                        scaleX = sc
                        scaleY = sc
                        translationY = (1f - eased) * slideUpPx
                        alpha = eased
                    },
            ) {
                Column(
                    modifier = Modifier
                        .width(178.dp)
                        .padding(vertical = 6.dp),
                ) {
                    actions.forEachIndexed { index, action ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                                .clip(RoundedCornerShape(13.dp))
                                .clickable(
                                    enabled = expanded,
                                    onClick = { if (expanded) action.onClick() },
                                )
                                .padding(horizontal = 10.dp, vertical = 9.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(RoundedCornerShape(9.dp))
                                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.11f)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = action.icon,
                                    contentDescription = action.label,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(17.dp),
                                )
                            }
                            Text(
                                text = action.label,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                            )
                        }
                        if (index < actions.lastIndex) {
                            HorizontalDivider(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 2.dp),
                                thickness = 0.6.dp,
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
                            )
                        }
                    }
                }
            }
        }

        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surfaceContainerLowest,
            border = BorderStroke(
                width = if (expanded) 1.dp else 0.7.dp,
                color = if (expanded) {
                    MaterialTheme.colorScheme.primary.copy(alpha = 0.48f)
                } else {
                    MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)
                },
            ),
            shadowElevation = 2.dp,
            modifier = Modifier
                .size(52.dp)
                .zIndex(2f)
                .graphicsLayer {
                    val t = entrance.value
                    val clamped = t.coerceIn(0f, 1.15f)
                    val enterScale = 0.52f + 0.48f * clamped
                    val p = EmphasizedDecelerateEasing.transform(progress.value.coerceIn(0f, 1f))
                    val sc = enterScale * (1f - 0.04f * p)
                    scaleX = sc
                    scaleY = sc
                    rotationZ = (1f - clamped) * -72f
                    alpha = t.coerceIn(0f, 1f)
                }
                .clip(CircleShape)
                .clickable(
                    interactionSource = mainInteraction,
                    indication = QingzhouShapeDiffusionIndication,
                    onClick = onToggle,
                )
                .qingzhouBouncePress(mainInteraction, pressedScale = 0.92f),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = if (expanded) expandedContentDescription else collapsedContentDescription,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .size(24.dp)
                        .graphicsLayer {
                            val p = EmphasizedDecelerateEasing.transform(progress.value.coerceIn(0f, 1f))
                            rotationZ = 45f * p
                        },
                )
            }
        }
    }
}
