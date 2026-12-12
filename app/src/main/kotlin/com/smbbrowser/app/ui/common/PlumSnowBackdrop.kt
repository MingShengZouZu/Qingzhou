package com.smbbrowser.app.ui.common

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.smbbrowser.app.R
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

/**
 * 3D Depth "Plum Blossoms in Snow" (踏雪寻梅) live atmospheric backdrop.
 *
 * Architecture:
 * - Layer 0 (0.22x parallax): Soft corner atmospheric mist + distant defocused snow motes.
 * - Layer 1 (0.72x parallax + 3D perspective tilt): Bespoke corner ink-wash plum branches
 *   (top-left hanging + bottom-right ascending), automatically crossfading between
 *   Song-style vermilion-ink Light theme and moonlit frost-white Dark theme.
 * - Layer 2 (0.95x parallax): Mid-field gently swaying snowflakes.
 * - Layer 3 (1.45x parallax): Soft foreground bokeh snow orbs creating genuine 3D lock-screen depth.
 *
 * Sensor & power discipline:
 * - Uses fused TYPE_ROTATION_VECTOR (fallback TYPE_GRAVITY) with adaptive posture re-centering.
 * - Automatically unregisters hardware sensors and halts frame clock when paused, in full-screen
 *   media viewers (`active == false`), or when `LocalReduceMotion` is enabled.
 * - Zero per-frame heap allocations (primitive FloatArray particle pool).
 */
