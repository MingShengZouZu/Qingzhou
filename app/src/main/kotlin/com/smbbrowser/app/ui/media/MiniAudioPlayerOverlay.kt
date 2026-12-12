package com.smbbrowser.app.ui.media

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.IntOffset
import kotlin.math.roundToInt
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.smbbrowser.app.data.media.AudioPlaybackManager
import com.smbbrowser.app.data.storage.MiniPlayerSide
import com.smbbrowser.app.ui.media.EdgeDockedAudioHandle
import kotlinx.coroutines.delay
import com.smbbrowser.app.ui.common.EmphasizedDecelerateEasing
import com.smbbrowser.app.ui.media.MiniAudioPlayerBar
import com.smbbrowser.app.AppNavigationViewModel

@Composable
fun MiniAudioPlayerOverlay(
    allowOnRoute: Boolean,
    defaultSide: MiniPlayerSide,
    hasRightFab: Boolean,
    bottomPadding: Dp,
    thumbnailLoader: com.smbbrowser.app.data.media.ThumbnailLoader,
    navViewModel: AppNavigationViewModel,
    modifier: Modifier = Modifier,
) {
    val audioPlayback by AudioPlaybackManager.state.collectAsState()
    val showMiniAudioBar = allowOnRoute && audioPlayback.hasActiveTrack
    var miniCoverArt by remember(audioPlayback.server?.id, audioPlayback.item?.path) {
        mutableStateOf<ImageBitmap?>(
            if (audioPlayback.server != null && audioPlayback.item != null) {
                thumbnailLoader.getFromMemory(audioPlayback.server!!, audioPlayback.item!!)
            } else {
                null
            },
        )
    }
    LaunchedEffect(audioPlayback.server?.id, audioPlayback.item?.path) {
        val srv = audioPlayback.server
        val itm = audioPlayback.item
        if (srv != null && itm != null && miniCoverArt == null) {
            miniCoverArt = thumbnailLoader.loadThumbnail(srv, itm)
        }
    }

    var dockedSide by remember { mutableStateOf(defaultSide) }
    var isEdgeCollapsed by remember { mutableStateOf(false) }
    var interactionTick by remember { mutableIntStateOf(0) }

    // Sync when user changes default side in Settings
    LaunchedEffect(defaultSide) {
        dockedSide = defaultSide
        isEdgeCollapsed = false
        interactionTick++
    }

    // Briefly expand when a new track starts
    LaunchedEffect(audioPlayback.item?.path) {
        if (audioPlayback.hasActiveTrack) {
            isEdgeCollapsed = false
            interactionTick++
        }
    }

    // Auto-collapse smoothly to the nearest edge after idle period
    LaunchedEffect(showMiniAudioBar, isEdgeCollapsed, interactionTick) {
        if (showMiniAudioBar && !isEdgeCollapsed) {
            delay(4500L)
            isEdgeCollapsed = true
        }
    }

    val isLeft = dockedSide == MiniPlayerSide.LEFT
    val targetBottomPadding = if (!isLeft && hasRightFab) {
        bottomPadding + 72.dp
    } else {
        bottomPadding
    }
    val animatedBottomPadding by animateDpAsState(
        targetValue = targetBottomPadding,
        animationSpec = spring(
            dampingRatio = 0.68f,
            stiffness = 380f,
        ),
        label = "mini_audio_bottom_padding",
    )
    val density = LocalDensity.current
    val collapseThresholdPx = with(density) { 36.dp.toPx() }
    val switchSideThresholdPx = with(density) { 96.dp.toPx() }

    // Persistent vertical drag offset (clamped strictly inside safe top/bottom limits)
    var userVerticalOffsetPx by remember { mutableFloatStateOf(0f) }
    var activeDragX by remember { mutableFloatStateOf(0f) }
    var isDraggingMini by remember { mutableStateOf(false) }

    val animatedDragX by animateFloatAsState(
        targetValue = if (isDraggingMini) activeDragX else 0f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 420f),
        label = "mini_audio_drag_x",
    )
    val dragLiftScale by animateFloatAsState(
        targetValue = if (isDraggingMini) 1.035f else 1f,
        animationSpec = spring(dampingRatio = 0.70f, stiffness = 460f),
        label = "mini_audio_drag_scale",
    )

    BoxWithConstraints(modifier = modifier) {
        val totalHeightPx = with(density) { maxHeight.toPx() }
        val topSafeZonePx = with(density) { 126.dp.toPx() }
        val bottomAnchorPx = with(density) { (animatedBottomPadding + 74.dp).toPx() }
        val maxUpwardPx = (totalHeightPx - topSafeZonePx - bottomAnchorPx).coerceAtLeast(0f)
        val clampedVerticalOffsetPx = userVerticalOffsetPx.coerceIn(-maxUpwardPx, 0f)
        val animatedVerticalOffsetPx by animateFloatAsState(
            targetValue = clampedVerticalOffsetPx,
            animationSpec = spring(dampingRatio = 0.76f, stiffness = 440f),
            label = "mini_audio_drag_y",
        )

        AnimatedVisibility(
            visible = showMiniAudioBar,
            enter = fadeIn(tween(190, easing = EmphasizedDecelerateEasing)) +
                scaleIn(
                    initialScale = 0.88f,
                    animationSpec = spring(dampingRatio = 0.74f, stiffness = 400f),
                ) +
                slideInVertically(
                    animationSpec = spring(dampingRatio = 0.76f, stiffness = 380f),
                ) { it / 2 },
            exit = fadeOut(tween(140)) +
                scaleOut(targetScale = 0.88f, animationSpec = tween(140)) +
                slideOutVertically(tween(150)) { it / 2 },
            modifier = Modifier
                .align(if (isLeft) Alignment.BottomStart else Alignment.BottomEnd)
                .padding(bottom = animatedBottomPadding)
                .offset {
                    IntOffset(
                        x = animatedDragX.roundToInt(),
                        y = animatedVerticalOffsetPx.roundToInt(),
                    )
                }
                .graphicsLayer {
                    scaleX = dragLiftScale
                    scaleY = dragLiftScale
                },
        ) {
            val edgeOrigin = TransformOrigin(if (isLeft) 0f else 1f, 0.5f)
            AnimatedContent(
                targetState = isEdgeCollapsed,
                transitionSpec = {
                    if (targetState) {
                        // Crisp elastic shrink into edge-docked handle
                        (fadeIn(tween(170)) +
                            scaleIn(
                                initialScale = 0.60f,
                                transformOrigin = edgeOrigin,
                                animationSpec = spring(dampingRatio = 0.72f, stiffness = 440f),
                            ) +
                            slideInHorizontally(
                                animationSpec = spring(dampingRatio = 0.76f, stiffness = 420f),
                            ) { if (isLeft) -it else it }) togetherWith
                            (fadeOut(tween(130)) +
                                scaleOut(
                                    targetScale = 0.52f,
                                    transformOrigin = edgeOrigin,
                                    animationSpec = tween(170),
                                ) +
                                slideOutHorizontally(
                                    animationSpec = tween(170),
                                ) { if (isLeft) -it / 2 else it / 2 })
                    } else {
                        // Smooth elastic bloom outward from edge into full floating bar
                        (fadeIn(tween(180)) +
                            scaleIn(
                                initialScale = 0.58f,
                                transformOrigin = edgeOrigin,
                                animationSpec = spring(dampingRatio = 0.72f, stiffness = 390f),
                            ) +
                            slideInHorizontally(
                                animationSpec = spring(dampingRatio = 0.76f, stiffness = 390f),
                            ) { if (isLeft) -it / 2 else it / 2 }) togetherWith
                            (fadeOut(tween(110)) +
                                scaleOut(
                                    targetScale = 0.56f,
                                    transformOrigin = edgeOrigin,
                                    animationSpec = tween(130),
                                ) +
                                slideOutHorizontally(
                                    animationSpec = tween(130),
                                ) { if (isLeft) -it else it })
                    }
                },
                label = "mini_audio_edge_dock",
                modifier = Modifier.pointerInput(isLeft, isEdgeCollapsed, maxUpwardPx) {
                    detectDragGestures(
                        onDragStart = {
                            isDraggingMini = true
                            activeDragX = 0f
                            interactionTick++
                        },
                        onDrag = { change, dragAmount ->
                            change.consume()
                            activeDragX = (activeDragX + dragAmount.x).coerceIn(-180f, 180f)
                            userVerticalOffsetPx = (userVerticalOffsetPx + dragAmount.y)
                                .coerceIn(-maxUpwardPx, 0f)
                        },
                        onDragEnd = {
                            val dx = activeDragX
                            isDraggingMini = false
                            activeDragX = 0f
                            if (isEdgeCollapsed) {
                                if ((isLeft && dx > collapseThresholdPx) ||
                                    (!isLeft && dx < -collapseThresholdPx)
                                ) {
                                    isEdgeCollapsed = false
                                    interactionTick++
                                }
                            } else {
                                when {
                                    isLeft && dx > switchSideThresholdPx -> {
                                        dockedSide = MiniPlayerSide.RIGHT
                                        interactionTick++
                                    }
                                    !isLeft && dx < -switchSideThresholdPx -> {
                                        dockedSide = MiniPlayerSide.LEFT
                                        interactionTick++
                                    }
                                    (isLeft && dx < -collapseThresholdPx) ||
                                        (!isLeft && dx > collapseThresholdPx) -> {
                                        isEdgeCollapsed = true
                                    }
                                }
                            }
                        },
                        onDragCancel = {
                            isDraggingMini = false
                            activeDragX = 0f
                        },
                    )
                },
            ) { collapsed ->
                if (collapsed) {
                    EdgeDockedAudioHandle(
                        state = audioPlayback,
                        coverArt = miniCoverArt,
                        isLeftSide = isLeft,
                        onExpand = {
                            isEdgeCollapsed = false
                            interactionTick++
                        },
                    )
                } else {
                    val startPad = if (isLeft) 16.dp else if (hasRightFab) 16.dp else 16.dp
                    val endPad = if (isLeft && hasRightFab) 88.dp else 16.dp
                    MiniAudioPlayerBar(
                        state = audioPlayback,
                        coverArt = miniCoverArt,
                        onOpenFullPlayer = {
                            interactionTick++
                            val srv = audioPlayback.server
                            val itm = audioPlayback.item
                            if (srv != null && itm != null) {
                                navViewModel.setLaunchOrigin(if (isLeft) 0.22f else 0.78f, 0.90f)
                                navViewModel.openAudio(srv, itm, audioPlayback.playlist, audioPlayback.lyricsCandidates)
                            }
                        },
                        onTogglePlayPause = {
                            interactionTick++
                            AudioPlaybackManager.togglePlayPause()
                        },
                        onStop = { AudioPlaybackManager.stop() },
                        modifier = Modifier.padding(start = startPad, end = endPad),
                    )
                }
            }
        }
    }
}
