package com.smbbrowser.app.ui.common

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.ui.platform.LocalDensity
import kotlinx.coroutines.launch
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import com.smbbrowser.app.ui.theme.DarkMoonlitGlass
import com.smbbrowser.app.ui.theme.LocalQingzhouGlass

/**
 * Tactile bouncy spring press feedback shared across Qingzhou cards, buttons & menu items.
 * Automatically degrades to no-op when [LocalReduceMotion] is enabled.
 */
fun Modifier.qingzhouBouncePress(
    interactionSource: InteractionSource,
    pressedScale: Float = 0.96f,
): Modifier = composed {
    val reduceMotion = LocalReduceMotion.current
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (!reduceMotion && pressed) pressedScale else 1f,
        animationSpec = if (reduceMotion) snap() else spring(
            dampingRatio = 0.68f,
            stiffness = 480f,
        ),
        label = "qz_bounce_press",
    )
    this.graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

/**
 * Unified elastic reveal for centered dialogs (AlertDialog / Dialog cards):
 * subtle 0.90 -> 1.0 scale + 12.dp upward float + crisp fade with high-damping spring.
 */
fun Modifier.qingzhouDialogEnter(): Modifier = composed {
    val reduceMotion = LocalReduceMotion.current
    val density = LocalDensity.current
    val startOffsetPx = with(density) { 12.dp.toPx() }
    val scale = remember { Animatable(if (reduceMotion) 1f else 0.90f) }
    val alpha = remember { Animatable(if (reduceMotion) 1f else 0f) }
    val offsetY = remember { Animatable(if (reduceMotion) 0f else startOffsetPx) }
    LaunchedEffect(Unit) {
        if (!reduceMotion) {
            launch {
                scale.animateTo(
                    targetValue = 1f,
                    animationSpec = spring(dampingRatio = 0.80f, stiffness = 420f),
                )
            }
            launch {
                offsetY.animateTo(
                    targetValue = 0f,
                    animationSpec = spring(dampingRatio = 0.84f, stiffness = 420f),
                )
            }
            launch {
                alpha.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(durationMillis = 150, easing = EmphasizedDecelerateEasing),
                )
            }
        }
    }
    this.graphicsLayer {
        scaleX = scale.value
        scaleY = scale.value
        translationY = offsetY.value
        this.alpha = alpha.value
    }
}

/**
 * Unified Qingzhou floating popup menu: 20.dp rounded airy card with a crisp
 * hairline border and an instant custom-drawn rounded shadow (avoiding Android
 * RenderNode elevation shadow lag / square-to-round clipping during popup alpha/scale).
 */
@Composable
fun QingzhouDropdownMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    darkOverlay: Boolean = false,
    offset: DpOffset = DpOffset(0.dp, 4.dp),
    content: @Composable ColumnScope.() -> Unit,
) {
    val g = if (darkOverlay) DarkMoonlitGlass else LocalQingzhouGlass.current
    val isDark = g.isDark
    val fillBrush = Brush.verticalGradient(listOf(g.elevatedTop, g.elevatedBottom))
    val rimBrush = Brush.linearGradient(listOf(g.rimStart, g.rimMid, g.rimEnd))
    val shadowBaseColor = if (isDark) Color.Black else Color(0xFF14243A)
    val menuShape = RoundedCornerShape(20.dp)

    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismissRequest,
        offset = offset,
        shape = menuShape,
        containerColor = Color.Transparent,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
        border = null,
        modifier = modifier,
    ) {
        val reduceMotion = LocalReduceMotion.current
        val popScale = remember { Animatable(if (reduceMotion) 1f else 0.90f) }
        LaunchedEffect(expanded) {
            if (expanded && !reduceMotion) {
                popScale.snapTo(0.90f)
                popScale.animateTo(
                    targetValue = 1f,
                    animationSpec = spring(dampingRatio = 0.76f, stiffness = 460f),
                )
            } else {
                popScale.snapTo(1f)
            }
        }
        Box(
            modifier = Modifier
                .padding(horizontal = 4.dp, vertical = 4.dp)
                .graphicsLayer {
                    transformOrigin = TransformOrigin(0.88f, 0f)
                    scaleX = popScale.value
                    scaleY = popScale.value
                },
        ) {
            Box(
                modifier = Modifier
                    .widthIn(min = 168.dp)
                    .drawBehind {
                        val corner = CornerRadius(20.dp.toPx(), 20.dp.toPx())
                        val spread = 1.5.dp.toPx()
                        val offsetY = 2.dp.toPx()
                        drawRoundRect(
                            color = shadowBaseColor.copy(alpha = if (isDark) 0.24f else 0.055f),
                            topLeft = Offset(-spread, offsetY - spread * 0.35f),
                            size = Size(size.width + spread * 2f, size.height + spread * 1.2f),
                            cornerRadius = CornerRadius(corner.x + spread, corner.y + spread),
                        )
                    }
                    .clip(menuShape)
                    .background(fillBrush, menuShape)
                    .border(width = 0.85.dp, brush = rimBrush, shape = menuShape),
            ) {
                Column(
                    modifier = Modifier.padding(vertical = 4.dp),
                    content = content,
                )
            }
        }
    }
}

