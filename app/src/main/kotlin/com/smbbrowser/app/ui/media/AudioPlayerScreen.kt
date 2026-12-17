package com.smbbrowser.app.ui.media

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.automirrored.rounded.TrendingFlat
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.smbbrowser.app.data.media.AudioPlayMode
import com.smbbrowser.app.data.media.AudioPlaybackManager
import com.smbbrowser.app.data.media.AudioPlaybackState
import com.smbbrowser.app.data.media.AudioTechInfo
import com.smbbrowser.app.data.media.LrcParser
import com.smbbrowser.app.data.media.LyricLine
import com.smbbrowser.app.data.media.ThumbnailLoader
import com.smbbrowser.app.data.model.SmbFileItem
import com.smbbrowser.app.ui.common.QingzhouIconButton
import com.smbbrowser.app.ui.common.QingzhouIconButton
import com.smbbrowser.app.ui.common.QingzhouSheetDialog
import com.smbbrowser.app.ui.common.QingzhouSlider
import com.smbbrowser.app.ui.theme.LocalQingzhouGlass
import com.smbbrowser.app.data.model.SmbServer
import com.smbbrowser.app.data.smb.SmbClientManager
import com.smbbrowser.app.data.smb.SmbPathUtils
import com.smbbrowser.app.ui.common.LiveAudioWaveform
import com.smbbrowser.app.ui.common.QingzhouDropdownItem
import com.smbbrowser.app.ui.common.QingzhouDropdownMenu
import com.smbbrowser.app.ui.common.LocalReduceMotion
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AudioPlayerScreen(
    server: SmbServer,
    item: SmbFileItem,
    playlist: List<SmbFileItem> = emptyList(),
    lyricsCandidates: List<SmbFileItem> = emptyList(),
    smbClient: SmbClientManager,
    thumbnailLoader: ThumbnailLoader,
    onDownload: (SmbFileItem) -> Unit,
    onOpenExternal: (SmbFileItem) -> Unit = {},
    onClose: () -> Unit,
) {
    BackHandler(onBack = onClose)

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val playback by AudioPlaybackManager.state.collectAsState()

    var isSeeking by remember { mutableStateOf(false) }
    var seekSliderPos by remember { mutableFloatStateOf(0f) }
    var lyricsMenuExpanded by remember { mutableStateOf(false) }
    var showPlaylistSheet by remember { mutableStateOf(false) }
    var showAudioInfoSheet by remember { mutableStateOf(false) }

    val activeItem = playback.item ?: item
    val activePlaylist = playback.playlist.ifEmpty { playlist.ifEmpty { listOf(activeItem) } }

    var coverArt by remember(server.id, server.shareName, activeItem.path) {
        mutableStateOf<ImageBitmap?>(thumbnailLoader.getFromMemory(server, activeItem))
    }
    var audioInfo by remember(server.id, server.shareName, activeItem.path) {
        mutableStateOf<AudioTechInfo?>(thumbnailLoader.getAudioTechInfoFromMemory(server, activeItem))
    }

    LaunchedEffect(server.id, server.shareName, activeItem.path) {
        if (coverArt == null) {
            coverArt = thumbnailLoader.loadThumbnail(server, activeItem)
        }
        // Preload audio tech metadata right when track loads so info sheet opens instantaneously
        if (audioInfo == null) {
            audioInfo = thumbnailLoader.loadAudioTechInfo(server, activeItem)
        }
    }

    val activeDir = remember(activeItem.path) { SmbPathUtils.parentOf(activeItem.path) }
    var resolvedLyricsCandidates by remember(server.id, server.shareName, activeDir, lyricsCandidates) {
        val matchingDir = lyricsCandidates.filter { SmbPathUtils.parentOf(it.path).equals(activeDir, ignoreCase = true) }
        mutableStateOf(if (matchingDir.isNotEmpty()) matchingDir else lyricsCandidates)
    }
    var selectedLyricsFile by remember(activeItem.path) {
        mutableStateOf(findMatchingLyricsFile(activeItem.name, resolvedLyricsCandidates))
    }
    var lyricLines by remember { mutableStateOf<List<LyricLine>>(emptyList()) }

    LaunchedEffect(server.id, server.shareName, activeDir, activeItem.path) {
        val hasSameDirCandidates = lyricsCandidates.any {
            SmbPathUtils.parentOf(it.path).equals(activeDir, ignoreCase = true)
        }
        if (!hasSameDirCandidates) {
            val discovered = smbClient.listDirectory(server, activeDir).getOrNull()
                .orEmpty()
                .filter { !it.isDirectory && it.name.endsWith(".lrc", ignoreCase = true) }
            if (discovered.isNotEmpty()) {
                resolvedLyricsCandidates = discovered
                if (selectedLyricsFile == null) {
                    selectedLyricsFile = findMatchingLyricsFile(activeItem.name, discovered)
                }
            }
        } else if (selectedLyricsFile == null) {
            selectedLyricsFile = findMatchingLyricsFile(activeItem.name, resolvedLyricsCandidates)
        }
    }

    LaunchedEffect(server.id, server.shareName, item.path) {
        AudioPlaybackManager.playTrack(
            context = context,
            server = server,
            item = item,
            playlist = playlist,
            lyricsCandidates = lyricsCandidates,
            smbClient = smbClient,
        )
    }

    LaunchedEffect(playback.positionMs, playback.durationMs, isSeeking) {
        if (!isSeeking && playback.durationMs > 0L) {
            seekSliderPos = (playback.positionMs.toFloat() / playback.durationMs.toFloat()).coerceIn(0f, 1f)
        }
    }

    LaunchedEffect(selectedLyricsFile) {
        val lrcFile = selectedLyricsFile
        if (lrcFile == null) {
            lyricLines = emptyList()
            return@LaunchedEffect
        }
        val bytes = smbClient.readFileBytes(server, lrcFile.path, maxBytes = 2 * 1024 * 1024).getOrNull()
        lyricLines = if (bytes != null) {
            LrcParser.parse(bytes)
        } else {
            emptyList()
        }
    }

    val activeLyricIndex = remember(lyricLines, playback.positionMs) {
        LrcParser.activeIndexAt(lyricLines, playback.positionMs)
    }
    val lyricsListState = rememberLazyListState()

    LaunchedEffect(activeLyricIndex) {
        if (activeLyricIndex >= 0 && activeLyricIndex < lyricLines.size) {
            val target = (activeLyricIndex - 2).coerceAtLeast(0)
            lyricsListState.animateScrollToItem(target)
        }
    }

    val trackTitle = remember(activeItem.name) { activeItem.name.substringBeforeLast('.') }
    val fallbackAmbient = MaterialTheme.colorScheme.primary
    var extractedAmbient by remember(activeItem.path) { mutableStateOf<Color?>(null) }
    LaunchedEffect(coverArt) {
        val bmp = coverArt
        extractedAmbient = if (bmp != null) {
            withContext(Dispatchers.Default) {
                extractDominantAccent(bmp)
            }
        } else {
            null
        }
    }
    val ambientGlowColor by animateColorAsState(
        targetValue = (extractedAmbient ?: fallbackAmbient).copy(alpha = 0.22f),
        animationSpec = tween(durationMillis = 520),
        label = "audio_ambient_glow",
    )
    val baseBg = MaterialTheme.colorScheme.background

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(baseBg)
            .drawBehind {
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(ambientGlowColor, Color.Transparent),
                        center = Offset(size.width * 0.5f, size.height * 0.18f),
                        radius = size.width * 0.98f,
                    ),
                )
            },
    ) {
    Scaffold(
        containerColor = Color.Transparent,
        contentColor = MaterialTheme.colorScheme.onBackground,
        snackbarHost = { com.smbbrowser.app.ui.common.QingzhouSnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                navigationIcon = {
                    QingzhouIconButton(onClick = onClose) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "后台播放",
                            tint = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                },
                title = {},
                actions = {
                    if (resolvedLyricsCandidates.isNotEmpty()) {
                        Box {
                            QingzhouIconButton(onClick = { lyricsMenuExpanded = true }) {
                                Icon(
                                    imageVector = Icons.Rounded.Lyrics,
                                    contentDescription = "选择歌词",
                                    tint = if (selectedLyricsFile != null) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                )
                            }
                            QingzhouDropdownMenu(
                                expanded = lyricsMenuExpanded,
                                onDismissRequest = { lyricsMenuExpanded = false },
                            ) {
                                QingzhouDropdownItem(
                                    text = "关闭歌词",
                                    selected = selectedLyricsFile == null,
                                    onClick = {
                                        selectedLyricsFile = null
                                        lyricsMenuExpanded = false
                                    },
                                )
                                resolvedLyricsCandidates.forEach { lrc ->
                                    val isSelected = selectedLyricsFile?.path == lrc.path
                                    QingzhouDropdownItem(
                                        text = lrc.name,
                                        selected = isSelected,
                                        onClick = {
                                            selectedLyricsFile = lrc
                                            lyricsMenuExpanded = false
                                        },
                                    )
                                }
                            }
                        }
                    }

                    QingzhouIconButton(onClick = { showAudioInfoSheet = true }) {
                        Icon(
                            imageVector = Icons.Rounded.Info,
                            contentDescription = "音频信息",
                            tint = MaterialTheme.colorScheme.onSurface,
                        )
                    }

                    QingzhouIconButton(onClick = { onOpenExternal(activeItem) }) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                            contentDescription = "用其他应用打开",
                            tint = MaterialTheme.colorScheme.onSurface,
                        )
                    }

                    QingzhouIconButton(onClick = { onDownload(activeItem) }) {
                        Icon(
                            imageVector = Icons.Rounded.Download,
                            contentDescription = "下载音频",
                            tint = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color.Transparent,
                ),
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .navigationBarsPadding()
                .padding(horizontal = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.height(10.dp))

            Card(
                shape = RoundedCornerShape(22.dp),
                border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                ),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.8f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        val art = coverArt
                        if (art != null) {
                            Image(
                                bitmap = art,
                                contentDescription = trackTitle,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize(),
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.MusicNote,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(28.dp),
                            )
                        }
                    }
                    Spacer(Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = trackTitle,
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = selectedLyricsFile?.let { "歌词：${it.name}" }
                                ?: audioInfo?.artist
                                ?: "暂无歌词",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            Spacer(Modifier.height(14.dp))

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center,
            ) {
                if (lyricLines.isEmpty()) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Lyrics,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
                            modifier = Modifier.size(44.dp),
                        )
                        Text(
                            text = "暂无歌词",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                } else {
                    LazyColumn(
                        state = lyricsListState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(vertical = 48.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        itemsIndexed(lyricLines, key = { idx, line -> "${idx}_${line.timeMs}" }) { index, line ->
                            val isActive = index == activeLyricIndex
                            Text(
                                text = line.text,
                                style = if (isActive) {
                                    MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
                                } else {
                                    MaterialTheme.typography.bodyMedium
                                },
                                color = if (isActive) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f)
                                },
                                textAlign = TextAlign.Center,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable {
                                        AudioPlaybackManager.seekTo(line.timeMs)
                                    }
                                    .padding(horizontal = 12.dp, vertical = 4.dp),
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            QingzhouSlider(
                value = seekSliderPos,
                onValueChange = { value ->
                    isSeeking = true
                    seekSliderPos = value
                },
                onValueChangeFinished = {
                    if (playback.durationMs > 0L) {
                        AudioPlaybackManager.seekTo((seekSliderPos * playback.durationMs).toLong())
                    }
                    isSeeking = false
                },
                modifier = Modifier.fillMaxWidth(),
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = formatAudioTime(
                        if (isSeeking && playback.durationMs > 0L) {
                            (seekSliderPos * playback.durationMs).toLong()
                        } else {
                            playback.positionMs
                        },
                    ),
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = formatAudioTime(playback.durationMs),
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Spacer(Modifier.height(12.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 20.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // Left: Play Mode toggle (List Loop -> Single Loop -> Shuffle -> Sequential)
                val modeIcon = when (playback.playMode) {
                    AudioPlayMode.LIST_LOOP -> Icons.Rounded.Repeat
                    AudioPlayMode.SINGLE_LOOP -> Icons.Rounded.RepeatOne
                    AudioPlayMode.SHUFFLE -> Icons.Rounded.Shuffle
                    AudioPlayMode.SEQUENTIAL -> Icons.AutoMirrored.Rounded.TrendingFlat
                }
                QingzhouIconButton(
                    onClick = {
                        val next = AudioPlaybackManager.cyclePlayMode()
                        snackbarHostState.currentSnackbarData?.dismiss()
                        scope.launch {
                            snackbarHostState.showSnackbar(
                                message = next.label,
                                duration = SnackbarDuration.Short,
                            )
                        }
                    },
                    size = 44.dp,
                ) {
                    Icon(
                        imageVector = modeIcon,
                        contentDescription = playback.playMode.label,
                        modifier = Modifier.size(23.dp),
                    )
                }

                // Center: Previous / Play-Pause / Next with explicit high-contrast tints & tactile bounce
                Row(
                    horizontalArrangement = Arrangement.spacedBy(18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val prevSource = remember { MutableInteractionSource() }
                    val prevPressed by prevSource.collectIsPressedAsState()
                    val prevScale by animateFloatAsState(
                        targetValue = if (prevPressed) 0.85f else 1f,
                        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = 520f),
                        label = "audio_prev_scale",
                    )
                    QingzhouIconButton(
                        onClick = { AudioPlaybackManager.playPrevious() },
                        interactionSource = prevSource,
                        modifier = Modifier
                            .size(48.dp)
                            .graphicsLayer {
                                scaleX = prevScale
                                scaleY = prevScale
                            },
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SkipPrevious,
                            contentDescription = "上一首",
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(30.dp),
                        )
                    }

                    val playSource = remember { MutableInteractionSource() }
                    val playPressed by playSource.collectIsPressedAsState()
                    val playScale by animateFloatAsState(
                        targetValue = if (playPressed) 0.90f else 1f,
                        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = 480f),
                        label = "audio_play_scale",
                    )
                    val g = LocalQingzhouGlass.current
                    Box(
                        modifier = Modifier
                            .size(64.dp)
                            .graphicsLayer {
                                scaleX = playScale
                                scaleY = playScale
                            }
                            .clip(CircleShape)
                            .background(
                                Brush.verticalGradient(listOf(g.primaryBtnTop, g.primaryBtnBottom)),
                                CircleShape,
                            )
                            .border(
                                width = if (g.isDark) 1.dp else 0.7.dp,
                                color = g.primaryBtnBorder,
                                shape = CircleShape,
                            )
                            .clickable(
                                interactionSource = playSource,
                                indication = null,
                                onClick = { AudioPlaybackManager.togglePlayPause() },
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = if (playback.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = if (playback.isPlaying) "暂停" else "播放",
                            tint = g.primaryBtnContent,
                            modifier = Modifier.size(34.dp),
                        )
                    }

                    val nextSource = remember { MutableInteractionSource() }
                    val nextPressed by nextSource.collectIsPressedAsState()
                    val nextScale by animateFloatAsState(
                        targetValue = if (nextPressed) 0.85f else 1f,
                        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = 520f),
                        label = "audio_next_scale",
                    )
                    QingzhouIconButton(
                        onClick = { AudioPlaybackManager.playNext(autoTriggered = false) },
                        interactionSource = nextSource,
                        modifier = Modifier
                            .size(48.dp)
                            .graphicsLayer {
                                scaleX = nextScale
                                scaleY = nextScale
                            },
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SkipNext,
                            contentDescription = "下一首",
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(30.dp),
                        )
                    }
                }

                // Right: Playlist drawer trigger
                QingzhouIconButton(
                    onClick = { showPlaylistSheet = true },
                    modifier = Modifier.size(44.dp),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.QueueMusic,
                        contentDescription = "播放列表",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(24.dp),
                    )
                }
            }
        }
    }
    }

    if (showPlaylistSheet) {
        val currentIdx = remember(activePlaylist, activeItem.path) {
            activePlaylist.indexOfFirst { it.path == activeItem.path }.coerceAtLeast(0)
        }
        val playlistState = rememberLazyListState(
            initialFirstVisibleItemIndex = (currentIdx - 2).coerceAtLeast(0),
        )
        // Consume leftover vertical scroll/fling inside the playlist so scrolling never dismisses the sheet
        val blockSheetDragConnection = remember {
            object : NestedScrollConnection {
                override fun onPostScroll(
                    consumed: Offset,
                    available: Offset,
                    source: NestedScrollSource,
                ): Offset = Offset(0f, available.y)

                override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity =
                    Velocity(0f, available.y)
            }
        }
        QingzhouSheetDialog(
            onDismissRequest = { showPlaylistSheet = false },
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(bottom = 16.dp),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "播放列表 (${activePlaylist.size})",
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Surface(
                        onClick = { AudioPlaybackManager.cyclePlayMode() },
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
                    ) {
                        Text(
                            text = playback.playMode.label,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        )
                    }
                }
                HorizontalDivider(
                    modifier = Modifier.padding(vertical = 4.dp),
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                )
                LazyColumn(
                    state = playlistState,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(360.dp)
                        .nestedScroll(blockSheetDragConnection),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    itemsIndexed(activePlaylist, key = { idx, f -> "${idx}_${f.path}" }) { idx, track ->
                        val isCurrent = track.path == activeItem.path
                        Surface(
                            onClick = {
                                AudioPlaybackManager.playIndex(idx)
                                showPlaylistSheet = false
                            },
                            shape = RoundedCornerShape(14.dp),
                            color = if (isCurrent) {
                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerLowest
                            },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                PlaylistTrackCover(
                                    server = server,
                                    track = track,
                                    thumbnailLoader = thumbnailLoader,
                                    isCurrent = isCurrent,
                                )
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = track.name.substringBeforeLast('.'),
                                        style = MaterialTheme.typography.bodyMedium.copy(
                                            fontWeight = if (isCurrent) FontWeight.SemiBold else FontWeight.Normal,
                                        ),
                                        color = if (isCurrent) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.onSurface
                                        },
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = SmbPathUtils.formatSize(track.size),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                if (isCurrent) {
                                    Icon(
                                        imageVector = Icons.Rounded.GraphicEq,
                                        contentDescription = "正在播放",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
    if (showAudioInfoSheet) {
        QingzhouSheetDialog(
            onDismissRequest = { showAudioInfoSheet = false },
        ) {
            val info = audioInfo
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 22.dp)
                    .padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = "音频详细参数",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                AudioInfoRow("文件名", activeItem.name)
                AudioInfoRow("文件大小", SmbPathUtils.formatSize(activeItem.size))
                AudioInfoRow("格式", activeItem.extension.uppercase().ifEmpty { info?.mimeType ?: "未知" })
                info?.title?.let { AudioInfoRow("曲目标题", it) }
                info?.artist?.let { AudioInfoRow("歌手", it) }
                info?.album?.let { AudioInfoRow("专辑", it) }
                info?.bitrateKbps?.let { AudioInfoRow("音频码率", "$it kbps") }
                info?.sampleRateHz?.let { AudioInfoRow("采样率", String.format(Locale.US, "%.1f kHz", it / 1000f)) }
                val dur = playback.durationMs.takeIf { it > 0L } ?: info?.durationMs ?: 0L
                if (dur > 0L) AudioInfoRow("总时长", formatAudioTime(dur))
                AudioInfoRow("远程路径", "${server.shareName}/${activeItem.path}")
            }
        }
    }
}

@Composable
private fun PlaylistTrackCover(
    server: SmbServer,
    track: SmbFileItem,
    thumbnailLoader: ThumbnailLoader,
    isCurrent: Boolean,
) {
    var cover by remember(server.id, server.shareName, track.path) {
        mutableStateOf<ImageBitmap?>(thumbnailLoader.getFromMemory(server, track))
    }
    if (cover == null) {
        LaunchedEffect(server.id, server.shareName, track.path) {
            cover = thumbnailLoader.loadThumbnail(server, track)
        }
    }
    Box(
        modifier = Modifier
            .size(42.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(
                if (isCurrent) {
                    MaterialTheme.colorScheme.primaryContainer
                } else {
                    MaterialTheme.colorScheme.surfaceContainerHighest
                },
            ),
        contentAlignment = Alignment.Center,
    ) {
        val bmp = cover
        if (bmp != null) {
            Image(
                bitmap = bmp,
                contentDescription = track.name,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Icon(
                imageVector = Icons.Rounded.MusicNote,
                contentDescription = null,
                tint = if (isCurrent) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
private fun AudioInfoRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(76.dp),
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.End,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
fun MiniAudioPlayerBar(
    state: AudioPlaybackState,
    coverArt: ImageBitmap? = null,
    onOpenFullPlayer: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onStop: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onOpenFullPlayer,
        shape = CircleShape,
        border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shadowElevation = 2.dp,
        modifier = modifier
            .height(56.dp)
            .widthIn(max = 228.dp),
    ) {
        Row(
            modifier = Modifier.padding(start = 8.dp, end = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RotatingAudioDisc(
                coverArt = coverArt,
                isPlaying = state.isPlaying,
                title = state.trackTitle,
                discSize = 40.dp,
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = state.trackTitle,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                modifier = Modifier
                    .weight(1f, fill = false)
                    .basicMarquee(
                        iterations = Int.MAX_VALUE,
                        initialDelayMillis = 800,
                    ),
            )
            Spacer(Modifier.width(2.dp))
            QingzhouIconButton(
                onClick = onTogglePlayPause,
                modifier = Modifier.size(32.dp),
            ) {
                Icon(
                    imageVector = if (state.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = if (state.isPlaying) "暂停" else "继续播放",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp),
                )
            }
            QingzhouIconButton(
                onClick = onStop,
                modifier = Modifier.size(28.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "关闭后台播放",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(17.dp),
                )
            }
        }
    }
}

@Composable
fun EdgeDockedAudioHandle(
    state: AudioPlaybackState,
    coverArt: ImageBitmap? = null,
    isLeftSide: Boolean,
    onExpand: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val edgeShape = if (isLeftSide) {
        RoundedCornerShape(topStart = 0.dp, bottomStart = 0.dp, topEnd = 26.dp, bottomEnd = 26.dp)
    } else {
        RoundedCornerShape(topStart = 26.dp, bottomStart = 26.dp, topEnd = 0.dp, bottomEnd = 0.dp)
    }
    Surface(
        onClick = onExpand,
        shape = edgeShape,
        border = BorderStroke(0.6.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
        color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.96f),
        shadowElevation = 4.dp,
        modifier = modifier.height(50.dp),
    ) {
        Row(
            modifier = Modifier.padding(
                start = if (isLeftSide) 6.dp else 10.dp,
                end = if (isLeftSide) 10.dp else 6.dp,
            ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            if (!isLeftSide) {
                Box(
                    modifier = Modifier
                        .width(3.dp)
                        .height(16.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
                )
            }
            RotatingAudioDisc(
                coverArt = coverArt,
                isPlaying = state.isPlaying,
                title = state.trackTitle,
                discSize = 34.dp,
            )
            if (isLeftSide) {
                Box(
                    modifier = Modifier
                        .width(3.dp)
                        .height(16.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
                )
            }
        }
    }
}

@Composable
private fun RotatingAudioDisc(
    coverArt: ImageBitmap?,
    isPlaying: Boolean,
    title: String,
    discSize: Dp,
) {
    val reduceMotion = LocalReduceMotion.current
    var rotationAngle by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(isPlaying, reduceMotion) {
        if (!isPlaying || reduceMotion) return@LaunchedEffect
        var lastNanos = 0L
        while (true) {
            withFrameNanos { now ->
                if (lastNanos != 0L) {
                    val dtSec = (now - lastNanos) / 1_000_000_000f
                    rotationAngle = (rotationAngle + dtSec * 36f) % 360f
                }
                lastNanos = now
            }
        }
    }

    Box(
        modifier = Modifier
            .size(discSize)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.primaryContainer)
            .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f), CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        if (coverArt != null) {
            Image(
                bitmap = coverArt,
                contentDescription = title,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { rotationZ = rotationAngle },
            )
            // Subtle vinyl center pinhole highlight
            Box(
                modifier = Modifier
                    .size((discSize * 0.20f).coerceAtLeast(6.dp))
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.85f))
                    .border(0.8.dp, Color.White.copy(alpha = 0.6f), CircleShape),
            )
        } else {
            LiveAudioWaveform(
                isPlaying = isPlaying,
                color = MaterialTheme.colorScheme.primary,
            )
        }
    }
}

private fun findMatchingLyricsFile(
    audioName: String,
    candidates: List<SmbFileItem>,
): SmbFileItem? {
    if (candidates.isEmpty()) return null
    val stem = audioName.substringBeforeLast('.').lowercase()
    return candidates.firstOrNull { lrc ->
        val lrcStem = lrc.name.substringBeforeLast('.').lowercase()
        lrcStem == stem || lrcStem.startsWith("$stem.")
    }
}

private fun extractDominantAccent(image: ImageBitmap): Color? {
    return runCatching {
        val bmp = image.asAndroidBitmap()
        val w = bmp.width
        val h = bmp.height
        if (w <= 0 || h <= 0) return null
        val stepX = (w / 8).coerceAtLeast(1)
        val stepY = (h / 8).coerceAtLeast(1)
        var rSum = 0L
        var gSum = 0L
        var bSum = 0L
        var weightSum = 0L
        var y = stepY / 2
        while (y < h) {
            var x = stepX / 2
            while (x < w) {
                val px = bmp.getPixel(x, y)
                val r = (px shr 16) and 0xFF
                val g = (px shr 8) and 0xFF
                val b = px and 0xFF
                val maxC = maxOf(r, g, b)
                val minC = minOf(r, g, b)
                val satWeight = (maxC - minC + 16).toLong()
                rSum += r * satWeight
                gSum += g * satWeight
                bSum += b * satWeight
                weightSum += satWeight
                x += stepX
            }
            y += stepY
        }
        if (weightSum <= 0L) return null
        Color(
            red = (rSum / weightSum).toInt().coerceIn(0, 255),
            green = (gSum / weightSum).toInt().coerceIn(0, 255),
            blue = (bSum / weightSum).toInt().coerceIn(0, 255),
        )
    }.getOrNull()
}

private fun formatAudioTime(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val m = totalSec / 60L
    val s = totalSec % 60L
    return String.format(Locale.US, "%02d:%02d", m, s)
}
