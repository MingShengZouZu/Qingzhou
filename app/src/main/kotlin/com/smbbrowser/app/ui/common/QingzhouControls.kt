package com.smbbrowser.app.ui.common

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.smbbrowser.app.ui.theme.LocalQingzhouGlass
import com.smbbrowser.app.ui.theme.qingzhouGlassSurface

// =============================================================================
// Qingzhou Unified Button Family (L1 Primary / L2 Tonal / L3 Ghost / L4 Danger)
// Pill-first CircleShape + 0.6dp hairline + bounce press + shape diffusion
// =============================================================================

@Composable
fun QingzhouPrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    leadingIcon: ImageVector? = null,
    trailingIcon: ImageVector? = null,
    height: Dp = 44.dp,
    contentPadding: PaddingValues = PaddingValues(horizontal = 18.dp),
) {
    val g = LocalQingzhouGlass.current
    val interaction = remember { MutableInteractionSource() }
    val fillBrush = if (enabled) {
        Brush.verticalGradient(listOf(g.primaryBtnTop, g.primaryBtnBottom))
    } else {
        val disabledBg = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f)
        Brush.verticalGradient(listOf(disabledBg, disabledBg))
    }
    val borderColor = if (enabled) {
        g.primaryBtnBorder
    } else {
        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
    }
    val contentColor = if (enabled) {
        g.primaryBtnContent
    } else {
        MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
    }
    Box(
        modifier = modifier
            .height(height)
            .qingzhouBouncePress(interaction, pressedScale = 0.96f)
            .clip(CircleShape)
            .background(fillBrush, CircleShape)
            .drawBehind {
                if (enabled && g.isDark && g.primaryBtnGlow.alpha > 0f) {
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(g.primaryBtnGlow, Color.Transparent),
                            center = Offset(size.width * 0.5f, size.height * 0.15f),
                            radius = size.width * 0.72f,
                        ),
                        radius = size.width * 0.72f,
                        center = Offset(size.width * 0.5f, size.height * 0.15f),
                    )
                }
            }
            .drawWithContent {
                drawContent()
                if (enabled) {
                    val inset = size.width * 0.16f
                    drawLine(
                        brush = Brush.horizontalGradient(
                            colors = listOf(Color.Transparent, g.topSheen.copy(alpha = if (g.isDark) 0.55f else 0.35f), Color.Transparent),
                            startX = inset,
                            endX = size.width - inset,
                        ),
                        start = Offset(inset, 0.8.dp.toPx()),
                        end = Offset(size.width - inset, 0.8.dp.toPx()),
                        strokeWidth = 0.9.dp.toPx(),
                    )
                }
            }
            .border(width = if (g.isDark) 1.dp else 0.7.dp, color = borderColor, shape = CircleShape)
            .clickable(
                enabled = enabled,
                interactionSource = interaction,
                indication = LocalIndication.current,
                role = Role.Button,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        QingzhouButtonLabelRow(
            text = text,
            contentColor = contentColor,
            leadingIcon = leadingIcon,
            trailingIcon = trailingIcon,
            contentPadding = contentPadding,
        )
    }
}

@Composable
fun QingzhouTonalButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    leadingIcon: ImageVector? = null,
    trailingIcon: ImageVector? = null,
    height: Dp = 44.dp,
    contentPadding: PaddingValues = PaddingValues(horizontal = 16.dp),
) {
    val g = LocalQingzhouGlass.current
    val interaction = remember { MutableInteractionSource() }
    val bgColor = if (enabled) g.tonalBtnFill else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.06f)
    val borderColor = if (enabled) g.tonalBtnBorder else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
    val contentColor = if (enabled) g.tonalBtnContent else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
    Surface(
        shape = CircleShape,
        color = bgColor,
        border = BorderStroke(0.75.dp, borderColor),
        modifier = modifier
            .height(height)
            .qingzhouBouncePress(interaction, pressedScale = 0.96f)
            .clip(CircleShape)
            .clickable(
                enabled = enabled,
                interactionSource = interaction,
                indication = LocalIndication.current,
                role = Role.Button,
                onClick = onClick,
            ),
    ) {
        QingzhouButtonLabelRow(
            text = text,
            contentColor = contentColor,
            leadingIcon = leadingIcon,
            trailingIcon = trailingIcon,
            contentPadding = contentPadding,
        )
    }
}