@Composable
fun QingzhouDropdownItem(
    text: String,
    onClick: () -> Unit,
    leadingIcon: ImageVector? = null,
    selected: Boolean = false,
    destructive: Boolean = false,
    darkOverlay: Boolean = false,
) {
    val primaryColor = if (darkOverlay) Color(0xFF93C5FD) else MaterialTheme.colorScheme.primary
    val textColor = when {
        destructive -> MaterialTheme.colorScheme.error
        selected -> primaryColor
        darkOverlay -> Color.White.copy(alpha = 0.94f)
        else -> MaterialTheme.colorScheme.onSurface
    }
    val iconTint = when {
        destructive -> MaterialTheme.colorScheme.error
        selected -> primaryColor
        darkOverlay -> Color.White.copy(alpha = 0.78f)
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    val itemBg = when {
        selected -> primaryColor.copy(alpha = if (darkOverlay) 0.18f else 0.10f)
        else -> Color.Transparent
    }

    val interactionSource = remember { MutableInteractionSource() }
    Surface(
        onClick = onClick,
        interactionSource = interactionSource,
        shape = RoundedCornerShape(12.dp),
        color = itemBg,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 6.dp, vertical = 1.5.dp)
            .qingzhouBouncePress(interactionSource, pressedScale = 0.95f),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (leadingIcon != null) {
                Icon(
                    imageVector = leadingIcon,
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.size(18.dp),
                )
            }
            Text(
                text = text,
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                ),
                color = textColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            if (selected) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = null,
                    tint = primaryColor,
                    modifier = Modifier.size(17.dp),
                )
            }
        }
    }
}

@Composable
fun QingzhouDropdownDivider(darkOverlay: Boolean = false) {
    HorizontalDivider(
        modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp),
        thickness = 0.6.dp,
        color = if (darkOverlay) {
            Color.White.copy(alpha = 0.14f)
        } else {
            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
        },
    )
}

/**
 * Unified Qingzhou rounded-pill search input replacing stock Material 3 OutlinedTextField search boxes.
 */