@Composable
fun PlumSnowBackdrop(
    enabled: Boolean,
    active: Boolean,
    modifier: Modifier = Modifier,
) {
    if (!enabled) return

    val reduceMotion = LocalReduceMotion.current
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val density = LocalDensity.current
    val densityPx = density.density

    val darkBlend by animateFloatAsState(
        targetValue = if (isDark) 1f else 0f,
        animationSpec = tween(durationMillis = if (reduceMotion) 80 else 420),
        label = "plum_theme_blend",
    )

    // Lifecycle awareness so sensors & animation pause cleanly in background
    val lifecycleOwner = LocalLifecycleOwner.current
    var isResumed by remember { mutableStateOf(true) }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> isResumed = true
                Lifecycle.Event.ON_PAUSE, Lifecycle.Event.ON_STOP -> isResumed = false
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val animateLive = active && isResumed && !reduceMotion

    // Raw sensor targets written from SensorManager callback, smoothed at display refresh rate (120Hz)
    val sensorTarget = remember { FloatArray(2) } // [targetX, targetY] in [-1f, 1f]
    val context = LocalContext.current

    DisposableEffect(context, animateLive) {
        if (!animateLive) {
            sensorTarget[0] = 0f
            sensorTarget[1] = 0f
            return@DisposableEffect onDispose {}
        }
        val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        val rotSensor = sensorManager?.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
            ?: sensorManager?.getDefaultSensor(Sensor.TYPE_GAME_ROTATION_VECTOR)
        val gravSensor = if (rotSensor == null) {
            sensorManager?.getDefaultSensor(Sensor.TYPE_GRAVITY)
                ?: sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        } else null
        val chosen = rotSensor ?: gravSensor
        if (sensorManager == null || chosen == null) {
            return@DisposableEffect onDispose {}
        }

        val rotMatrix = FloatArray(9)
        val orientation = FloatArray(3)
        var hasBaseline = false
        var baseRoll = 0f
        var basePitch = 0f
        var lpX = 0f
        var lpY = 0f

        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                val rawRoll: Float
                val rawPitch: Float
                if (event.sensor.type == Sensor.TYPE_ROTATION_VECTOR ||
                    event.sensor.type == Sensor.TYPE_GAME_ROTATION_VECTOR
                ) {
                    SensorManager.getRotationMatrixFromVector(rotMatrix, event.values)
                    SensorManager.getOrientation(rotMatrix, orientation)
                    // orientation[1] = pitch, orientation[2] = roll (radians)
                    rawPitch = orientation[1]
                    rawRoll = orientation[2]
                } else {
                    val gx = event.values[0]
                    val gy = event.values[1]
                    val gz = event.values[2]
                    rawRoll = atan2(gx, gz)
                    rawPitch = atan2(gy, gz)
                }

                if (!hasBaseline) {
                    baseRoll = rawRoll
                    basePitch = rawPitch
                    hasBaseline = true
                } else {
                    // Gently adapt baseline to user's natural holding angle so parallax stays centered
                    val dRoll = angleDelta(rawRoll, baseRoll)
                    val dPitch = angleDelta(rawPitch, basePitch)
                    baseRoll = wrapAngle(baseRoll + dRoll * 0.0055f)
                    basePitch = wrapAngle(basePitch + dPitch * 0.0055f)
                }

                // ±24 degrees (~0.42 rad) maps smoothly to [-1f, 1f]
                val normX = (angleDelta(rawRoll, baseRoll) / 0.42f).coerceIn(-1f, 1f)
                val normY = (angleDelta(rawPitch, basePitch) / 0.42f).coerceIn(-1f, 1f)

                // Stage-1 sensor low-pass filter
                lpX += (normX - lpX) * 0.22f
                lpY += (normY - lpY) * 0.22f
                sensorTarget[0] = lpX
                sensorTarget[1] = lpY
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }

        sensorManager.registerListener(listener, chosen, SensorManager.SENSOR_DELAY_GAME)
        onDispose {
            sensorManager.unregisterListener(listener)
        }
    }

    // Smooth 120Hz parallax state + snow simulation clock
    var parallaxX by remember { mutableFloatStateOf(0f) }
    var parallaxY by remember { mutableFloatStateOf(0f) }
    var snowTick by remember { mutableFloatStateOf(0f) }

    val snowPool = remember { SnowParticlePool(seed = 20261212) }

    LaunchedEffect(animateLive) {
        if (!animateLive) {
            parallaxX = 0f
            parallaxY = 0f
            return@LaunchedEffect
        }
        var lastNanos = 0L
        while (true) {
            withFrameNanos { frameNanos ->
                val dt = if (lastNanos == 0L) {
                    0.016f
                } else {
                    ((frameNanos - lastNanos) / 1_000_000_000f).coerceIn(0.001f, 0.05f)
                }
                lastNanos = frameNanos

                // Stage-2 frame-rate-independent exponential smoothing (silky 120Hz feel)
                val alpha = 1f - exp(-7.2f * dt)
                parallaxX += (sensorTarget[0] - parallaxX) * alpha
                parallaxY += (sensorTarget[1] - parallaxY) * alpha

                snowPool.step(dt, windX = parallaxX * 0.032f)
                snowTick += dt
            }
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        // Layer 0: Subtle corner atmospheric mist (warm rice-paper blush in light, moonlit slate in dark)
        val tlMist = if (isDark) Color(0xFF1B2738).copy(alpha = 0.42f) else Color(0xFFF3E7E8).copy(alpha = 0.50f)
        val brMist = if (isDark) Color(0xFF1E2233).copy(alpha = 0.36f) else Color(0xFFEDF2F9).copy(alpha = 0.55f)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.radialGradient(
                        colors = listOf(tlMist, Color.Transparent),
                        center = Offset(0f, 0f),
                        radius = 900f,
                    ),
                )
                .background(
                    Brush.radialGradient(
                        colors = listOf(brMist, Color.Transparent),
                        center = Offset(1200f, 2400f),
                        radius = 1000f,
                    ),
                ),
        )

        // Layer 1A: Far defocused snow motes (behind plum branches, 0.30x parallax)
        SnowCanvasLayer(
            pool = snowPool,
            targetLayer = SnowParticlePool.LAYER_FAR,
            isDark = isDark,
            parallaxX = parallaxX,
            parallaxY = parallaxY,
            parallaxShiftDp = 5.5f,
            tick = snowTick,
        )

        // Layer 1B: Mid-depth bespoke ink-wash plum branches (0.72x parallax + subtle 3D tilt)
        val branchShiftX = with(density) { (parallaxX * 12f).dp.toPx() }
        val branchShiftY = with(density) { (parallaxY * 9.5f).dp.toPx() }
        val lightAlpha = (1f - darkBlend) * 0.66f
        val darkAlpha = darkBlend * 0.74f

        // Top-Left Hanging Plum Branch (oversized slightly off-edge so parallax never shows a seam)
        Box(
            modifier = Modifier
                .align(Alignment.TopStart)
                .offset(x = (-14).dp, y = (-8).dp)
                .width(248.dp)
                .graphicsLayer {
                    cameraDistance = 14f * densityPx
                    translationX = branchShiftX
                    translationY = branchShiftY
                    rotationY = parallaxX * 2.4f
                    rotationX = -parallaxY * 2.0f
                },
        ) {
            if (lightAlpha > 0.01f) {
                Image(
                    painter = painterResource(id = R.drawable.bg_plum_tl_light),
                    contentDescription = null,
                    contentScale = ContentScale.FillWidth,
                    modifier = Modifier
                        .width(248.dp)
                        .graphicsLayer { alpha = lightAlpha },
                )
            }
            if (darkAlpha > 0.01f) {
                Image(
                    painter = painterResource(id = R.drawable.bg_plum_tl_dark),
                    contentDescription = null,
                    contentScale = ContentScale.FillWidth,
                    modifier = Modifier
                        .width(210.dp)
                        .graphicsLayer { alpha = darkAlpha },
                )
            }
        }

        // Bottom-Right Ascending Plum Branch (subtle counter-depth shift for richer 3D parallax)
        Box(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .offset(x = 14.dp, y = 10.dp)
                .width(256.dp)
                .graphicsLayer {
                    cameraDistance = 14f * densityPx
                    translationX = branchShiftX * 1.08f
                    translationY = branchShiftY * 1.08f
                    rotationY = parallaxX * 2.6f
                    rotationX = -parallaxY * 2.2f
                },
        ) {
            if (lightAlpha > 0.01f) {
                Image(
                    painter = painterResource(id = R.drawable.bg_plum_br_light),
                    contentDescription = null,
                    contentScale = ContentScale.FillWidth,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .width(256.dp)
                        .graphicsLayer { alpha = lightAlpha },
                )
            }
            if (darkAlpha > 0.01f) {
                Image(
                    painter = painterResource(id = R.drawable.bg_plum_br_dark),
                    contentDescription = null,
                    contentScale = ContentScale.FillWidth,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .width(228.dp)
                        .graphicsLayer { alpha = darkAlpha },
                )
            }
        }

        // Layer 2: Mid-field snowflakes (in front of plum branches, 1.0x parallax)
        SnowCanvasLayer(
            pool = snowPool,
            targetLayer = SnowParticlePool.LAYER_MID,
            isDark = isDark,
            parallaxX = parallaxX,
            parallaxY = parallaxY,
            parallaxShiftDp = 16f,
            tick = snowTick,
        )

        // Layer 3: Foreground bokeh snow orbs (strong 1.48x depth parallax)
        SnowCanvasLayer(
            pool = snowPool,
            targetLayer = SnowParticlePool.LAYER_NEAR,
            isDark = isDark,
            parallaxX = parallaxX,
            parallaxY = parallaxY,
            parallaxShiftDp = 26f,
            tick = snowTick,
        )
    }
}

