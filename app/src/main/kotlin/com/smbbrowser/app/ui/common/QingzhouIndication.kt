package com.smbbrowser.app.ui.common

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.IndicationNodeFactory
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.material3.LocalContentColor
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.node.CompositionLocalConsumerModifierNode
import androidx.compose.ui.node.DelegatableNode
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.currentValueOf
import androidx.compose.ui.node.invalidateDraw
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * Shape-conforming press diffusion indication for Qingzhou.
 *
 * Unlike Material's default circular ripple (which draws a round circle even inside
 * oval/capsule/stadium buttons), this draws a stadium/oval diffusion wave whose aspect
 * ratio matches the button's own bounds, originating near the press point and smoothly
 * expanding to fill the exact silhouette.
 */
object QingzhouShapeDiffusionIndication : IndicationNodeFactory {

    override fun create(interactionSource: InteractionSource): DelegatableNode =
        QingzhouShapeDiffusionNode(interactionSource)

    override fun equals(other: Any?): Boolean = other === this

    override fun hashCode(): Int = System.identityHashCode(this)
}

private class QingzhouShapeDiffusionNode(
    private val interactionSource: InteractionSource,
) : Modifier.Node(), DrawModifierNode, CompositionLocalConsumerModifierNode {

    private val expandProgress = Animatable(0f)
    private val alphaProgress = Animatable(0f)
    private var pressOffset: Offset? = null
    private var activeAnimJob: Job? = null
    private var releaseAnimJob: Job? = null

    override fun onAttach() {
        coroutineScope.launch {
            interactionSource.interactions.collect { interaction ->
                when (interaction) {
                    is PressInteraction.Press -> {
                        pressOffset = interaction.pressPosition
                        releaseAnimJob?.cancel()
                        activeAnimJob?.cancel()
                        activeAnimJob = coroutineScope.launch {
                            // Snap immediately to a visible attack alpha so the very first quick tap
                            // renders crisply on frame 1 even before a sheet/menu opens.
                            expandProgress.snapTo(0f)
                            alphaProgress.snapTo(0.85f)
                            launch {
                                alphaProgress.animateTo(
                                    targetValue = 1f,
                                    animationSpec = tween(durationMillis = 45, easing = FastOutSlowInEasing),
                                )
                            }
                            expandProgress.animateTo(
                                targetValue = 1f,
                                animationSpec = tween(durationMillis = 240, easing = FastOutSlowInEasing),
                            )
                        }
                        invalidateDraw()
                    }
                    is PressInteraction.Release,
                    is PressInteraction.Cancel,
                    -> {
                        releaseAnimJob?.cancel()
                        releaseAnimJob = coroutineScope.launch {
                            // Always let quick taps finish expanding into the full oval silhouette
                            // before fading out cleanly.
                            if (alphaProgress.value < 0.95f) {
                                alphaProgress.snapTo(1f)
                            }
                            if (expandProgress.value < 0.98f) {
                                expandProgress.animateTo(
                                    targetValue = 1f,
                                    animationSpec = tween(durationMillis = 150, easing = FastOutSlowInEasing),
                                )
                            }
                            alphaProgress.animateTo(
                                targetValue = 0f,
                                animationSpec = tween(durationMillis = 190, easing = FastOutSlowInEasing),
                            )
                            if (alphaProgress.value <= 0.001f) {
                                pressOffset = null
                            }
                        }
                    }
                }
            }
        }
    }

    override fun ContentDrawScope.draw() {
        drawContent()
        // Always read both Animatable values upfront so snapshot draw observation is active
        // from the very first composition frame.
        val a = alphaProgress.value
        val t = expandProgress.value.coerceIn(0f, 1f)
        if (a <= 0.004f || size.width <= 0f || size.height <= 0f) return

        val contentColor = currentValueOf(LocalContentColor)
        val isLightContent = contentColor.luminance() > 0.5f
        val baseAlpha = if (isLightContent) 0.20f else 0.13f
        val tintColor: Color = contentColor.copy(alpha = baseAlpha * a)

        // Expand proportionally to the component's own width & height (oval/capsule for pill buttons)
        val scale = 0.30f + 0.78f * t
        val w = size.width * scale
        val h = size.height * scale

        val origin = pressOffset ?: Offset(size.width * 0.5f, size.height * 0.5f)
        val centerX = origin.x + (size.width * 0.5f - origin.x) * t
        val centerY = origin.y + (size.height * 0.5f - origin.y) * t

        val radius = minOf(w, h) * 0.5f
        drawRoundRect(
            color = tintColor,
            topLeft = Offset(centerX - w * 0.5f, centerY - h * 0.5f),
            size = Size(w, h),
            cornerRadius = CornerRadius(radius, radius),
        )
    }
}