@Composable
fun QingzhouSearchField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    height: Dp = 40.dp,
    focusRequester: FocusRequester? = null,
    accentColor: Color = MaterialTheme.colorScheme.primary,
) {
    val g = LocalQingzhouGlass.current
    val fillBrush = Brush.verticalGradient(listOf(g.pillTop, g.pillBottom))
    val borderBrush = if (value.isNotEmpty()) {
        val active = accentColor.copy(alpha = if (g.isDark) 0.58f else 0.45f)
        Brush.linearGradient(listOf(active, active))
    } else {
        Brush.linearGradient(listOf(g.rimStart, g.rimMid, g.rimEnd))
    }
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clip(CircleShape)
            .background(fillBrush, CircleShape)
            .border(width = if (value.isNotEmpty()) 0.95.dp else 0.75.dp, brush = borderBrush, shape = CircleShape),
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Rounded.Search,
                contentDescription = null,
                tint = if (value.isNotEmpty()) accentColor else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(8.dp))
            Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                if (value.isEmpty()) {
                    Text(
                        text = placeholder,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                BasicTextField(
                    value = value,
                    onValueChange = onValueChange,
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(
                        color = MaterialTheme.colorScheme.onSurface,
                    ),
                    cursorBrush = SolidColor(accentColor),
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier),
                )
            }
            if (value.isNotEmpty()) {
                QingzhouIconButton(
                    onClick = { onValueChange("") },
                    size = 26.dp,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "清空",
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
        }
    }
}

/**
 * Unified top-bar title + constant-height horizontal expanding/collapsing search bar.
 * Always locks height to 40.dp so expanding/collapsing never alters vertical height or
 * shifts page content below.
 */
@Composable
fun QingzhouAnimatedTopSearchBar(
    searchActive: Boolean,
    query: String,
    onQueryChange: (String) -> Unit,
    placeholder: String,
    onClose: () -> Unit,
    focusRequester: FocusRequester,
    modifier: Modifier = Modifier,
    anchorEndInset: Dp = 67.dp,
    titleContent: @Composable () -> Unit,
) {
    val reduceMotion = LocalReduceMotion.current
    val density = LocalDensity.current
    val anchorEndPx = with(density) { anchorEndInset.toPx() }
    val halfPillPx = with(density) { 18.dp.toPx() }
    val titleAlpha by animateFloatAsState(
        targetValue = if (searchActive) 0f else 1f,
        animationSpec = if (reduceMotion) snap() else tween(durationMillis = if (searchActive) 150 else 210),
        label = "qz_top_search_title_alpha",
    )
    val searchReveal by animateFloatAsState(
        targetValue = if (searchActive) 1f else 0f,
        animationSpec = if (reduceMotion) {
            snap()
        } else if (searchActive) {
            spring(dampingRatio = 0.92f, stiffness = 260f)
        } else {
            spring(dampingRatio = 0.94f, stiffness = 320f)
        },
        label = "qz_top_search_reveal",
    )
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(40.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer { alpha = titleAlpha },
            contentAlignment = Alignment.CenterStart,
        ) {
            titleContent()
        }
        // Draw-phase reveal anchored precisely to the Search icon position inside the Dynamic Island:
        // - Expands outward from the Search button and collapses directly back into it (not the far right edge).
        // - Keeps layout bounds strictly inside [0, width] so BasicTextField focus never shifts HorizontalPager.
        if (searchActive || searchReveal > 0.01f) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .drawWithContent {
                        val p = searchReveal.coerceIn(0f, 1f)
                        val w = size.width
                        val anchorX = (w - anchorEndPx).coerceIn(halfPillPx, (w - halfPillPx).coerceAtLeast(halfPillPx))
                        val collapsedLeft = (anchorX - halfPillPx).coerceAtLeast(0f)
                        val collapsedRight = (anchorX + halfPillPx).coerceAtMost(w)
                        val clipLeft = collapsedLeft * (1f - p)
                        val clipRight = collapsedRight + (w - collapsedRight) * p
                        clipRect(left = clipLeft, right = clipRight) {
                            this@drawWithContent.drawContent()
                        }
                    }
                    .graphicsLayer {
                        val p = searchReveal.coerceIn(0f, 1f)
                        val w = size.width.coerceAtLeast(1f)
                        val anchorFrac = ((w - anchorEndPx) / w).coerceIn(0.15f, 0.95f)
                        transformOrigin = TransformOrigin(anchorFrac, 0.5f)
                        scaleX = 0.86f + 0.14f * p
                        alpha = (p * 1.45f).coerceIn(0f, 1f)
                    },
                contentAlignment = Alignment.CenterEnd,
            ) {
                QingzhouTopBarSearchField(
                    query = query,
                    onQueryChange = onQueryChange,
                    placeholder = placeholder,
                    onClose = onClose,
                    focusRequester = focusRequester,
                )
            }
        }
    }
}