@Composable
fun QingzhouGhostButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    leadingIcon: ImageVector? = null,
    contentColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    height: Dp = 42.dp,
    contentPadding: PaddingValues = PaddingValues(horizontal = 14.dp),
) {
    val interaction = remember { MutableInteractionSource() }
    val resolvedColor = if (enabled) {
        contentColor
    } else {
        MaterialTheme.colorScheme.onSurface.copy(alpha = 0.36f)
    }
    Box(
        modifier = modifier
            .height(height)
            .qingzhouBouncePress(interaction, pressedScale = 0.96f)
            .clip(CircleShape)
            .clickable(
                enabled = enabled,
                interactionSource = interaction,
                indication = LocalIndication.current,
                role = Role.Button,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        QingzhouButtonLabelRow(
            text = text,
            contentColor = resolvedColor,
            leadingIcon = leadingIcon,
            trailingIcon = null,
            contentPadding = contentPadding,
        )
    }
}

@Composable
fun QingzhouDangerButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    leadingIcon: ImageVector? = null,
    height: Dp = 44.dp,
    contentPadding: PaddingValues = PaddingValues(horizontal = 16.dp),
) {
    val g = LocalQingzhouGlass.current
    val interaction = remember { MutableInteractionSource() }
    val bgColor = if (enabled) g.dangerBtnFill else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.06f)
    val borderColor = if (enabled) g.dangerBtnBorder else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
    val contentColor = if (enabled) g.dangerBtnContent else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
    Surface(
        shape = CircleShape,
        color = bgColor,
        border = BorderStroke(0.8.dp, borderColor),
        modifier = modifier
            .height(height)
            .qingzhouBouncePress(interaction, pressedScale = 0.96f)
            .clip(CircleShape)
            .clickable(
                enabled = enabled,
                interactionSource = interaction,
                indication = LocalIndication.current,
                role = Role.Button,
                onClick = onClick,
            ),
    ) {
        QingzhouButtonLabelRow(
            text = text,
            contentColor = contentColor,
            leadingIcon = leadingIcon,
            trailingIcon = null,
            contentPadding = contentPadding,
        )
    }
}

@Composable
private fun QingzhouButtonLabelRow(
    text: String,
    contentColor: Color,
    leadingIcon: ImageVector?,
    trailingIcon: ImageVector?,
    contentPadding: PaddingValues,
) {
    Row(
        modifier = Modifier.padding(contentPadding),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        if (leadingIcon != null) {
            Icon(
                imageVector = leadingIcon,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(17.dp),
            )
            Spacer(Modifier.width(6.dp))
        }
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Medium),
            color = contentColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (trailingIcon != null) {
            Spacer(Modifier.width(5.dp))
            Icon(
                imageVector = trailingIcon,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(16.dp),
            )
        }
    }
}

/**
 * Unified circular icon button with bounce press and shape-conforming diffusion.
 */
