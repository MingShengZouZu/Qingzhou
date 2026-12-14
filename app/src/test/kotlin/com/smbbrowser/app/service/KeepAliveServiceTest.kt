package com.smbbrowser.app.service

import android.app.Application
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import androidx.test.core.app.ApplicationProvider
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class KeepAliveServiceTest {

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        KeepAliveService.updateAudioState(context, trackTitle = null, isPlaying = false)
        KeepAliveService.updateRuntimeState(context, transferCount = 0, keepAlive = true)
    }

    @After
    fun tearDown() {
        KeepAliveService.updateAudioState(context, trackTitle = null, isPlaying = false)
        KeepAliveService.updateRuntimeState(context, transferCount = 0, keepAlive = true)
    }

    @Test
    fun `idle service stops itself immediately without foreground notification`() {
        val controller = Robolectric.buildService(KeepAliveService::class.java).create()
        val service = controller.get()

        val result = service.onStartCommand(Intent(context, KeepAliveService::class.java), 0, 1)

        assertEquals(android.app.Service.START_NOT_STICKY, result)
        assertNull(service.onBind(null))
        assertTrue("Idle KeepAliveService must call stopSelf (A13)", Shadows.shadowOf(service).isStoppedBySelf)
        val nm = context.getSystemService(NotificationManager::class.java)
        assertNotNull(nm.getNotificationChannel("qingzhou_keepalive_v1"))
        controller.destroy()
    }

    @Test
    fun `active transfer starts foreground with dataSync notification and stops on ACTION_STOP_SERVICE`() {
        KeepAliveService.updateRuntimeState(context, transferCount = 2, keepAlive = true)
        val controller = Robolectric.buildService(KeepAliveService::class.java).create()
        val service = controller.get()

        service.onStartCommand(Intent(context, KeepAliveService::class.java), 0, 1)
        val shadow = Shadows.shadowOf(service)
        assertFalse(shadow.isStoppedBySelf)
        assertNotNull("Foreground notification should be posted", shadow.lastForegroundNotification)

        val stopIntent = Intent(context, KeepAliveService::class.java).apply {
            action = "com.smbbrowser.app.action.STOP_SERVICE"
        }
        service.onStartCommand(stopIntent, 0, 2)
        assertTrue(shadow.isStoppedBySelf)
        controller.destroy()
    }

    @Test
    fun `audio playback with cover and progress builds media notification and handles stop`() {
        KeepAliveService.updateAudioState(
            context = context,
            trackTitle = "青花瓷.flac",
            isPlaying = true,
            positionMs = 65_000L,
            durationMs = 240_000L,
        )
        val controller = Robolectric.buildService(KeepAliveService::class.java).create()
        val service = controller.get()

        service.onStartCommand(Intent(context, KeepAliveService::class.java), 0, 1)
        val bitmap = Bitmap.createBitmap(8, 8, Bitmap.Config.ARGB_8888)
        KeepAliveService.updateAudioCover(context, bitmap)
        KeepAliveService.updateAudioProgress(context, positionMs = 90_000L, durationMs = 240_000L)

        val shadow = Shadows.shadowOf(service)
        assertFalse(shadow.isStoppedBySelf)
        assertNotNull(shadow.lastForegroundNotification)

        val stopAudio = Intent(context, KeepAliveService::class.java).apply {
            action = "com.smbbrowser.app.action.STOP_AUDIO"
        }
        service.onStartCommand(stopAudio, 0, 2)
        assertTrue("Stopping audio with 0 active transfers must stop service", shadow.isStoppedBySelf)
        controller.destroy()
    }

    @Test
    fun `Android 15 onTimeout stops foreground and stops self gracefully`() {
        KeepAliveService.updateRuntimeState(context, transferCount = 1, keepAlive = true)
        val controller = Robolectric.buildService(KeepAliveService::class.java).create()
        val service = controller.get()
        service.onStartCommand(Intent(context, KeepAliveService::class.java), 0, 7)

        service.onTimeout(7, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)

        assertTrue("onTimeout must call stopSelf gracefully", Shadows.shadowOf(service).isStoppedBySelf)
        controller.destroy()
    }
}