/**
 * Compact top-bar inline search bar with clear & cancel actions, shared by Home, Devices & Settings search.
 */
@Composable
fun QingzhouTopBarSearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    placeholder: String,
    onClose: () -> Unit,
    focusRequester: FocusRequester,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(end = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        QingzhouSearchField(
            value = query,
            onValueChange = onQueryChange,
            placeholder = placeholder,
            height = 38.dp,
            focusRequester = focusRequester,
            modifier = Modifier.weight(1f),
        )
        QingzhouGhostButton(
            text = "取消",
            onClick = onClose,
            contentColor = MaterialTheme.colorScheme.primary,
            height = 36.dp,
            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 10.dp),
        )
    }
}

/**
 * Unified Qingzhou sleek pill switch replacing chunky stock Material 3 Switch.
 */
@Composable
fun QingzhouSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val g = LocalQingzhouGlass.current
    val reduceMotion = LocalReduceMotion.current
    val trackColor by animateColorAsState(
        targetValue = when {
            !enabled -> MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.5f)
            checked -> g.switchCheckedTrack
            else -> g.switchUncheckedTrack
        },
        animationSpec = if (reduceMotion) snap() else tween(durationMillis = 180),
        label = "qz_switch_track",
    )
    val trackBorderColor by animateColorAsState(
        targetValue = when {
            !enabled -> Color.Transparent
            checked -> g.switchCheckedBorder
            g.isDark -> Color(0x2EA8D4FF)
            else -> Color.Transparent
        },
        animationSpec = if (reduceMotion) snap() else tween(durationMillis = 180),
        label = "qz_switch_border",
    )
    val thumbOffset by animateDpAsState(
        targetValue = if (checked) 18.dp else 0.dp,
        animationSpec = if (reduceMotion) snap() else spring(dampingRatio = 0.78f, stiffness = 500f),
        label = "qz_switch_thumb",
    )
    val interactionSource = remember { MutableInteractionSource() }
    Box(
        modifier = modifier
            .size(width = 44.dp, height = 26.dp)
            .clip(CircleShape)
            .background(trackColor)
            .border(width = if (g.isDark) 0.9.dp else 0.dp, color = trackBorderColor, shape = CircleShape)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = enabled,
                onClick = { onCheckedChange(!checked) },
            )
            .padding(3.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        val showThumbGlow = g.isDark && checked && enabled
        Box(
            modifier = Modifier
                .offset(x = thumbOffset)
                .size(20.dp)
                .drawBehind {
                    if (showThumbGlow && g.switchThumbGlow.alpha > 0f) {
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(g.switchThumbGlow, Color.Transparent),
                                radius = size.maxDimension * 0.95f,
                            ),
                            radius = size.maxDimension * 0.95f,
                        )
                    }
                }
                .clip(CircleShape)
                .background(g.switchThumbColor),
        )
    }
}

/**
 * Unified Qingzhou capsule chip replacing stock Material 3 FilterChip.
 * Asymmetric Day (ceramic indigo solid active) vs Night (etched moonlit rimmed crystal active).
 */
