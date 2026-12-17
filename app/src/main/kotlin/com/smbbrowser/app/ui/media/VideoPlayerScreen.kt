@file:Suppress("DEPRECATION")

package com.smbbrowser.app.ui.media

import android.content.Context
import android.content.pm.ActivityInfo
import android.media.AudioManager
import android.net.Uri
import android.provider.Settings
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.activity.compose.BackHandler
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import com.smbbrowser.app.ui.common.QingzhouSpinner
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.MergingMediaSource
import androidx.media3.exoplayer.source.ProgressiveMediaSource
import androidx.media3.exoplayer.source.SingleSampleMediaSource
import androidx.media3.ui.PlayerView
import com.smbbrowser.app.data.model.SmbFileItem
import com.smbbrowser.app.data.model.SmbServer
import com.smbbrowser.app.data.smb.SmbClientManager
import com.smbbrowser.app.data.smb.SmbDataSource
import com.smbbrowser.app.ui.common.QingzhouProgressBar
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt
import com.smbbrowser.app.ui.common.QingzhouIcons
import com.smbbrowser.app.ui.common.QingzhouMediaIcons

private val SPEED_OPTIONS = listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 2.0f)

private enum class GestureAxis { NONE, HORIZONTAL, BRIGHTNESS, VOLUME }

private data class CompactHudState(
    val icon: ImageVector,
    val label: String,
    val progress: Float? = null,
)

