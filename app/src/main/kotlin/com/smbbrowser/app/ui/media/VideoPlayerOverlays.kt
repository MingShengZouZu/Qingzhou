package com.smbbrowser.app.ui.media

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material.icons.rounded.SubtitlesOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.media3.common.MimeTypes
import com.smbbrowser.app.data.model.SmbFileItem
import com.smbbrowser.app.data.smb.SmbPathUtils
import com.smbbrowser.app.ui.common.QingzhouDropdownItem
import com.smbbrowser.app.ui.common.QingzhouDropdownMenu
import com.smbbrowser.app.ui.common.QingzhouIconButton
import com.smbbrowser.app.ui.common.QingzhouSlider
import com.smbbrowser.app.ui.theme.DarkMoonlitGlass
import java.util.Locale

internal data class VideoTechStats(
    val resolution: String,
    val fps: String,
    val videoCodec: String,
    val videoBitrate: String,
    val audioInfo: String,
)

@Suppress("CyclomaticComplexMethod")
@Composable
internal fun VideoControlsOverlay(
    visible: Boolean,
    item: SmbFileItem,
    episodes: List<SmbFileItem> = emptyList(),
    currentEpisodeIndex: Int = 0,
    episodeMenuExpanded: Boolean = false,
    onEpisodeMenuExpandedChange: (Boolean) -> Unit = {},
    onSelectEpisode: (SmbFileItem) -> Unit = {},
    onPrevEpisode: (() -> Unit)? = null,
    onNextEpisode: (() -> Unit)? = null,
    subtitleStatusHint: String?,
    subtitleCandidates: List<SmbFileItem>,
    selectedSubtitle: SmbFileItem?,
    subtitleMenuExpanded: Boolean,
    onSubtitleMenuExpandedChange: (Boolean) -> Unit,
    onSelectSubtitle: (SmbFileItem?) -> Unit,
    speedOptions: List<Float>,
    playbackSpeed: Float,
    effectiveSpeed: Float,
    speedMenuExpanded: Boolean,
    onSpeedMenuExpandedChange: (Boolean) -> Unit,
    onSelectSpeed: (Float) -> Unit,
    isPlaying: Boolean,
    positionMs: Long,
    durationMs: Long,
    sliderPos: Float,
    isScrubbing: Boolean,
    onSliderChange: (Float) -> Unit,
    onSliderFinish: () -> Unit,
    isLandscapeFullscreen: Boolean,
    onToggleFullscreen: () -> Unit,
    onOpenTechStats: () -> Unit,
    onBackClick: () -> Unit,
    onOpenExternal: () -> Unit = {},
    onDownload: () -> Unit,
    onReplay10s: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onForward10s: () -> Unit,
    onUserInteract: () -> Unit,
) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = Modifier.fillMaxSize(),
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            // Top bar
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color.Black.copy(alpha = 0.78f), Color.Transparent),
                        ),
                    )
                    .statusBarsPadding()
                    .padding(horizontal = 8.dp, vertical = 8.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    QingzhouIconButton(onClick = onBackClick) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "关闭播放器",
                            tint = Color.White,
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = item.name,
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        val epNote = if (episodes.size > 1) "第 ${currentEpisodeIndex + 1}/${episodes.size} 集 · " else ""
                        val subtitleNote = if (subtitleStatusHint != null) " · 字幕已载入" else ""
                        Text(
                            text = "$epNote${SmbPathUtils.formatSize(item.size)}$subtitleNote",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.75f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }

                    if (subtitleCandidates.isNotEmpty()) {
                        Box {
                            QingzhouIconButton(
                                onClick = {
                                    onSubtitleMenuExpandedChange(true)
                                    onUserInteract()
                                },
                            ) {
                                Icon(
                                    imageVector = if (selectedSubtitle != null) {
                                        Icons.Rounded.Subtitles
                                    } else {
                                        Icons.Rounded.SubtitlesOff
                                    },
                                    contentDescription = "外挂字幕",
                                    tint = if (selectedSubtitle != null) {
                                        MaterialTheme.colorScheme.primaryContainer
                                    } else {
                                        Color.White
                                    },
                                )
                            }
                            QingzhouDropdownMenu(
                                expanded = subtitleMenuExpanded,
                                onDismissRequest = { onSubtitleMenuExpandedChange(false) },
                                darkOverlay = true,
                            ) {
                                QingzhouDropdownItem(
                                    text = "关闭字幕",
                                    selected = selectedSubtitle == null,
                                    darkOverlay = true,
                                    onClick = {
                                        onSelectSubtitle(null)
                                        onSubtitleMenuExpandedChange(false)
                                    },
                                )
                                subtitleCandidates.forEach { sub ->
                                    val isCurrent = selectedSubtitle?.path == sub.path
                                    QingzhouDropdownItem(
                                        text = sub.name,
                                        selected = isCurrent,
                                        darkOverlay = true,
                                        onClick = {
                                            onSelectSubtitle(sub)
                                            onSubtitleMenuExpandedChange(false)
                                        },
                                    )
                                }
                            }
                        }
                    }

                    if (episodes.size > 1) {
                        Box(modifier = Modifier.padding(end = 6.dp)) {
                            Surface(
                                onClick = {
                                    onEpisodeMenuExpandedChange(true)
                                    onUserInteract()
                                },
                                shape = RoundedCornerShape(10.dp),
                                color = Color.White.copy(alpha = 0.16f),
                            ) {
                                Text(
                                    text = "选集",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                )
                            }
                            QingzhouDropdownMenu(
                                expanded = episodeMenuExpanded,
                                onDismissRequest = { onEpisodeMenuExpandedChange(false) },
                                darkOverlay = true,
                            ) {
                                episodes.forEachIndexed { idx, ep ->
                                    QingzhouDropdownItem(
                                        text = "${idx + 1}. ${ep.name}",
                                        selected = idx == currentEpisodeIndex,
                                        darkOverlay = true,
                                        onClick = { onSelectEpisode(ep) },
                                    )
                                }
                            }
                        }
                    }

                    Box {
                        Surface(
                            onClick = {
                                onSpeedMenuExpandedChange(true)
                                onUserInteract()
                            },
                            shape = RoundedCornerShape(10.dp),
                            color = Color.White.copy(alpha = 0.16f),
                        ) {
                            val speedLabel = if (effectiveSpeed == 1.0f) "倍速" else "${effectiveSpeed}x"
                            Text(
                                text = speedLabel,
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            )
                        }
                        QingzhouDropdownMenu(
                            expanded = speedMenuExpanded,
                            onDismissRequest = { onSpeedMenuExpandedChange(false) },
                            darkOverlay = true,
                        ) {
                            speedOptions.forEach { spd ->
                                val selected = spd == playbackSpeed
                                QingzhouDropdownItem(
                                    text = "${spd}x",
                                    selected = selected,
                                    darkOverlay = true,
                                    onClick = {
                                        onSelectSpeed(spd)
                                        onSpeedMenuExpandedChange(false)
                                    },
                                )
                            }
                        }
                    }

                    QingzhouIconButton(
                        onClick = {
                            onOpenTechStats()
                            onUserInteract()
                        },
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Info,
                            contentDescription = "视频详细参数",
                            tint = Color.White,
                        )
                    }

                    QingzhouIconButton(
                        onClick = {
                            onOpenExternal()
                            onUserInteract()
                        },
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                            contentDescription = "用其他应用打开",
                            tint = Color.White,
                        )
                    }

                    QingzhouIconButton(onClick = onDownload) {
                        Icon(
                            imageVector = Icons.Rounded.Download,
                            contentDescription = "下载视频",
                            tint = Color.White,
                        )
                    }
                }
            }

            // Center transport controls
            Row(
                modifier = Modifier.align(Alignment.Center),
                horizontalArrangement = Arrangement.spacedBy(if (episodes.size > 1) 18.dp else 28.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (episodes.size > 1) {
                    Surface(
                        onClick = {
                            onPrevEpisode?.invoke()
                            onUserInteract()
                        },
                        enabled = onPrevEpisode != null,
                        shape = CircleShape,
                        color = Color.Black.copy(alpha = if (onPrevEpisode != null) 0.48f else 0.24f),
                        modifier = Modifier.size(44.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.SkipPrevious,
                                contentDescription = "上一集",
                                tint = Color.White.copy(alpha = if (onPrevEpisode != null) 1f else 0.36f),
                                modifier = Modifier.size(24.dp),
                            )
                        }
                    }
                }

                Surface(
                    onClick = {
                        onReplay10s()
                        onUserInteract()
                    },
                    shape = CircleShape,
                    color = Color.Black.copy(alpha = 0.48f),
                    modifier = Modifier.size(48.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Replay10,
                            contentDescription = "后退 10 秒",
                            tint = Color.White,
                            modifier = Modifier.size(26.dp),
                        )
                    }
                }

                Surface(
                    onClick = {
                        onTogglePlayPause()
                        onUserInteract()
                    },
                    shape = CircleShape,
                    color = DarkMoonlitGlass.primaryBtnTop.copy(alpha = 0.45f),
                    border = BorderStroke(1.dp, DarkMoonlitGlass.primaryBtnBorder),
                    modifier = Modifier.size(62.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = if (isPlaying) "暂停" else "播放",
                            tint = Color.White,
                            modifier = Modifier.size(34.dp),
                        )
                    }
                }

                Surface(
                    onClick = {
                        onForward10s()
                        onUserInteract()
                    },
                    shape = CircleShape,
                    color = Color.Black.copy(alpha = 0.48f),
                    modifier = Modifier.size(48.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Forward10,
                            contentDescription = "前进 10 秒",
                            tint = Color.White,
                            modifier = Modifier.size(26.dp),
                        )
                    }
                }

                if (episodes.size > 1) {
                    Surface(
                        onClick = {
                            onNextEpisode?.invoke()
                            onUserInteract()
                        },
                        enabled = onNextEpisode != null,
                        shape = CircleShape,
                        color = Color.Black.copy(alpha = if (onNextEpisode != null) 0.48f else 0.24f),
                        modifier = Modifier.size(44.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.SkipNext,
                                contentDescription = "下一集",
                                tint = Color.White.copy(alpha = if (onNextEpisode != null) 1f else 0.36f),
                                modifier = Modifier.size(24.dp),
                            )
                        }
                    }
                }
            }

            // Bottom progress bar + fullscreen toggle
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.82f)),
                        ),
                    )
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
            ) {
                QingzhouSlider(
                    value = sliderPos,
                    onValueChange = {
                        onSliderChange(it)
                        onUserInteract()
                    },
                    onValueChangeFinished = {
                        onSliderFinish()
                        onUserInteract()
                    },
                    activeColor = MaterialTheme.colorScheme.primary,
                    inactiveColor = Color.White.copy(alpha = 0.28f),
                    thumbColor = Color.White,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    val displayPos = if (isScrubbing && durationMs > 0L) {
                        (sliderPos * durationMs).toLong()
                    } else {
                        positionMs
                    }
                    Text(
                        text = "${formatDurationMs(displayPos)} / ${formatDurationMs(durationMs)}",
                        style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                        color = Color.White.copy(alpha = 0.9f),
                    )
                    QingzhouIconButton(
                        onClick = {
                            onToggleFullscreen()
                            onUserInteract()
                        },
                        size = 40.dp,
                        contentColor = Color.White,
                    ) {
                        Icon(
                            imageVector = if (isLandscapeFullscreen) {
                                Icons.Rounded.FullscreenExit
                            } else {
                                Icons.Rounded.Fullscreen
                            },
                            contentDescription = if (isLandscapeFullscreen) "退出横屏全屏" else "横屏全屏",
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun VideoTechStatsOverlay(
    visible: Boolean,
    item: SmbFileItem,
    shareName: String,
    stats: VideoTechStats,
    durationMs: Long,
    effectiveSpeed: Float,
    subtitleLabel: String?,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = modifier,
    ) {
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = Color(0xD9121620),
            modifier = Modifier
                .statusBarsPadding()
                .padding(top = 64.dp, start = 16.dp, end = 16.dp)
                .widthIn(max = 330.dp),
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "视频详细参数",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = Color.White,
                    )
                    QingzhouIconButton(onClick = onDismiss, modifier = Modifier.size(28.dp)) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "关闭参数面板",
                            tint = Color.White.copy(alpha = 0.8f),
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
                VideoStatLine("文件", item.name)
                VideoStatLine("大小", SmbPathUtils.formatSize(item.size))
                VideoStatLine("分辨率", stats.resolution)
                VideoStatLine("帧率 / 编码", "${stats.fps} · ${stats.videoCodec}")
                if (stats.videoBitrate.isNotEmpty()) VideoStatLine("码率", stats.videoBitrate)
                VideoStatLine("音频轨", stats.audioInfo)
                VideoStatLine("时长 / 倍速", "${formatDurationMs(durationMs)} · ${effectiveSpeed}x")
                VideoStatLine("字幕", subtitleLabel ?: "无")
                VideoStatLine("路径", "$shareName/${item.path}")
            }
        }
    }
}

