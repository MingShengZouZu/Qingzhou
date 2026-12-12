package com.smbbrowser.app.data.media

import android.content.Context
import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.ProgressiveMediaSource
import com.smbbrowser.app.SmbBrowserApplication
import com.smbbrowser.app.data.model.SmbFileItem
import com.smbbrowser.app.data.model.SmbServer
import com.smbbrowser.app.data.smb.SmbClientManager
import com.smbbrowser.app.data.smb.SmbDataSource
import com.smbbrowser.app.service.KeepAliveService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.random.Random

enum class AudioPlayMode(val label: String) {
    LIST_LOOP("列表循环"),
    SINGLE_LOOP("单曲循环"),
    SHUFFLE("随机播放"),
    SEQUENTIAL("顺序播放"),
    ;

    fun next(): AudioPlayMode = when (this) {
        LIST_LOOP -> SINGLE_LOOP
        SINGLE_LOOP -> SHUFFLE
        SHUFFLE -> SEQUENTIAL
        SEQUENTIAL -> LIST_LOOP
    }
}

data class AudioPlaybackState(
    val server: SmbServer? = null,
    val item: SmbFileItem? = null,
    val playlist: List<SmbFileItem> = emptyList(),
    val currentIndex: Int = -1,
    val lyricsCandidates: List<SmbFileItem> = emptyList(),
    val playMode: AudioPlayMode = AudioPlayMode.LIST_LOOP,
    val isPlaying: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
) {
    val hasActiveTrack: Boolean get() = server != null && item != null
    val trackTitle: String get() = item?.name?.substringBeforeLast('.') ?: ""
    val hasMultipleTracks: Boolean get() = playlist.size > 1
}

