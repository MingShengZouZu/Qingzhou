package com.smbbrowser.app.data.update

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.smbbrowser.app.data.crypto.Sha256Verifier
import com.smbbrowser.app.data.storage.AppSettingsRepository
import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.net.InetSocketAddress

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = android.app.Application::class)
class AppUpdateManagerIntegrationTest {

    private lateinit var context: Context
    private lateinit var updatesDir: File
    private lateinit var settingsRepo: AppSettingsRepository

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        context.getSharedPreferences("smb_browser_settings_v1", Context.MODE_PRIVATE).edit().clear().commit()
        settingsRepo = AppSettingsRepository(context)
        updatesDir = File(context.cacheDir, "updates")
        updatesDir.listFiles()?.forEach { it.delete() }
    }

    @After
    fun tearDown() {
        updatesDir.listFiles()?.forEach { it.delete() }
    }

    @Test
    fun `checkForUpdate and startDownload verify SHA256SUMS and persist resolvedSha in release`() {
        val apkBytes = "FAKE-APK-BINARY-FOR-V9.9.9".toByteArray()
        val expectedSha = sha256Of(apkBytes)
        val apkName = "Qingzhou-v9.9.9.apk"

        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        val baseUrl = "http://127.0.0.1:${server.address.port}"
        try {
            val releaseJson = buildReleaseJson(
                tag = "v9.9.9",
                apkName = apkName,
                apkUrl = "$baseUrl/assets/$apkName",
                apkSize = apkBytes.size,
                sumsUrl = "$baseUrl/assets/SHA256SUMS.txt",
            )
            server.createContext("/latest") { ex -> respond(ex, 200, releaseJson.toByteArray()) }
            server.createContext("/assets/SHA256SUMS.txt") { ex ->
                respond(ex, 200, "$expectedSha  $apkName\n".toByteArray())
            }
            server.createContext("/assets/$apkName") { ex -> respond(ex, 200, apkBytes) }
            server.start()

            val manager = AppUpdateManager(
                context = context,
                settingsRepository = settingsRepo,
                releaseApiUrls = listOf("$baseUrl/latest"),
                downloadRoutes = listOf(UpdateMirrorRoute("local", "Local") { it }),
            )

            manager.checkForUpdate(manual = true)
            val available = awaitStage(manager, UpdateStage.AVAILABLE)
            assertEquals(UpdateStage.AVAILABLE, available.stage)
            assertEquals("9.9.9", available.release?.versionName)

            manager.startDownload(0)
            val ready = awaitStage(manager, UpdateStage.READY_TO_INSTALL)

            assertEquals(UpdateStage.READY_TO_INSTALL, ready.stage)
            assertEquals("N09: resolvedSha must be persisted into state.release", expectedSha, ready.release?.expectedSha256)
            val downloaded = ready.downloadedApkFile
            assertNotNull(downloaded)
            assertTrue(downloaded!!.isFile)
            assertEquals(apkBytes.size.toLong(), downloaded.length())
        } finally {
            server.stop(0)
        }
    }

    @Test
    fun `startDownload fails closed on tampered APK and cleans up files`() {
        val goodBytes = "OFFICIAL-APK-BYTES".toByteArray()
        val tamperedBytes = "TAMPERED-APK-BYTES".toByteArray()
        val expectedSha = sha256Of(goodBytes)
        val apkName = "Qingzhou-v9.9.8.apk"

        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        val baseUrl = "http://127.0.0.1:${server.address.port}"
        try {
            val releaseJson = buildReleaseJson(
                tag = "v9.9.8",
                apkName = apkName,
                apkUrl = "$baseUrl/assets/$apkName",
                apkSize = tamperedBytes.size,
                digest = "sha256:$expectedSha",
            )
            server.createContext("/latest") { ex -> respond(ex, 200, releaseJson.toByteArray()) }
            server.createContext("/assets/$apkName") { ex -> respond(ex, 200, tamperedBytes) }
            server.start()

            val manager = AppUpdateManager(
                context = context,
                settingsRepository = settingsRepo,
                releaseApiUrls = listOf("$baseUrl/latest"),
                downloadRoutes = listOf(UpdateMirrorRoute("local", "Local") { it }),
            )

            manager.checkForUpdate(manual = true)
            awaitStage(manager, UpdateStage.AVAILABLE)

            manager.startDownload(0)
            val failed = awaitStage(manager, UpdateStage.ERROR)

            assertEquals(UpdateStage.ERROR, failed.stage)
            assertTrue(failed.errorMessage.orEmpty().contains("SHA-256"))
            assertNull(failed.downloadedApkFile)
            assertFalse(File(updatesDir, "Qingzhou-9.9.8.apk").exists())
            assertFalse(File(updatesDir, "Qingzhou-9.9.8.apk.part").exists())
        } finally {
            server.stop(0)
        }
    }

    @Test
    fun `startDownload blocks installation when official SHA-256 is missing`() {
        val apkBytes = "UNSIGNED-RELEASE-APK".toByteArray()
        val apkName = "Qingzhou-v9.9.7.apk"

        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        val baseUrl = "http://127.0.0.1:${server.address.port}"
        try {
            val releaseJson = buildReleaseJson(
                tag = "v9.9.7",
                apkName = apkName,
                apkUrl = "$baseUrl/assets/$apkName",
                apkSize = apkBytes.size,
            )
            server.createContext("/latest") { ex -> respond(ex, 200, releaseJson.toByteArray()) }
            server.createContext("/assets/$apkName") { ex -> respond(ex, 200, apkBytes) }
            server.start()

            val manager = AppUpdateManager(
                context = context,
                settingsRepository = settingsRepo,
                releaseApiUrls = listOf("$baseUrl/latest"),
                downloadRoutes = listOf(UpdateMirrorRoute("local", "Local") { it }),
            )

            manager.checkForUpdate(manual = true)
            awaitStage(manager, UpdateStage.AVAILABLE)

            manager.startDownload(0)
            val failed = awaitStage(manager, UpdateStage.ERROR)

            assertEquals(UpdateStage.ERROR, failed.stage)
            assertTrue(failed.errorMessage.orEmpty().contains("缺少官方 SHA-256"))
        } finally {
            server.stop(0)
        }
    }

    @Test
    fun `checkForUpdate evicts corrupted cached APK and stays AVAILABLE`() {
        val goodBytes = "GOOD-CACHED-APK".toByteArray()
        val expectedSha = sha256Of(goodBytes)
        val apkName = "Qingzhou-v9.9.6.apk"
        updatesDir.mkdirs()
        val corruptedCache = File(updatesDir, "Qingzhou-9.9.6.apk").apply {
            writeBytes("CORRUPTED-CACHE".toByteArray())
        }

        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        val baseUrl = "http://127.0.0.1:${server.address.port}"
        try {
            val releaseJson = buildReleaseJson(
                tag = "v9.9.6",
                apkName = apkName,
                apkUrl = "$baseUrl/assets/$apkName",
                apkSize = goodBytes.size,
                digest = "sha256:$expectedSha",
            )
            server.createContext("/latest") { ex -> respond(ex, 200, releaseJson.toByteArray()) }
            server.start()

            val manager = AppUpdateManager(
                context = context,
                settingsRepository = settingsRepo,
                releaseApiUrls = listOf("$baseUrl/latest"),
                downloadRoutes = listOf(UpdateMirrorRoute("local", "Local") { it }),
            )

            manager.checkForUpdate(manual = true)
            val st = awaitStage(manager, UpdateStage.AVAILABLE)

            assertEquals(UpdateStage.AVAILABLE, st.stage)
            assertFalse("Corrupted cached APK must be deleted", corruptedCache.exists())

            manager.ignoreCurrentRelease()
            assertEquals("9.9.6", settingsRepo.settings.value.ignoredUpdateVersion)
            assertFalse(manager.state.value.showDialog)
        } finally {
            server.stop(0)
        }
    }

    private fun awaitStage(
        manager: AppUpdateManager,
        expected: UpdateStage,
        timeoutMs: Long = 5000L,
    ): UpdateUiState {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            val st = manager.state.value
            if (st.stage == expected) return st
            Thread.sleep(25)
        }
        return manager.state.value
    }

    private fun sha256Of(bytes: ByteArray): String {
        val digest = java.security.MessageDigest.getInstance("SHA-256").digest(bytes)
        return digest.joinToString("") { "%02x".format(it) }
    }

    private fun buildReleaseJson(
        tag: String,
        apkName: String,
        apkUrl: String,
        apkSize: Int,
        digest: String? = null,
        sumsUrl: String? = null,
    ): String {
        val digestField = if (digest != null) """, "digest": "$digest" """ else ""
        val sumsAsset = if (sumsUrl != null) {
            """, {"name": "SHA256SUMS.txt", "size": 120, "browser_download_url": "$sumsUrl"}"""
        } else {
            ""
        }
        return """
            {
              "tag_name": "$tag",
              "name": "Qingzhou $tag",
              "body": "release notes",
              "prerelease": false,
              "draft": false,
              "html_url": "https://example.invalid/releases/$tag",
              "assets": [
                {"name": "$apkName", "size": $apkSize, "browser_download_url": "$apkUrl"$digestField}$sumsAsset
              ]
            }
        """.trimIndent()
    }

    private fun respond(exchange: HttpExchange, code: Int, body: ByteArray) {
        exchange.sendResponseHeaders(code, body.size.toLong())
        exchange.responseBody.use { it.write(body) }
    }
}