@Composable
private fun VideoStatLine(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = Color.White.copy(alpha = 0.62f),
            modifier = Modifier.width(68.dp),
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelSmall,
            color = Color.White.copy(alpha = 0.94f),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
    }
}

internal fun findBestMatchingSubtitle(
    videoName: String,
    candidates: List<SmbFileItem>,
): SmbFileItem? {
    if (candidates.isEmpty()) return null
    val videoStem = videoName.substringBeforeLast('.').lowercase()
    return candidates.firstOrNull { sub ->
        val subStem = sub.name.substringBeforeLast('.').lowercase()
        subStem == videoStem || subStem.startsWith("$videoStem.")
    }
}

internal fun subtitleMimeType(ext: String): String = when (ext.lowercase()) {
    "vtt" -> MimeTypes.TEXT_VTT
    "ass", "ssa" -> MimeTypes.TEXT_SSA
    else -> MimeTypes.APPLICATION_SUBRIP
}

internal fun formatDurationMs(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val h = totalSec / 3600L
    val m = (totalSec % 3600L) / 60L
    val s = totalSec % 60L
    return if (h > 0L) {
        String.format(Locale.US, "%d:%02d:%02d", h, m, s)
    } else {
        String.format(Locale.US, "%02d:%02d", m, s)
    }
}

internal tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