object AudioPlaybackManager {
    private val scope by lazy { CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate) }

    private val _state = MutableStateFlow(AudioPlaybackState())
    val state: StateFlow<AudioPlaybackState> = _state.asStateFlow()

    private var appContext: Context? = null
    private var smbClientRef: SmbClientManager? = null
    private var player: ExoPlayer? = null
    private var pollJob: Job? = null
    private var coverJob: Job? = null
    private val shuffleHistory = ArrayDeque<Int>()

    @OptIn(UnstableApi::class)
    fun playTrack(
        context: Context,
        server: SmbServer,
        item: SmbFileItem,
        playlist: List<SmbFileItem>,
        lyricsCandidates: List<SmbFileItem>,
        smbClient: SmbClientManager,
    ) {
        val ctx = context.applicationContext
        appContext = ctx
        smbClientRef = smbClient

        val effectiveList = playlist.ifEmpty { listOf(item) }
        val resolvedIndex = effectiveList.indexOfFirst { it.path == item.path }.coerceAtLeast(0)

        val cur = _state.value
        val sameTrack = cur.server?.id == server.id &&
            cur.server.shareName == server.shareName &&
            cur.item?.path == item.path &&
            player != null

        if (sameTrack) {
            _state.update {
                it.copy(
                    playlist = effectiveList,
                    currentIndex = resolvedIndex,
                    lyricsCandidates = lyricsCandidates,
                )
            }
            if (player?.isPlaying == false) {
                player?.play()
            }
            syncNotification(ctx)
            return
        }

        prepareAndPlay(
            ctx = ctx,
            server = server,
            item = effectiveList[resolvedIndex],
            playlist = effectiveList,
            index = resolvedIndex,
            lyricsCandidates = lyricsCandidates,
            smbClient = smbClient,
        )
    }

    @OptIn(UnstableApi::class)
    private fun prepareAndPlay(
        ctx: Context,
        server: SmbServer,
        item: SmbFileItem,
        playlist: List<SmbFileItem>,
        index: Int,
        lyricsCandidates: List<SmbFileItem>,
        smbClient: SmbClientManager,
    ) {
        val exo = ensurePlayer(ctx)
        val dataSourceFactory = SmbDataSource.Factory(server, item.path, smbClient)
        val mediaUri = Uri.parse("smb://${server.host}/${Uri.encode(item.path)}")
        val mediaSource = ProgressiveMediaSource.Factory(dataSourceFactory)
            .createMediaSource(MediaItem.fromUri(mediaUri))

        exo.setMediaSource(mediaSource)
        exo.playWhenReady = true
        exo.prepare()

        _state.update {
            it.copy(
                server = server,
                item = item,
                playlist = playlist,
                currentIndex = index,
                lyricsCandidates = lyricsCandidates,
                isPlaying = true,
                positionMs = 0L,
                durationMs = 0L,
            )
        }
        startPolling()
        syncNotification(ctx)
        loadCoverForNotification(ctx, server, item)
    }

    private fun loadCoverForNotification(ctx: Context, server: SmbServer, item: SmbFileItem) {
        coverJob?.cancel()
        KeepAliveService.updateAudioCover(ctx, null)
        val trackKey = "${server.id}|${server.shareName}|${item.path}"
        coverJob = scope.launch {
            val loader = SmbBrowserApplication.containerOf(ctx).thumbnailLoader
            val cover = runCatching {
                loader.loadRoundedCoverBitmap(server, item, sizePx = 128, radiusPx = 28f)
            }.getOrNull()
            val cur = _state.value
            val currentKey = "${cur.server?.id}|${cur.server?.shareName}|${cur.item?.path}"
            if (cur.hasActiveTrack && currentKey == trackKey) {
                KeepAliveService.updateAudioCover(ctx, cover)
            }
        }
    }

    fun playIndex(index: Int) {
        val st = _state.value
        val ctx = appContext ?: return
        val srv = st.server ?: return
        val client = smbClientRef ?: return
        if (st.playlist.isEmpty() || index !in st.playlist.indices) return
        prepareAndPlay(
            ctx = ctx,
            server = srv,
            item = st.playlist[index],
            playlist = st.playlist,
            index = index,
            lyricsCandidates = st.lyricsCandidates,
            smbClient = client,
        )
    }

    fun playNext(autoTriggered: Boolean = false) {
        val st = _state.value
        val list = st.playlist
        if (list.isEmpty()) return
        val nextIndex = computeNextIndex(
            currentIndex = st.currentIndex,
            size = list.size,
            mode = st.playMode,
            autoTriggered = autoTriggered,
        )
        if (nextIndex == null) {
            _state.update { it.copy(isPlaying = false) }
            appContext?.let { syncNotification(it) }
            return
        }
        if (nextIndex == st.currentIndex && autoTriggered) {
            seekTo(0L)
            player?.play()
            appContext?.let { syncNotification(it) }
        } else {
            if (st.playMode == AudioPlayMode.SHUFFLE && st.currentIndex in list.indices) {
                shuffleHistory.addLast(st.currentIndex)
                if (shuffleHistory.size > 50) shuffleHistory.removeFirst()
            }
            playIndex(nextIndex)
        }
    }

    fun playPrevious() {
        val st = _state.value
        val list = st.playlist
        if (list.isEmpty()) return
        if (list.size == 1) {
            seekTo(0L)
            player?.play()
            return
        }
        if (st.playMode == AudioPlayMode.SHUFFLE) {
            while (shuffleHistory.isNotEmpty()) {
                val prev = shuffleHistory.removeLast()
                if (prev in list.indices && prev != st.currentIndex) {
                    playIndex(prev)
                    return
                }
            }
            val rand = pickRandomIndex(st.currentIndex, list.size)
            playIndex(rand)
            return
        }
        val prevIndex = if (st.currentIndex <= 0) list.lastIndex else st.currentIndex - 1
        playIndex(prevIndex)
    }

    fun cyclePlayMode(): AudioPlayMode {
        val nextMode = _state.value.playMode.next()
        _state.update { it.copy(playMode = nextMode) }
        return nextMode
    }

    fun togglePlayPause() {
        val exo = player ?: return
        if (exo.isPlaying) {
            exo.pause()
        } else {
            if (exo.playbackState == Player.STATE_ENDED) {
                exo.seekTo(0L)
            }
            exo.play()
        }
        appContext?.let { syncNotification(it) }
    }

    fun seekTo(positionMs: Long) {
        val exo = player ?: return
        val clamped = positionMs.coerceAtLeast(0L)
        exo.seekTo(clamped)
        _state.update { it.copy(positionMs = clamped) }
        appContext?.let { KeepAliveService.updateAudioProgress(it, clamped, _state.value.durationMs) }
    }

    fun seekBy(deltaMs: Long) {
        val exo = player ?: return
        val dur = exo.duration.takeIf { it > 0L } ?: 0L
        val next = (exo.currentPosition + deltaMs).coerceAtLeast(0L)
        val target = if (dur > 0L) next.coerceAtMost(dur) else next
        seekTo(target)
    }

    fun stop() {
        pollJob?.cancel()
        pollJob = null
        coverJob?.cancel()
        coverJob = null
        player?.stop()
        player?.clearMediaItems()
        _state.value = AudioPlaybackState(
            playMode = _state.value.playMode,
        )
        appContext?.let { syncNotification(it) }
    }

    private fun ensurePlayer(ctx: Context): ExoPlayer {
        player?.let { return it }
        val attrs = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .build()
        return ExoPlayer.Builder(ctx)
            .setAudioAttributes(attrs, true)
            .setHandleAudioBecomingNoisy(true)
            .build()
            .also { exo ->
                exo.addListener(
                    object : Player.Listener {
                        override fun onIsPlayingChanged(isPlaying: Boolean) {
                            _state.update { it.copy(isPlaying = isPlaying) }
                            appContext?.let { syncNotification(it) }
                        }

                        override fun onPlaybackStateChanged(playbackState: Int) {
                            if (playbackState == Player.STATE_ENDED && _state.value.hasActiveTrack) {
                                playNext(autoTriggered = true)
                            }
                        }
                    },
                )
                player = exo
            }
    }

    private fun startPolling() {
        pollJob?.cancel()
        pollJob = scope.launch {
            var lastNotifSyncMs = 0L
            var lastDurationMs = 0L
            while (true) {
                val exo = player
                if (exo != null && _state.value.hasActiveTrack) {
                    val dur = exo.duration.takeIf { it > 0L } ?: 0L
                    val pos = exo.currentPosition.coerceAtLeast(0L)
                    _state.update { it.copy(positionMs = pos, durationMs = dur) }
                    val now = System.currentTimeMillis()
                    if ((dur > 0L && lastDurationMs == 0L) || now - lastNotifSyncMs >= 1000L) {
                        lastNotifSyncMs = now
                        lastDurationMs = dur
                        appContext?.let { KeepAliveService.updateAudioProgress(it, pos, dur) }
                    }
                }
                delay(250L)
            }
        }
    }

    private fun syncNotification(ctx: Context) {
        val st = _state.value
        KeepAliveService.updateAudioState(
            context = ctx,
            trackTitle = st.trackTitle.takeIf { st.hasActiveTrack },
            isPlaying = st.isPlaying,
            positionMs = st.positionMs,
            durationMs = st.durationMs,
        )
    }

    internal fun computeNextIndex(
        currentIndex: Int,
        size: Int,
        mode: AudioPlayMode,
        autoTriggered: Boolean,
    ): Int? {
        if (size <= 0) return null
        val safeIdx = currentIndex.coerceIn(0, size - 1)
        if (mode == AudioPlayMode.SHUFFLE) {
            return pickRandomIndex(safeIdx, size)
        }
        if (!autoTriggered) {
            return (safeIdx + 1) % size
        }
        return when (mode) {
            AudioPlayMode.SINGLE_LOOP -> safeIdx
            AudioPlayMode.LIST_LOOP -> (safeIdx + 1) % size
            AudioPlayMode.SEQUENTIAL -> if (safeIdx + 1 < size) safeIdx + 1 else null
            AudioPlayMode.SHUFFLE -> pickRandomIndex(safeIdx, size)
        }
    }

    private fun pickRandomIndex(currentIndex: Int, size: Int): Int {
        if (size <= 1) return 0
        val candidate = Random.nextInt(size - 1)
        return if (candidate >= currentIndex) candidate + 1 else candidate
    }
}