@Suppress("CyclomaticComplexMethod")
@OptIn(UnstableApi::class)
@Composable
fun VideoPlayerScreen(
    server: SmbServer,
    item: SmbFileItem,
    playlist: List<SmbFileItem> = listOf(item),
    subtitleCandidates: List<SmbFileItem> = emptyList(),
    smbClient: SmbClientManager,
    onSelectEpisode: (SmbFileItem) -> Unit = {},
    onDownload: () -> Unit,
    onOpenExternal: () -> Unit = {},
    onClose: () -> Unit,
) {
    val episodes = remember(playlist, item.path) {
        if (playlist.any { it.path == item.path }) playlist else listOf(item)
    }
    val currentEpisodeIndex = remember(episodes, item.path) {
        episodes.indexOfFirst { it.path == item.path }.coerceAtLeast(0)
    }
    val hasPrevEpisode = currentEpisodeIndex > 0
    val hasNextEpisode = currentEpisodeIndex in 0 until episodes.lastIndex
    var episodeMenuExpanded by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    val audioManager = remember(context) {
        context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    }

    var isLandscapeFullscreen by remember { mutableStateOf(false) }
    var playbackSpeed by remember { mutableFloatStateOf(1.0f) }
    var isHolding2x by remember { mutableStateOf(false) }
    var isSpeedLocked by remember { mutableStateOf(false) }
    var speedMenuExpanded by remember { mutableStateOf(false) }
    var subtitleMenuExpanded by remember { mutableStateOf(false) }
    var showTechStats by remember { mutableStateOf(false) }
    var selectedSubtitle by remember(item.path, subtitleCandidates) {
        mutableStateOf(findBestMatchingSubtitle(item.name, subtitleCandidates))
    }
    var subtitleStatusHint by remember { mutableStateOf<String?>(null) }

    var controlsVisible by remember { mutableStateOf(true) }
    var interactionNonce by remember { mutableIntStateOf(0) }
    var isPlaying by remember { mutableStateOf(true) }
    var isBuffering by remember { mutableStateOf(true) }
    var positionMs by remember { mutableLongStateOf(0L) }
    var durationMs by remember { mutableLongStateOf(0L) }
    var isScrubbing by remember { mutableStateOf(false) }
    var sliderPos by remember { mutableFloatStateOf(0f) }
    var hudState by remember { mutableStateOf<CompactHudState?>(null) }

    BackHandler {
        if (isLandscapeFullscreen) {
            isLandscapeFullscreen = false
        } else {
            onClose()
        }
    }

    val videoMediaSource = remember(server.id, server.shareName, item.path) {
        val dataSourceFactory = SmbDataSource.Factory(server, item.path, smbClient)
        val mediaUri = Uri.parse("smb://${server.host}/${Uri.encode(item.path)}")
        ProgressiveMediaSource.Factory(dataSourceFactory)
            .createMediaSource(MediaItem.fromUri(mediaUri))
    }

    val latestEpisodes by rememberUpdatedState(episodes)
    val latestEpisodeIndex by rememberUpdatedState(currentEpisodeIndex)
    val latestOnSelectEpisode by rememberUpdatedState(onSelectEpisode)

    // Reuse a single ExoPlayer across episode switches so PlayerView's Surface stays bound
    // and landscape fullscreen / playback speed are preserved seamlessly.
    val player = remember(context) {
        ExoPlayer.Builder(context).build()
    }

    var appliedSubtitlePath by remember(videoMediaSource) { mutableStateOf<String?>(null) }

    LaunchedEffect(videoMediaSource) {
        isBuffering = true
        positionMs = 0L
        durationMs = 0L
        sliderPos = 0f
        isScrubbing = false
        subtitleStatusHint = null
        appliedSubtitlePath = null
        player.setMediaSource(videoMediaSource, /* resetPosition = */ true)
        player.setPlaybackSpeed(if (isHolding2x) 2.0f else playbackSpeed)
        player.playWhenReady = true
        player.prepare()
    }

    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                isBuffering = playbackState == Player.STATE_BUFFERING
                val eps = latestEpisodes
                val idx = latestEpisodeIndex
                if (playbackState == Player.STATE_ENDED && idx in 0 until eps.lastIndex) {
                    latestOnSelectEpisode(eps[idx + 1])
                }
            }
        }
        player.addListener(listener)
        onDispose {
            player.removeListener(listener)
            player.release()
            activity?.let { act ->
                act.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                val insetsController = WindowCompat.getInsetsController(act.window, act.window.decorView)
                insetsController.show(WindowInsetsCompat.Type.systemBars())
            }
        }
    }

    // Poll playback position smoothly
    LaunchedEffect(player) {
        while (true) {
            val dur = player.duration.takeIf { it > 0L } ?: 0L
            val pos = player.currentPosition.coerceAtLeast(0L)
            durationMs = dur
            positionMs = pos
            if (!isScrubbing && dur > 0L) {
                sliderPos = (pos.toFloat() / dur.toFloat()).coerceIn(0f, 1f)
            }
            delay(250L)
        }
    }

    // Auto-hide custom controls after 3.5s while playing
    val anyMenuOpen = speedMenuExpanded || subtitleMenuExpanded || episodeMenuExpanded
    val canAutoHide = controlsVisible && isPlaying && !isScrubbing
    LaunchedEffect(canAutoHide, interactionNonce, anyMenuOpen) {
        if (canAutoHide && !anyMenuOpen) {
            delay(3500L)
            controlsVisible = false
        }
    }

    // Apply external subtitle for the active episode
    LaunchedEffect(videoMediaSource, selectedSubtitle) {
        val sub = selectedSubtitle
        if (sub == null) {
            if (appliedSubtitlePath != null) {
                val pos = player.currentPosition.coerceAtLeast(0L)
                val play = player.playWhenReady
                player.setMediaSource(videoMediaSource, pos)
                player.prepare()
                player.playWhenReady = play
                appliedSubtitlePath = null
                subtitleStatusHint = null
            }
            return@LaunchedEffect
        }
        if (sub.path == appliedSubtitlePath) return@LaunchedEffect

        val cachedSubFile = withContext(Dispatchers.IO) {
            val bytes = smbClient.readFileBytes(server, sub.path, maxBytes = 10 * 1024 * 1024).getOrNull()
                ?: return@withContext null
            val subDir = File(context.cacheDir, "preview/subtitles").apply { mkdirs() }
            val safeName = sub.name.replace(Regex("[\\\\/:*?\"<>|]"), "_")
            File(subDir, safeName).apply { writeBytes(bytes) }
        }

        if (cachedSubFile != null) {
            val subConfig = MediaItem.SubtitleConfiguration.Builder(Uri.fromFile(cachedSubFile))
                .setMimeType(subtitleMimeType(sub.extension))
                .setLanguage("zh")
                .setSelectionFlags(C.SELECTION_FLAG_DEFAULT)
                .build()
            val subSource = SingleSampleMediaSource.Factory(DefaultDataSource.Factory(context))
                .createMediaSource(subConfig, C.TIME_UNSET)
            val merged = MergingMediaSource(videoMediaSource, subSource)

            val pos = player.currentPosition.coerceAtLeast(0L)
            val play = player.playWhenReady
            player.setMediaSource(merged, pos)
            player.prepare()
            player.playWhenReady = play
            appliedSubtitlePath = sub.path
            subtitleStatusHint = sub.name
        }
    }

    val effectiveSpeed = if (isHolding2x) 2.0f else playbackSpeed
    LaunchedEffect(effectiveSpeed) {
        player.setPlaybackSpeed(effectiveSpeed)
    }

    LaunchedEffect(isLandscapeFullscreen) {
        val act = activity ?: return@LaunchedEffect
        val window = act.window
        val insetsController = WindowCompat.getInsetsController(window, window.decorView)
        insetsController.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        if (isLandscapeFullscreen) {
            act.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            insetsController.hide(WindowInsetsCompat.Type.systemBars())
        } else {
            act.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            insetsController.show(WindowInsetsCompat.Type.systemBars())
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black),
    ) {
        // Layer 1: Native SurfaceView video + subtitle surface (maximum 4K/HDR playback stability)
        AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    this.player = player
                    useController = false
                    keepScreenOn = true
                    layoutParams = FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT,
                    )
                }
            },
            update = { view ->
                if (view.player !== player) {
                    view.player = player
                }
            },
            onRelease = { view ->
                view.player = null
            },
            modifier = Modifier.fillMaxSize(),
        )

        // Layer 2: Full-screen gesture layer (sits BELOW our Compose controls so buttons always click cleanly!)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(player, activity, audioManager) {
                    var lastTapTime = 0L
                    val touchSlopPx = viewConfiguration.touchSlop.coerceAtLeast(18f)

                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val downX = down.position.x
                        val downY = down.position.y
                        val widthPx = size.width.coerceAtLeast(1)
                        val heightPx = size.height.coerceAtLeast(1)
                        val isRightHalf = downX >= widthPx * 0.5f

                        var axis = GestureAxis.NONE
                        var totalDx = 0f
                        var totalDy = 0f
                        var hold2xEngaged = false
                        var holdLockedNow = false
                        var movedPastSlop = false

                        val startPosMs = player.currentPosition.coerceAtLeast(0L)
                        var targetSeekMs = startPosMs

                        val winBright = activity?.window?.attributes?.screenBrightness ?: -1f
                        val startBrightness = if (winBright in 0f..1f) {
                            winBright
                        } else {
                            runCatching {
                                Settings.System.getInt(
                                    context.contentResolver,
                                    Settings.System.SCREEN_BRIGHTNESS,
                                ) / 255f
                            }.getOrDefault(0.5f)
                        }
                        val maxVol = audioManager?.getStreamMaxVolume(AudioManager.STREAM_MUSIC)?.coerceAtLeast(1) ?: 15
                        val startVolume = (audioManager?.getStreamVolume(AudioManager.STREAM_MUSIC) ?: 0).toFloat() / maxVol.toFloat()

                        var pointerUp = false
                        val waitResult = withTimeoutOrNull(280L) {
                            while (true) {
                                val event = awaitPointerEvent(PointerEventPass.Main)
                                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                if (!change.pressed) {
                                    pointerUp = true
                                    break
                                }
                                val delta = change.positionChange()
                                totalDx += delta.x
                                totalDy += delta.y
                                if (abs(totalDx) > touchSlopPx || abs(totalDy) > touchSlopPx) {
                                    movedPastSlop = true
                                    break
                                }
                            }
                            true
                        }

                        if (pointerUp) {
                            val now = System.currentTimeMillis()
                            if (now - lastTapTime <= 280L) {
                                lastTapTime = 0L
                                if (player.isPlaying) player.pause() else player.play()
                            } else {
                                lastTapTime = now
                                controlsVisible = !controlsVisible
                                interactionNonce++
                            }
                            return@awaitEachGesture
                        }

                        var lockAnchorY = downY
                        if (waitResult == null && !movedPastSlop && isRightHalf) {
                            hold2xEngaged = true
                            isHolding2x = true
                            holdLockedNow = isSpeedLocked
                            lockAnchorY = downY
                            hudState = CompactHudState(
                                icon = if (isSpeedLocked) QingzhouIcons.Lock else QingzhouMediaIcons.FastForward,
                                label = if (isSpeedLocked) "2.0x 已锁定 · 上滑取消" else "2.0x · 下滑锁定",
                            )
                        }

                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Main)
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            if (!change.pressed) break

                            val delta = change.positionChange()
                            totalDx += delta.x
                            totalDy += delta.y

                            if (hold2xEngaged) {
                                change.consume()
                                val downDrag = change.position.y - downY
                                if (!holdLockedNow && downDrag > 96f) {
                                    holdLockedNow = true
                                    lockAnchorY = change.position.y
                                    isSpeedLocked = true
                                    playbackSpeed = 2.0f
                                    hudState = CompactHudState(
                                        icon = QingzhouIcons.Lock,
                                        label = "2.0x 已锁定 · 上滑取消",
                                    )
                                } else if (holdLockedNow) {
                                    if (change.position.y > lockAnchorY) {
                                        lockAnchorY = change.position.y
                                    } else if (change.position.y < lockAnchorY - 72f) {
                                        holdLockedNow = false
                                        isSpeedLocked = false
                                        playbackSpeed = 1.0f
                                        hudState = CompactHudState(
                                            icon = QingzhouMediaIcons.FastForward,
                                            label = "2.0x · 下滑锁定",
                                        )
                                    }
                                }
                                continue
                            }

                            if (axis == GestureAxis.NONE && (abs(totalDx) > touchSlopPx || abs(totalDy) > touchSlopPx)) {
                                axis = if (abs(totalDx) > abs(totalDy)) {
                                    GestureAxis.HORIZONTAL
                                } else if (!isRightHalf) {
                                    GestureAxis.BRIGHTNESS
                                } else {
                                    GestureAxis.VOLUME
                                }
                            }

                            when (axis) {
                                GestureAxis.HORIZONTAL -> {
                                    change.consume()
                                    val duration = player.duration.takeIf { it > 0L } ?: 0L
                                    val deltaMs = ((totalDx / widthPx) * 90_000f).toLong()
                                    targetSeekMs = if (duration > 0L) {
                                        (startPosMs + deltaMs).coerceIn(0L, duration)
                                    } else {
                                        (startPosMs + deltaMs).coerceAtLeast(0L)
                                    }
                                    val sign = if (deltaMs >= 0L) "+" else "-"
                                    val icon = if (deltaMs >= 0L) QingzhouMediaIcons.FastForward else QingzhouMediaIcons.FastRewind
                                    hudState = CompactHudState(
                                        icon = icon,
                                        label = "$sign${formatDurationMs(abs(deltaMs))}  ${formatDurationMs(targetSeekMs)}",
                                    )
                                }
                                GestureAxis.BRIGHTNESS -> {
                                    change.consume()
                                    val next = (startBrightness - totalDy / (heightPx * 0.85f)).coerceIn(0.02f, 1f)
                                    activity?.window?.let { win ->
                                        val lp = win.attributes
                                        lp.screenBrightness = next
                                        win.attributes = lp
                                    }
                                    hudState = CompactHudState(
                                        icon = QingzhouMediaIcons.Brightness,
                                        label = "亮度 ${(next * 100).roundToInt()}%",
                                        progress = next,
                                    )
                                }
                                GestureAxis.VOLUME -> {
                                    change.consume()
                                    val next = (startVolume - totalDy / (heightPx * 0.85f)).coerceIn(0f, 1f)
                                    audioManager?.let { am ->
                                        val targetVol = (next * maxVol).roundToInt().coerceIn(0, maxVol)
                                        am.setStreamVolume(AudioManager.STREAM_MUSIC, targetVol, 0)
                                    }
                                    val icon = if (next <= 0.01f) {
                                        QingzhouMediaIcons.VolumeOff
                                    } else {
                                        QingzhouMediaIcons.VolumeUp
                                    }
                                    hudState = CompactHudState(
                                        icon = icon,
                                        label = "音量 ${(next * 100).roundToInt()}%",
                                        progress = next,
                                    )
                                }
                                GestureAxis.NONE -> Unit
                            }
                        }

                        if (hold2xEngaged) {
                            isHolding2x = false
                            hudState = null
                        } else if (axis == GestureAxis.HORIZONTAL) {
                            player.seekTo(targetSeekMs)
                            hudState = null
                        } else {
                            hudState = null
                        }
                    }
                },
        )

        // Buffering spinner
        if (isBuffering) {
            QingzhouSpinner(
                size = 40.dp,
                strokeWidth = 3.dp,
                color = Color.White,
                trackColor = Color.White.copy(alpha = 0.22f),
                modifier = Modifier.align(Alignment.Center),
            )
        }

        // Compact top-center capsule for 2x hold / seek / brightness / volume HUD
        AnimatedVisibility(
            visible = hudState != null,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(top = 64.dp),
        ) {
            hudState?.let { hud ->
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = Color.Black.copy(alpha = 0.7f),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = hud.icon,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = hud.label,
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White,
                        )
                        if (hud.progress != null) {
                            QingzhouProgressBar(
                                progress = hud.progress,
                                height = 3.5.dp,
                                trackColor = Color.White.copy(alpha = 0.28f),
                                modifier = Modifier.width(56.dp),
                            )
                        }
                    }
                }
            }
        }

        // Compact locked 2x capsule (tap to restore 1.0x)
        AnimatedVisibility(
            visible = isSpeedLocked && !isHolding2x && hudState == null,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(top = 64.dp),
        ) {
            Surface(
                onClick = {
                    isSpeedLocked = false
                    playbackSpeed = 1.0f
                },
                shape = RoundedCornerShape(999.dp),
                color = Color.Black.copy(alpha = 0.65f),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Icon(
                        imageVector = QingzhouIcons.Lock,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.size(13.dp),
                    )
                    Text(
                        text = "2.0x 已锁定 · 上滑或轻点恢复",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White,
                    )
                }
            }
        }

        // Layer 3: Custom minimalist 轻舟 video controls overlay (sits ABOVE gesture layer)
        VideoControlsOverlay(
            visible = controlsVisible,
            item = item,
            episodes = episodes,
            currentEpisodeIndex = currentEpisodeIndex,
            episodeMenuExpanded = episodeMenuExpanded,
            onEpisodeMenuExpandedChange = { episodeMenuExpanded = it },
            onSelectEpisode = { next ->
                episodeMenuExpanded = false
                if (next.path != item.path) onSelectEpisode(next)
            },
            onPrevEpisode = if (hasPrevEpisode) {
                { onSelectEpisode(episodes[currentEpisodeIndex - 1]) }
            } else {
                null
            },
            onNextEpisode = if (hasNextEpisode) {
                { onSelectEpisode(episodes[currentEpisodeIndex + 1]) }
            } else {
                null
            },
            subtitleStatusHint = subtitleStatusHint,
            subtitleCandidates = subtitleCandidates,
            selectedSubtitle = selectedSubtitle,
            subtitleMenuExpanded = subtitleMenuExpanded,
            onSubtitleMenuExpandedChange = { subtitleMenuExpanded = it },
            onSelectSubtitle = { selectedSubtitle = it },
            speedOptions = SPEED_OPTIONS,
            playbackSpeed = playbackSpeed,
            effectiveSpeed = effectiveSpeed,
            speedMenuExpanded = speedMenuExpanded,
            onSpeedMenuExpandedChange = { speedMenuExpanded = it },
            onSelectSpeed = { spd ->
                playbackSpeed = spd
                isSpeedLocked = false
            },
            isPlaying = isPlaying,
            positionMs = positionMs,
            durationMs = durationMs,
            sliderPos = sliderPos,
            isScrubbing = isScrubbing,
            onSliderChange = { v ->
                isScrubbing = true
                sliderPos = v
            },
            onSliderFinish = {
                if (durationMs > 0L) {
                    player.seekTo((sliderPos * durationMs).toLong())
                }
                isScrubbing = false
            },
            isLandscapeFullscreen = isLandscapeFullscreen,
            onToggleFullscreen = { isLandscapeFullscreen = !isLandscapeFullscreen },
            onOpenTechStats = { showTechStats = !showTechStats },
            onBackClick = {
                if (isLandscapeFullscreen) {
                    isLandscapeFullscreen = false
                } else {
                    onClose()
                }
            },
            onOpenExternal = {
                if (player.isPlaying) player.pause()
                onOpenExternal()
            },
            onDownload = onDownload,
            onReplay10s = {
                player.seekTo((player.currentPosition - 10_000L).coerceAtLeast(0L))
            },
            onTogglePlayPause = {
                if (player.isPlaying) player.pause() else player.play()
            },
            onForward10s = {
                val next = player.currentPosition + 10_000L
                player.seekTo(if (durationMs > 0L) next.coerceAtMost(durationMs) else next)
            },
            onUserInteract = { interactionNonce++ },
        )

        // YouTube-style translucent floating video technical stats panel
        val videoFmt = player.videoFormat
        val audioFmt = player.audioFormat
        val techStats = remember(item.path, videoFmt, audioFmt, positionMs) {
            val res = if (videoFmt != null && videoFmt.width > 0 && videoFmt.height > 0) {
                val tag = when {
                    videoFmt.height >= 2160 -> " (4K)"
                    videoFmt.height >= 1440 -> " (2K)"
                    videoFmt.height >= 1080 -> " (1080p)"
                    videoFmt.height >= 720 -> " (720p)"
                    else -> ""
                }
                "${videoFmt.width} × ${videoFmt.height}$tag"
            } else {
                "解析中..."
            }
            val fps = if (videoFmt != null && videoFmt.frameRate > 0f) {
                String.format(java.util.Locale.US, "%.2f fps", videoFmt.frameRate)
            } else {
                "-"
            }
            val vCodec = videoFmt?.sampleMimeType?.substringAfter('/')?.uppercase()
                ?: videoFmt?.codecs?.uppercase()
                ?: item.extension.uppercase()
            val vBitrate = videoFmt?.bitrate?.takeIf { it > 0 }?.let {
                if (it >= 1_000_000) {
                    String.format(java.util.Locale.US, "%.1f Mbps", it / 1_000_000f)
                } else {
                    "${it / 1000} kbps"
                }
            } ?: ""
            val aInfo = if (audioFmt != null) {
                val codec = audioFmt.sampleMimeType?.substringAfter('/')?.uppercase() ?: "AUDIO"
                val sr = audioFmt.sampleRate.takeIf { it > 0 }?.let {
                    String.format(java.util.Locale.US, " · %.1f kHz", it / 1000f)
                }.orEmpty()
                val ch = audioFmt.channelCount.takeIf { it > 0 }?.let { " · ${it}ch" }.orEmpty()
                "$codec$sr$ch"
            } else {
                "无音轨 / 解析中"
            }
            VideoTechStats(res, fps, vCodec, vBitrate, aInfo)
        }
        VideoTechStatsOverlay(
            visible = showTechStats,
            item = item,
            shareName = server.shareName,
            stats = techStats,
            durationMs = durationMs,
            effectiveSpeed = effectiveSpeed,
            subtitleLabel = selectedSubtitle?.name,
            onDismiss = { showTechStats = false },
            modifier = Modifier.align(Alignment.TopStart),
        )
    }
}