@Composable
fun QingzhouIconButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    size: Dp = 38.dp,
    containerColor: Color = Color.Transparent,
    contentColor: Color = LocalContentColor.current,
    interactionSource: MutableInteractionSource? = null,
    content: @Composable () -> Unit,
) {
    val interaction = interactionSource ?: remember { MutableInteractionSource() }
    val resolvedColor = if (enabled) contentColor else contentColor.copy(alpha = 0.36f)
    Box(
        modifier = modifier
            .size(size)
            .qingzhouBouncePress(interaction, pressedScale = 0.92f)
            .clip(CircleShape)
            .background(containerColor)
            .clickable(
                enabled = enabled,
                interactionSource = interaction,
                indication = LocalIndication.current,
                role = Role.Button,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        CompositionLocalProvider(LocalContentColor provides resolvedColor) {
            content()
        }
    }
}

/**
 * Refined Qingzhou micro-pill icon button for section headers (view-mode toggle, visibility eye, etc.).
 * Features a subtle translucent airy circle with a 0.55dp hairline border and crisp bounce press.
 */
@Composable
fun QingzhouMicroIconButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    active: Boolean = false,
    size: Dp = 30.dp,
    content: @Composable () -> Unit,
) {
    val g = LocalQingzhouGlass.current
    val interaction = remember { MutableInteractionSource() }
    val bg = when {
        active -> MaterialTheme.colorScheme.primary.copy(alpha = if (g.isDark) 0.20f else 0.12f)
        else -> g.pillTop
    }
    val borderColor = when {
        active -> MaterialTheme.colorScheme.primary.copy(alpha = if (g.isDark) 0.46f else 0.28f)
        else -> g.rimStart.copy(alpha = if (g.isDark) 0.34f else 0.72f)
    }
    val tint = when {
        !enabled -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
        active -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    Surface(
        shape = CircleShape,
        color = bg,
        border = BorderStroke(0.55.dp, borderColor),
        modifier = modifier
            .size(size)
            .qingzhouBouncePress(interaction, pressedScale = 0.90f)
            .clip(CircleShape)
            .clickable(
                enabled = enabled,
                interactionSource = interaction,
                indication = LocalIndication.current,
                role = Role.Button,
                onClick = onClick,
            ),
    ) {
        Box(contentAlignment = Alignment.Center) {
            CompositionLocalProvider(LocalContentColor provides tint) {
                content()
            }
        }
    }
}

// =============================================================================
// Qingzhou Unified Dialog (28dp card + 0.6dp hairline + airy pill action bar)
// =============================================================================

@Composable
fun QingzhouDialog(
    onDismissRequest: () -> Unit,
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    icon: ImageVector? = null,
    iconTint: Color = MaterialTheme.colorScheme.primary,
    dismissOnClickOutside: Boolean = true,
    actions: @Composable RowScope.() -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    val g = LocalQingzhouGlass.current
    val isDark = g.isDark
    Dialog(
        onDismissRequest = onDismissRequest,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnBackPress = true,
            dismissOnClickOutside = dismissOnClickOutside,
        ),
    ) {
        val dialogShape = RoundedCornerShape(28.dp)
        CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onSurface) {
            Box(
                modifier = modifier
                    .qingzhouDialogEnter()
                    .padding(horizontal = 24.dp)
                    .widthIn(max = 380.dp)
                    .fillMaxWidth()
                    .qingzhouGlassSurface(shape = dialogShape, elevated = true, borderWidth = 0.9.dp),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 22.dp, vertical = 20.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        if (icon != null) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(iconTint.copy(alpha = if (isDark) 0.18f else 0.11f)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = icon,
                                    contentDescription = null,
                                    tint = iconTint,
                                    modifier = Modifier.size(19.dp),
                                )
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = title,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            if (!subtitle.isNullOrBlank()) {
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = subtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(14.dp))
                    content()
                    Spacer(Modifier.height(18.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End),
                        verticalAlignment = Alignment.CenterVertically,
                        content = actions,
                    )
                }
            }
        }
    }
}

// =============================================================================
// Qingzhou Unified Sleek Progress Bar & Spinner (dark/light legible)
// =============================================================================