@Composable
private fun SnowCanvasLayer(
    pool: SnowParticlePool,
    targetLayer: Int,
    isDark: Boolean,
    parallaxX: Float,
    parallaxY: Float,
    parallaxShiftDp: Float,
    tick: Float,
) {
    // Snow palette tuned for crisp visibility on BOTH light rice-paper and dark moonlight surfaces
    val coreColor = if (isDark) Color(0xFFF6FAFF) else Color(0xFFFFFFFF)
    val haloColor = if (isDark) Color(0xFFBFD7FF) else Color(0xFFB5C7E0)

    Canvas(modifier = Modifier.fillMaxSize()) {
        // Read tick so Canvas invalidates cleanly each frame without recomposing the parent tree
        @Suppress("UNUSED_VARIABLE")
        val frameSync = tick
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas

        val shiftX = parallaxX * parallaxShiftDp.dp.toPx()
        val shiftY = parallaxY * parallaxShiftDp.dp.toPx() * 0.72f
        val dPx = density

        for (i in 0 until pool.count) {
            if (pool.layer[i] != targetLayer) continue

            val rawX = pool.x[i] * w + shiftX
            val rawY = pool.y[i] * h + shiftY
            // Seamless modulo wrap so particles never clip or leave empty borders during tilt
            val cx = ((rawX % w) + w) % w
            val cy = ((rawY % h) + h) % h
            val r = pool.radiusDp[i] * dPx
            val a = pool.alpha[i] * (if (isDark) 1.0f else 0.92f)
            val center = Offset(cx, cy)

            when (targetLayer) {
                SnowParticlePool.LAYER_FAR -> {
                    drawCircle(
                        color = haloColor.copy(alpha = a * 0.55f),
                        radius = r * 1.45f,
                        center = center,
                    )
                    drawCircle(
                        color = coreColor.copy(alpha = a),
                        radius = r,
                        center = center,
                    )
                }
                SnowParticlePool.LAYER_MID -> {
                    drawCircle(
                        color = haloColor.copy(alpha = a * (if (isDark) 0.28f else 0.45f)),
                        radius = r * 1.7f,
                        center = center,
                    )
                    drawCircle(
                        color = coreColor.copy(alpha = a),
                        radius = r,
                        center = center,
                    )
                }
                else -> {
                    // Foreground soft bokeh snow orb (3 concentric translucent rings, zero allocation)
                    drawCircle(
                        color = haloColor.copy(alpha = a * (if (isDark) 0.16f else 0.28f)),
                        radius = r * 1.85f,
                        center = center,
                    )
                    drawCircle(
                        color = haloColor.copy(alpha = a * (if (isDark) 0.30f else 0.42f)),
                        radius = r * 1.15f,
                        center = center,
                    )
                    drawCircle(
                        color = coreColor.copy(alpha = a * 0.78f),
                        radius = r * 0.62f,
                        center = center,
                    )
                }
            }
        }
    }
}