@Composable
fun QingzhouChip(
    selected: Boolean,
    onClick: () -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    leadingIcon: ImageVector? = null,
) {
    val g = LocalQingzhouGlass.current
    val reduceMotion = LocalReduceMotion.current
    val bgColor by animateColorAsState(
        targetValue = when {
            selected && g.isDark -> g.primaryBtnTop
            selected -> g.primaryBtnBottom
            else -> g.pillTop
        },
        animationSpec = if (reduceMotion) snap() else tween(150),
        label = "qz_chip_bg",
    )
    val borderColor by animateColorAsState(
        targetValue = when {
            selected -> g.primaryBtnBorder
            g.isDark -> g.rimStart.copy(alpha = 0.24f)
            else -> g.rimEnd.copy(alpha = 0.65f)
        },
        animationSpec = if (reduceMotion) snap() else tween(150),
        label = "qz_chip_border",
    )
    val textColor by animateColorAsState(
        targetValue = if (selected) {
            g.primaryBtnContent
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
        animationSpec = if (reduceMotion) snap() else tween(150),
        label = "qz_chip_fg",
    )
    val interactionSource = remember { MutableInteractionSource() }
    Surface(
        shape = CircleShape,
        color = bgColor,
        border = BorderStroke(if (selected) 0.95.dp else 0.7.dp, borderColor),
        modifier = modifier
            .clip(CircleShape)
            .clickable(
                interactionSource = interactionSource,
                indication = QingzhouShapeDiffusionIndication,
                onClick = onClick,
            )
            .qingzhouBouncePress(interactionSource, pressedScale = 0.95f),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 13.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterHorizontally),
        ) {
            if (leadingIcon != null) {
                Icon(
                    imageVector = leadingIcon,
                    contentDescription = null,
                    tint = textColor,
                    modifier = Modifier.size(15.dp),
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                color = textColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/**
 * Unified Qingzhou sleek pill snackbar replacing dark rectangular stock Material 3 Snackbar.
 */
@Composable
fun QingzhouSnackbarHost(
    hostState: SnackbarHostState,
    modifier: Modifier = Modifier,
) {
    val g = LocalQingzhouGlass.current
    SnackbarHost(
        hostState = hostState,
        modifier = modifier,
    ) { data ->
        Surface(
            shape = CircleShape,
            color = if (g.isDark) Color(0xEC131D30) else Color(0xF0182638),
            border = BorderStroke(
                width = 0.8.dp,
                color = if (g.isDark) Color(0x47A8D4FF) else Color.White.copy(alpha = 0.14f),
            ),
            shadowElevation = 2.dp,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 18.dp, vertical = 11.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = data.visuals.message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White.copy(alpha = 0.94f),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                data.visuals.actionLabel?.let { action ->
                    Text(
                        text = action,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = Color(0xFF93C5FD),
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable { data.performAction() }
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                    )
                }
            }
        }
    }
}

/**
 * Unified Qingzhou form text field replacing bulky stock Material 3 OutlinedTextField.
 * Clean label header + soft rounded pill container + focus-highlighted hairline border.
 */
@Composable
fun QingzhouTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    placeholder: String = "",
    singleLine: Boolean = true,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    trailingIcon: (@Composable () -> Unit)? = null,
) {
    val g = LocalQingzhouGlass.current
    val interactionSource = remember { MutableInteractionSource() }
    val focused by interactionSource.collectIsFocusedAsState()
    val borderColor by animateColorAsState(
        targetValue = when {
            focused -> MaterialTheme.colorScheme.primary.copy(alpha = if (g.isDark) 0.72f else 0.65f)
            g.isDark -> g.rimStart.copy(alpha = 0.24f)
            else -> g.rimEnd.copy(alpha = 0.65f)
        },
        animationSpec = tween(140),
        label = "qz_tf_border",
    )
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        if (label.isNotEmpty()) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = if (focused) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 4.dp),
            )
        }
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = g.inputFill,
            border = BorderStroke(if (focused) 1.dp else 0.75.dp, borderColor),
            modifier = Modifier
                .fillMaxWidth()
                .height(44.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(start = 14.dp, end = if (trailingIcon != null) 4.dp else 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier.weight(1f),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    if (value.isEmpty() && placeholder.isNotEmpty()) {
                        Text(
                            text = placeholder,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.58f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    BasicTextField(
                        value = value,
                        onValueChange = onValueChange,
                        singleLine = singleLine,
                        keyboardOptions = keyboardOptions,
                        visualTransformation = visualTransformation,
                        interactionSource = interactionSource,
                        textStyle = MaterialTheme.typography.bodyMedium.copy(
                            color = MaterialTheme.colorScheme.onSurface,
                        ),
                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                trailingIcon?.invoke()
            }
        }
    }
}

/**
 * Draw-phase one-shot staggered entrance for Home cold-start choreography.
 * Gently glides each section upward (16.dp -> 0.dp) with fade-in; never replays on tab switch.
 */
fun Modifier.qingzhouStaggerEntrance(
    started: Boolean,
    index: Int,
    coldStartFinished: Boolean = false,
    scrollDirection: Int = 1,
): Modifier = composed {
    val reduceMotion = LocalReduceMotion.current
    val density = LocalDensity.current
    val isScrollReveal = remember { coldStartFinished && started }
    val initialDirection = remember { scrollDirection }
    val startOffsetPx = with(density) {
        if (isScrollReveal) {
            (if (initialDirection >= 0) 16.dp else (-16).dp).toPx()
        } else {
            22.dp.toPx()
        }
    }
    val progress = remember { Animatable(if (reduceMotion) 1f else 0f) }
    LaunchedEffect(started, reduceMotion) {
        if (reduceMotion) {
            progress.snapTo(1f)
        } else if (started && progress.value < 1f) {
            if (!isScrollReveal) {
                kotlinx.coroutines.delay(index * 42L)
                progress.animateTo(
                    targetValue = 1f,
                    animationSpec = spring(dampingRatio = 0.86f, stiffness = 380f),
                )
            } else {
                progress.animateTo(
                    targetValue = 1f,
                    animationSpec = spring(dampingRatio = 0.88f, stiffness = 460f),
                )
            }
        }
    }
    this.graphicsLayer {
        val p = progress.value.coerceIn(0f, 1f)
        alpha = p
        val baseScale = if (isScrollReveal) 0.985f else 0.976f
        val s = baseScale + (1f - baseScale) * p
        scaleX = s
        scaleY = s
        translationY = (1f - p) * startOffsetPx
    }
}

/**
 * Crisp in-app cold-start launch splash curtain (~420ms) that seamlessly dissolves into
 * the staggered Home reveal, floating Dock rise, and Dynamic Island appearance.
 */
@Composable
fun QingzhouLaunchSplash(
    visible: Boolean,
    modifier: Modifier = Modifier,
) {
    val reduceMotion = LocalReduceMotion.current
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(1)),
        exit = fadeOut(tween(if (reduceMotion) 80 else 280, easing = EmphasizedDecelerateEasing)),
        modifier = modifier,
    ) {
        val logoScale = remember { Animatable(0.84f) }
        val logoAlpha = remember { Animatable(0f) }
        val textOffsetY = remember { Animatable(12f) }
        LaunchedEffect(Unit) {
            launch {
                logoAlpha.animateTo(1f, tween(220, easing = EmphasizedDecelerateEasing))
            }
            launch {
                logoScale.animateTo(1f, spring(dampingRatio = 0.78f, stiffness = 360f))
            }
            launch {
                textOffsetY.animateTo(0f, tween(260, easing = EmphasizedDecelerateEasing))
            }
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                androidx.compose.foundation.Image(
                    painter = androidx.compose.ui.res.painterResource(id = com.smbbrowser.app.R.drawable.ic_brand_logo),
                    contentDescription = "轻舟",
                    modifier = Modifier
                        .size(76.dp)
                        .graphicsLayer {
                            scaleX = logoScale.value
                            scaleY = logoScale.value
                            alpha = logoAlpha.value
                        }
                        .clip(RoundedCornerShape(22.dp)),
                )
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.graphicsLayer {
                        alpha = logoAlpha.value
                        translationY = textOffsetY.value
                    },
                ) {
                    Text(
                        text = "轻舟",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Text(
                        text = "轻盈局域网文件空间",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f),
                    )
                }
            }
        }
    }
}