@Composable
fun QingzhouProgressBar(
    progress: Float?, // null = indeterminate gliding capsule
    modifier: Modifier = Modifier,
    height: Dp = 6.dp,
    color: Color = MaterialTheme.colorScheme.primary,
    trackColor: Color = LocalQingzhouGlass.current.sliderTrackInactive,
) {
    val g = LocalQingzhouGlass.current
    val useCustom = color != MaterialTheme.colorScheme.primary
    val beamBrush = if (useCustom) {
        Brush.horizontalGradient(listOf(color, color))
    } else {
        Brush.horizontalGradient(listOf(g.sliderBeamStart, g.sliderBeamEnd))
    }
    val reduceMotion = LocalReduceMotion.current
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clip(CircleShape)
            .background(trackColor),
    ) {
        if (progress != null) {
            val clamped = progress.coerceIn(0f, 1f)
            val animated by animateFloatAsState(
                targetValue = clamped,
                animationSpec = if (reduceMotion) snap() else spring(dampingRatio = 0.92f, stiffness = 360f),
                label = "qz_progress_val",
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth(animated.coerceAtLeast(if (clamped > 0f) 0.02f else 0f))
                    .fillMaxHeight()
                    .clip(CircleShape)
                    .background(beamBrush),
            )
        } else {
            val infinite = rememberInfiniteTransition(label = "qz_progress_indet")
            val pos by infinite.animateFloat(
                initialValue = -0.35f,
                targetValue = 1.0f,
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = if (reduceMotion) 1800 else 1150, easing = LinearEasing),
                    repeatMode = RepeatMode.Restart,
                ),
                label = "qz_progress_indet_pos",
            )
            Canvas(modifier = Modifier.matchParentSize()) {
                val segW = size.width * 0.36f
                val startX = pos * size.width
                drawRect(
                    brush = beamBrush,
                    topLeft = Offset(startX, 0f),
                    size = Size(segW, size.height),
                )
            }
        }
    }
}

@Composable
fun QingzhouSpinner(
    modifier: Modifier = Modifier,
    size: Dp = 24.dp,
    strokeWidth: Dp = 2.6.dp,
    color: Color = MaterialTheme.colorScheme.primary,
    trackColor: Color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f),
) {
    val reduceMotion = LocalReduceMotion.current
    val infinite = rememberInfiniteTransition(label = "qz_spinner")
    val angle by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (reduceMotion) 1600 else 860, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "qz_spinner_angle",
    )
    Canvas(
        modifier = modifier
            .size(size)
            .graphicsLayer { rotationZ = angle },
    ) {
        val strokePx = strokeWidth.toPx()
        val inset = strokePx / 2f
        val arcSize = Size(this.size.width - strokePx, this.size.height - strokePx)
        drawArc(
            color = trackColor,
            startAngle = 0f,
            sweepAngle = 360f,
            useCenter = false,
            topLeft = Offset(inset, inset),
            size = arcSize,
            style = Stroke(width = strokePx, cap = StrokeCap.Round),
        )
        drawArc(
            color = color,
            startAngle = -90f,
            sweepAngle = 110f,
            useCenter = false,
            topLeft = Offset(inset, inset),
            size = arcSize,
            style = Stroke(width = strokePx, cap = StrokeCap.Round),
        )
    }
}

// =============================================================================
// Qingzhou Fluid Media Slider (sleek resting track -> spring-expanded scrub)
// =============================================================================

