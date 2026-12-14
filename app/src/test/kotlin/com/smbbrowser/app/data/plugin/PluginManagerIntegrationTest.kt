package com.smbbrowser.app.data.plugin

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.smbbrowser.app.data.crypto.Sha256Verifier
import com.smbbrowser.app.data.update.UpdateMirrorRoute
import com.smbbrowser.plugin.sdk.QingzhouPluginIds
import com.sun.net.httpserver.HttpServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayOutputStream
import java.io.File
import java.net.InetSocketAddress
import java.util.jar.Attributes
import java.util.jar.JarEntry
import java.util.jar.JarOutputStream
import java.util.jar.Manifest

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = android.app.Application::class)
class PluginManagerIntegrationTest {

    private lateinit var context: Context
    private lateinit var pluginsDir: File

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        pluginsDir = File(context.filesDir, "plugins")
        pluginsDir.listFiles()?.forEach { f ->
            f.setWritable(true)
            f.delete()
        }
    }

    @After
    fun tearDown() {
        pluginsDir.listFiles()?.forEach { f ->
            f.setWritable(true)
            f.delete()
        }
    }

    @Test
    fun `recoverBackupIfNeeded restores valid backup when primary plugin file is missing`() {
        val manager = PluginManager(
            context = context,
            releaseApiUrls = emptyList(),
            routes = emptyList(),
            requireOfficialSignature = false,
            autoInitRefresh = false,
        )
        val spec = manager.specFor(QingzhouPluginIds.OFFICE)!!
        val target = manager.pluginFileFor(spec)
        val backup = File(pluginsDir, "${spec.assetFileName}.bak")
        val jarBytes = buildMinimalPluginJar(QingzhouPluginIds.OFFICE)
        backup.parentFile?.mkdirs()
        backup.writeBytes(jarBytes)
        assertFalse(target.exists())

        manager.refreshInstalledStates()

        assertTrue("Primary plugin should be restored from .bak", target.isFile)
        assertFalse("Backup file should be consumed after recovery", backup.exists())
        assertEquals(jarBytes.size.toLong(), target.length())
        assertFalse("Restored plugin must be locked read-only", target.canWrite())
    }

    @Test
    fun `downloadAndInstallPlugin rejects tampered payload and preserves existing plugin`() {
        val goodBytes = buildMinimalPluginJar(QingzhouPluginIds.OFFICE)
        val tamperedBytes = goodBytes + "CORRUPTED".toByteArray()
        val expectedSha = sha256Hex(goodBytes)

        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        val baseUrl = "http://127.0.0.1:${server.address.port}"
        try {
            val assetName = QingzhouPluginIds.OFFICE_ASSET_NAME
            val releaseJson = """
                {
                  "tag_name": "v2.0.1",
                  "body": "test",
                  "assets": [
                    {
                      "name": "$assetName",
                      "size": ${tamperedBytes.size},
                      "browser_download_url": "$baseUrl/assets/$assetName"
                    },
                    {
                      "name": "SHA256SUMS.txt",
                      "size": 120,
                      "browser_download_url": "$baseUrl/assets/SHA256SUMS.txt"
                    }
                  ]
                }
            """.trimIndent()
            server.createContext("/latest") { ex -> respond(ex, 200, releaseJson.toByteArray()) }
            server.createContext("/assets/SHA256SUMS.txt") { ex ->
                respond(ex, 200, "$expectedSha  $assetName\n".toByteArray())
            }
            server.createContext("/assets/$assetName") { ex -> respond(ex, 200, tamperedBytes) }
            server.start()

            val manager = PluginManager(
                context = context,
                releaseApiUrls = listOf("$baseUrl/latest"),
                routes = listOf(UpdateMirrorRoute("local", "Local") { it }),
                requireOfficialSignature = false,
                autoInitRefresh = false,
            )
            val spec = manager.specFor(QingzhouPluginIds.OFFICE)!!
            val existing = manager.pluginFileFor(spec).apply {
                parentFile?.mkdirs()
                writeBytes(goodBytes)
                setReadOnly()
            }

            manager.downloadAndInstallPlugin(QingzhouPluginIds.OFFICE)
            val state = awaitPluginStatus(manager, QingzhouPluginIds.OFFICE, PluginDownloadStatus.ERROR)

            assertEquals(PluginDownloadStatus.ERROR, state.status)
            assertNotNull(state.errorMessage)
            assertTrue(state.errorMessage!!.contains("SHA-256"))
            assertTrue("Existing plugin must remain intact", existing.isFile)
            assertEquals(goodBytes.size.toLong(), existing.length())
            assertFalse("Temporary .part file must be cleaned up", File(pluginsDir, "$assetName.part").exists())
        } finally {
            server.stop(0)
        }
    }

    @Test
    fun `downloadAndInstallPlugin rejects unsigned jar when official signature is required`() {
        val unsignedBytes = buildMinimalPluginJar(QingzhouPluginIds.OFFICE)
        val sha = sha256Hex(unsignedBytes)

        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        val baseUrl = "http://127.0.0.1:${server.address.port}"
        try {
            val assetName = QingzhouPluginIds.OFFICE_ASSET_NAME
            val releaseJson = """
                {
                  "tag_name": "v2.0.1",
                  "body": "test",
                  "assets": [
                    {
                      "name": "$assetName",
                      "size": ${unsignedBytes.size},
                      "browser_download_url": "$baseUrl/assets/$assetName",
                      "digest": "sha256:$sha"
                    }
                  ]
                }
            """.trimIndent()
            server.createContext("/latest") { ex -> respond(ex, 200, releaseJson.toByteArray()) }
            server.createContext("/assets/$assetName") { ex -> respond(ex, 200, unsignedBytes) }
            server.start()

            val manager = PluginManager(
                context = context,
                releaseApiUrls = listOf("$baseUrl/latest"),
                routes = listOf(UpdateMirrorRoute("local", "Local") { it }),
                requireOfficialSignature = true,
                autoInitRefresh = false,
            )

            manager.downloadAndInstallPlugin(QingzhouPluginIds.OFFICE)
            val state = awaitPluginStatus(manager, QingzhouPluginIds.OFFICE, PluginDownloadStatus.ERROR)

            assertEquals(PluginDownloadStatus.ERROR, state.status)
            assertFalse(manager.pluginFileFor(manager.specFor(QingzhouPluginIds.OFFICE)!!).exists())
        } finally {
            server.stop(0)
        }
    }

    @Test
    fun `uninstallPlugin deletes read-only plugin file and resets state`() {
        val manager = PluginManager(
            context = context,
            releaseApiUrls = emptyList(),
            routes = emptyList(),
            requireOfficialSignature = false,
            autoInitRefresh = false,
        )
        val spec = manager.specFor(QingzhouPluginIds.ARCHIVE)!!
        val target = manager.pluginFileFor(spec).apply {
            parentFile?.mkdirs()
            writeBytes(buildMinimalPluginJar(QingzhouPluginIds.ARCHIVE))
            setReadOnly()
        }
        assertTrue(target.isFile)

        manager.uninstallPlugin(QingzhouPluginIds.ARCHIVE)

        assertFalse("Uninstalled plugin file must be removed", target.exists())
        val item = manager.plugins.value.first { it.spec.id == QingzhouPluginIds.ARCHIVE }
        assertFalse(item.isInstalled)
    }

    private fun awaitPluginStatus(
        manager: PluginManager,
        pluginId: String,
        expected: PluginDownloadStatus,
        timeoutMs: Long = 5000L,
    ): PluginDownloadState {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            val st = manager.plugins.value.first { it.spec.id == pluginId }.download
            if (st.status == expected) return st
            Thread.sleep(25)
        }
        return manager.plugins.value.first { it.spec.id == pluginId }.download
    }

    private fun buildMinimalPluginJar(pluginId: String): ByteArray {
        val manifest = Manifest().apply {
            mainAttributes[Attributes.Name.MANIFEST_VERSION] = "1.0"
            mainAttributes.putValue("X-Qingzhou-Plugin-Id", pluginId)
        }
        val baos = ByteArrayOutputStream()
        JarOutputStream(baos, manifest).use { jos ->
            jos.putNextEntry(JarEntry("classes.dex"))
            jos.write("dex\n035\u0000dummy".toByteArray())
            jos.closeEntry()
        }
        return baos.toByteArray()
    }

    private fun sha256Hex(bytes: ByteArray): String {
        val digest = java.security.MessageDigest.getInstance("SHA-256").digest(bytes)
        return digest.joinToString("") { "%02x".format(it) }
    }

    private fun respond(exchange: com.sun.net.httpserver.HttpExchange, code: Int, body: ByteArray) {
        exchange.sendResponseHeaders(code, body.size.toLong())
        exchange.responseBody.use { it.write(body) }
    }
}
