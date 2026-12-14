package com.smbbrowser.app.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.os.Build
import android.os.IBinder
import android.view.View
import android.widget.RemoteViews
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.smbbrowser.app.MainActivity
import com.smbbrowser.app.R
import com.smbbrowser.app.data.media.AudioPlaybackManager
import java.util.Locale

class KeepAliveService : Service() {

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        isServiceRunning = true
        ensureChannel()
    }

    override fun onDestroy() {
        isServiceRunning = false
        super.onDestroy()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        isServiceRunning = true
        when (intent?.action) {
            ACTION_TOGGLE_PLAY -> {
                AudioPlaybackManager.togglePlayPause()
                return START_STICKY
            }
            ACTION_PREV_TRACK -> {
                AudioPlaybackManager.playPrevious()
                return START_STICKY
            }
            ACTION_NEXT_TRACK -> {
                AudioPlaybackManager.playNext(autoTriggered = false)
                return START_STICKY
            }
            ACTION_STOP_AUDIO -> {
                AudioPlaybackManager.stop()
                if (activeTransfers <= 0) {
                    stopForeground(STOP_FOREGROUND_REMOVE)
                    stopSelf()
                }
                return START_NOT_STICKY
            }
            ACTION_STOP_SERVICE -> {
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
                return START_NOT_STICKY
            }
        }

        // A13 fix: stop immediately if neither audio playback nor active transfer is running
        val hasAudio = currentTrackTitle != null
        val hasTransfers = activeTransfers > 0
        if (!hasAudio && !hasTransfers) {
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            return START_NOT_STICKY
        }

        val notification = buildNotification(this)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val type = when {
                hasAudio && hasTransfers ->
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK or ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
                hasAudio -> ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
                else -> ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
            }
            runCatching {
                startForeground(NOTIFICATION_ID, notification, type)
            }.onFailure {
                startForeground(NOTIFICATION_ID, notification)
            }
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
        return START_NOT_STICKY
    }

    override fun onTimeout(startId: Int, fgsType: Int) {
        // Android 15+ dataSync FGS timeout compliance: stop gracefully before system throws RemoteServiceException
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf(startId)
    }

    private fun ensureChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(NotificationManager::class.java) ?: return
            val channel = NotificationChannel(
                CHANNEL_ID,
                "轻舟后台与音频播放",
                NotificationManager.IMPORTANCE_LOW,
            ).apply {
                description = "用于在切后台时维持音频播放、文件传输与进程保活"
                setShowBadge(false)
            }
            nm.createNotificationChannel(channel)
        }
    }

    companion object {
        private const val CHANNEL_ID = "qingzhou_keepalive_v1"
        private const val NOTIFICATION_ID = 10086
        private const val ACTION_UPDATE = "com.smbbrowser.app.action.UPDATE_KEEPALIVE"
        private const val ACTION_TOGGLE_PLAY = "com.smbbrowser.app.action.TOGGLE_PLAY"
        private const val ACTION_PREV_TRACK = "com.smbbrowser.app.action.PREV_TRACK"
        private const val ACTION_NEXT_TRACK = "com.smbbrowser.app.action.NEXT_TRACK"
        private const val ACTION_STOP_AUDIO = "com.smbbrowser.app.action.STOP_AUDIO"
        private const val ACTION_STOP_SERVICE = "com.smbbrowser.app.action.STOP_SERVICE"

        @Volatile
        private var isServiceRunning: Boolean = false

        @Volatile
        private var currentTrackTitle: String? = null

        @Volatile
        private var currentCoverArt: Bitmap? = null

        @Volatile
        private var currentIsPlaying: Boolean = false

        @Volatile
        private var currentPositionMs: Long = 0L

        @Volatile
        private var currentDurationMs: Long = 0L

        @Volatile
        private var activeTransfers: Int = 0

        @Volatile
        private var keepAliveEnabled: Boolean = true

        fun updateAudioState(
            context: Context,
            trackTitle: String?,
            isPlaying: Boolean,
            positionMs: Long = 0L,
            durationMs: Long = 0L,
        ) {
            val prevTitle = currentTrackTitle
            currentTrackTitle = trackTitle
            currentIsPlaying = isPlaying
            if (trackTitle == null) {
                currentPositionMs = 0L
                currentDurationMs = 0L
                currentCoverArt = null
            } else {
                if (trackTitle != prevTitle) {
                    currentCoverArt = null
                }
                currentPositionMs = positionMs
                currentDurationMs = durationMs
            }
            sync(context)
        }

        fun updateAudioCover(context: Context, cover: Bitmap?) {
            currentCoverArt = cover
            if (isServiceRunning && currentTrackTitle != null) {
                val nm = context.applicationContext.getSystemService(NotificationManager::class.java) ?: return
                runCatching {
                    nm.notify(NOTIFICATION_ID, buildNotification(context.applicationContext))
                }
            }
        }

        fun updateAudioProgress(context: Context, positionMs: Long, durationMs: Long) {
            currentPositionMs = positionMs
            currentDurationMs = durationMs
            if (isServiceRunning && currentTrackTitle != null) {
                val nm = context.applicationContext.getSystemService(NotificationManager::class.java) ?: return
                runCatching {
                    nm.notify(NOTIFICATION_ID, buildNotification(context.applicationContext))
                }
            }
        }

        fun updateRuntimeState(context: Context, transferCount: Int, keepAlive: Boolean) {
            activeTransfers = transferCount
            keepAliveEnabled = keepAlive
            sync(context)
        }

        private fun sync(context: Context) {
            val ctx = context.applicationContext
            // A13 fix: only run FGS when audio playback or active transfers actually exist
            val shouldRun = currentTrackTitle != null || activeTransfers > 0
            if (shouldRun) {
                val intent = Intent(ctx, KeepAliveService::class.java).apply { action = ACTION_UPDATE }
                runCatching { ContextCompat.startForegroundService(ctx, intent) }
            } else {
                val intent = Intent(ctx, KeepAliveService::class.java).apply { action = ACTION_STOP_SERVICE }
                runCatching { ctx.startService(intent) }
            }
        }

        private fun serviceActionPending(context: Context, requestCode: Int, action: String): PendingIntent {
            val intent = Intent(context, KeepAliveService::class.java).apply { this.action = action }
            return PendingIntent.getService(
                context,
                requestCode,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
        }

        private fun buildNotification(context: Context): Notification {
            val openIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val contentPending = PendingIntent.getActivity(
                context,
                0,
                openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )

            val builder = NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_launcher_foreground)
                .setOngoing(true)
                .setSilent(true)
                .setOnlyAlertOnce(true)
                .setContentIntent(contentPending)
                .setPriority(NotificationCompat.PRIORITY_LOW)
                .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)

            val track = currentTrackTitle
            if (track != null) {
                builder.setStyle(NotificationCompat.DecoratedCustomViewStyle())
                val durMs = currentDurationMs
                val posMs = currentPositionMs
                val timeText = if (durMs > 0L) {
                    "${formatNotifTime(posMs)} / ${formatNotifTime(durMs)}"
                } else {
                    ""
                }
                val baseText = when {
                    currentIsPlaying && timeText.isNotEmpty() -> timeText
                    currentIsPlaying -> "播放中"
                    timeText.isNotEmpty() -> "已暂停 · $timeText"
                    else -> "已暂停"
                }
                val subtitle = if (activeTransfers > 0) "$baseText · $activeTransfers 个传输" else baseText

                val maxSec = if (durMs > 0L) (durMs / 1000L).toInt().coerceAtLeast(1) else 100
                val curSec = if (durMs > 0L) (posMs / 1000L).toInt().coerceIn(0, maxSec) else 0
                val playIconRes = if (currentIsPlaying) R.drawable.ic_notif_pause else R.drawable.ic_notif_play

                val prevPending = serviceActionPending(context, 10, ACTION_PREV_TRACK)
                val togglePending = serviceActionPending(context, 11, ACTION_TOGGLE_PLAY)
                val nextPending = serviceActionPending(context, 12, ACTION_NEXT_TRACK)
                val stopPending = serviceActionPending(context, 13, ACTION_STOP_AUDIO)

                val cover = currentCoverArt

                val compact = RemoteViews(context.packageName, R.layout.notification_audio_compact).apply {
                    if (cover != null) {
                        setViewVisibility(R.id.notif_icon, View.GONE)
                        setViewVisibility(R.id.notif_cover, View.VISIBLE)
                        setImageViewBitmap(R.id.notif_cover, cover)
                    } else {
                        setViewVisibility(R.id.notif_icon, View.VISIBLE)
                        setViewVisibility(R.id.notif_cover, View.GONE)
                    }
                    setTextViewText(R.id.notif_title, track)
                    setTextViewText(R.id.notif_subtitle, subtitle)
                    setViewVisibility(R.id.notif_progress, if (durMs > 0L) View.VISIBLE else View.GONE)
                    setProgressBar(R.id.notif_progress, maxSec, curSec, false)
                    setImageViewResource(R.id.notif_btn_play, playIconRes)
                    setOnClickPendingIntent(R.id.notif_btn_prev, prevPending)
                    setOnClickPendingIntent(R.id.notif_btn_play, togglePending)
                    setOnClickPendingIntent(R.id.notif_btn_next, nextPending)
                }

                val expanded = RemoteViews(context.packageName, R.layout.notification_audio_expanded).apply {
                    if (cover != null) {
                        setViewVisibility(R.id.notif_icon, View.GONE)
                        setViewVisibility(R.id.notif_cover, View.VISIBLE)
                        setImageViewBitmap(R.id.notif_cover, cover)
                    } else {
                        setViewVisibility(R.id.notif_icon, View.VISIBLE)
                        setViewVisibility(R.id.notif_cover, View.GONE)
                    }
                    setTextViewText(R.id.notif_title, track)
                    setTextViewText(R.id.notif_subtitle, subtitle)
                    setViewVisibility(R.id.notif_progress, if (durMs > 0L) View.VISIBLE else View.GONE)
                    setProgressBar(R.id.notif_progress, maxSec, curSec, false)
                    setImageViewResource(R.id.notif_btn_play, playIconRes)
                    setOnClickPendingIntent(R.id.notif_btn_prev, prevPending)
                    setOnClickPendingIntent(R.id.notif_btn_play, togglePending)
                    setOnClickPendingIntent(R.id.notif_btn_next, nextPending)
                    setOnClickPendingIntent(R.id.notif_btn_close, stopPending)
                }

                builder.setContentTitle(track)
                    .setContentText(subtitle)
                    .setCustomContentView(compact)
                    .setCustomBigContentView(expanded)
            } else {
                val idleSub = if (activeTransfers > 0) "后台传输中（$activeTransfers）" else "后台运行中"
                builder.setContentTitle(idleSub)
            }

            return builder.build()
        }

        private fun formatNotifTime(ms: Long): String {
            val totalSec = (ms / 1000L).coerceAtLeast(0L)
            val m = totalSec / 60L
            val s = totalSec % 60L
            return String.format(Locale.US, "%02d:%02d", m, s)
        }
    }
}