/**
 * Primitive-array zero-GC particle pool across 3 depth strata.
 */
private class SnowParticlePool(seed: Int) {
    val count = 46
    val x = FloatArray(count)        // normalized [0..1]
    val y = FloatArray(count)        // normalized [0..1]
    val radiusDp = FloatArray(count)
    val speedY = FloatArray(count)   // normalized screen-heights per second
    val swayAmp = FloatArray(count)  // normalized horizontal sway velocity
    val swayFreq = FloatArray(count)
    val phase = FloatArray(count)
    val alpha = FloatArray(count)
    val layer = IntArray(count)

    private var elapsed = 0f

    init {
        val rng = Random(seed)
        for (i in 0 until count) {
            x[i] = rng.nextFloat()
            y[i] = rng.nextFloat()
            phase[i] = rng.nextFloat() * (2f * PI.toFloat())
            when {
                i < 22 -> {
                    // Far layer: tiny slow distant snow motes
                    layer[i] = LAYER_FAR
                    radiusDp[i] = 1.1f + rng.nextFloat() * 0.9f
                    speedY[i] = 0.016f + rng.nextFloat() * 0.012f
                    swayAmp[i] = 0.004f + rng.nextFloat() * 0.004f
                    swayFreq[i] = 0.45f + rng.nextFloat() * 0.35f
                    alpha[i] = 0.26f + rng.nextFloat() * 0.20f
                }
                i < 39 -> {
                    // Mid layer: crisp swaying snowflakes
                    layer[i] = LAYER_MID
                    radiusDp[i] = 2.0f + rng.nextFloat() * 1.5f
                    speedY[i] = 0.032f + rng.nextFloat() * 0.020f
                    swayAmp[i] = 0.009f + rng.nextFloat() * 0.007f
                    swayFreq[i] = 0.65f + rng.nextFloat() * 0.45f
                    alpha[i] = 0.40f + rng.nextFloat() * 0.26f
                }
                else -> {
                    // Foreground layer: larger soft bokeh snow orbs
                    layer[i] = LAYER_NEAR
                    radiusDp[i] = 4.6f + rng.nextFloat() * 3.0f
                    speedY[i] = 0.056f + rng.nextFloat() * 0.026f
                    swayAmp[i] = 0.015f + rng.nextFloat() * 0.009f
                    swayFreq[i] = 0.80f + rng.nextFloat() * 0.50f
                    alpha[i] = 0.24f + rng.nextFloat() * 0.16f
                }
            }
        }
    }

    fun step(dt: Float, windX: Float) {
        elapsed += dt
        for (i in 0 until count) {
            val layerWindScale = when (layer[i]) {
                LAYER_FAR -> 0.45f
                LAYER_MID -> 1.0f
                else -> 1.55f
            }
            val sway = sin(elapsed * swayFreq[i] + phase[i]) * swayAmp[i]
            var nx = x[i] + (sway + windX * layerWindScale) * dt
            var ny = y[i] + speedY[i] * dt
            if (ny > 1.03f) {
                ny -= 1.06f
                nx = (nx + 0.13f * (i % 5)) % 1f
            }
            if (nx < 0f) nx += 1f else if (nx > 1f) nx -= 1f
            x[i] = nx
            y[i] = ny
        }
    }

    companion object {
        const val LAYER_FAR = 0
        const val LAYER_MID = 1
        const val LAYER_NEAR = 2
    }
}

private fun angleDelta(target: Float, base: Float): Float {
    val diff = target - base
    return atan2(sin(diff), cos(diff))
}

private fun wrapAngle(angle: Float): Float = atan2(sin(angle), cos(angle))