@Composable
fun QingzhouSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    onValueChangeFinished: (() -> Unit)? = null,
    activeColor: Color = MaterialTheme.colorScheme.primary,
    inactiveColor: Color = LocalQingzhouGlass.current.sliderTrackInactive,
    thumbColor: Color = MaterialTheme.colorScheme.primary,
) {
    val g = LocalQingzhouGlass.current
    val useCustomActive = activeColor != MaterialTheme.colorScheme.primary
    val reduceMotion = LocalReduceMotion.current
    val haptic = LocalHapticFeedback.current
    val clamped = value.coerceIn(0f, 1f)
    var isDragging by remember { mutableStateOf(false) }
    var widthPx by remember { mutableIntStateOf(1) }

    val currentOnValueChange by rememberUpdatedState(onValueChange)
    val currentOnFinished by rememberUpdatedState(onValueChangeFinished)

    val trackHeightDp by animateFloatAsState(
        targetValue = if (isDragging) 6f else 3.8f,
        animationSpec = if (reduceMotion) snap() else spring(dampingRatio = 0.78f, stiffness = 440f),
        label = "qz_slider_track_h",
    )
    val thumbRadiusDp by animateFloatAsState(
        targetValue = if (isDragging) 8.5f else 6.2f,
        animationSpec = if (reduceMotion) snap() else spring(dampingRatio = 0.72f, stiffness = 460f),
        label = "qz_slider_thumb_r",
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(34.dp)
            .onSizeChanged { widthPx = it.width.coerceAtLeast(1) }
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    val frac = (offset.x / widthPx.toFloat()).coerceIn(0f, 1f)
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    currentOnValueChange(frac)
                    currentOnFinished?.invoke()
                }
            }
            .pointerInput(Unit) {
                detectHorizontalDragGestures(
                    onDragStart = { startOffset ->
                        isDragging = true
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        val frac = (startOffset.x / widthPx.toFloat()).coerceIn(0f, 1f)
                        currentOnValueChange(frac)
                    },
                    onDragEnd = {
                        isDragging = false
                        currentOnFinished?.invoke()
                    },
                    onDragCancel = {
                        isDragging = false
                        currentOnFinished?.invoke()
                    },
                    onHorizontalDrag = { change, _ ->
                        change.consume()
                        val frac = (change.position.x / widthPx.toFloat()).coerceIn(0f, 1f)
                        currentOnValueChange(frac)
                    },
                )
            },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(24.dp),
        ) {
            val cy = size.height / 2f
            val trackH = trackHeightDp.dp.toPx()
            val thumbR = thumbRadiusDp.dp.toPx()
            val pad = 9.dp.toPx()
            val startX = pad
            val endX = (size.width - pad).coerceAtLeast(startX + 1f)
            val fillX = startX + (endX - startX) * clamped
            val beamBrush = if (useCustomActive) {
                Brush.horizontalGradient(listOf(activeColor, activeColor), startX, endX)
            } else {
                Brush.horizontalGradient(listOf(g.sliderBeamStart, g.sliderBeamEnd), startX, endX)
            }

            // Inactive capsule track
            drawLine(
                color = inactiveColor,
                start = Offset(startX, cy),
                end = Offset(endX, cy),
                strokeWidth = trackH,
                cap = StrokeCap.Round,
            )
            // Dark mode subtle luminous beam bloom
            if (g.isDark && fillX > startX + 1f) {
                drawLine(
                    brush = beamBrush,
                    start = Offset(startX, cy),
                    end = Offset(fillX, cy),
                    strokeWidth = trackH * 2.4f,
                    cap = StrokeCap.Round,
                    alpha = 0.22f,
                )
            }
            // Active capsule track
            drawLine(
                brush = beamBrush,
                start = Offset(startX, cy),
                end = Offset(fillX, cy),
                strokeWidth = trackH,
                cap = StrokeCap.Round,
            )
            // Ambient orb glow (always softly lit in Dark mode; expands on scrub in both modes)
            if (g.isDark || isDragging) {
                drawCircle(
                    color = if (useCustomActive) thumbColor.copy(alpha = 0.26f) else g.sliderThumbGlow,
                    radius = thumbR * (if (isDragging) 1.85f else 1.45f),
                    center = Offset(fillX, cy),
                )
            }
            // Asymmetric Day vs Night thumb:
            // Light -> crisp white core with tactile ink-indigo ring; Dark -> luminous frost crystal orb
            if (g.isDark) {
                drawCircle(
                    color = if (useCustomActive) thumbColor else g.sliderThumbCore,
                    radius = thumbR,
                    center = Offset(fillX, cy),
                )
            } else {
                drawCircle(
                    color = g.sliderThumbCore,
                    radius = thumbR,
                    center = Offset(fillX, cy),
                )
                drawCircle(
                    color = if (useCustomActive) thumbColor else g.sliderThumbRing,
                    radius = thumbR,
                    center = Offset(fillX, cy),
                    style = Stroke(width = 2.dp.toPx()),
                )
            }
        }
    }
}
