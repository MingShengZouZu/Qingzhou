package com.smbbrowser.app.data.storage

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.smbbrowser.app.data.model.SmbServer
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = android.app.Application::class)
class ServerRepositoryIntegrationTest {

    private lateinit var context: Context
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        context.getSharedPreferences("smb_browser_servers_v1", Context.MODE_PRIVATE)
            .edit()
            .clear()
            .commit()
    }

    @Test
    fun `preserved undecryptable ciphertext survives reorder and markConnected without data loss`() {
        val undecryptableCipher = "enc:v1:deadbeefdeadbeefdeadbeef:cafebabe"
        val seeded = listOf(
            SmbServer(id = "s1", name = "NAS-1", host = "192.0.2.10", username = "alice", password = undecryptableCipher, isGuest = false),
            SmbServer(id = "s2", name = "NAS-2", host = "192.0.2.20", username = "", password = "", isGuest = true),
        )
        context.getSharedPreferences("smb_browser_servers_v1", Context.MODE_PRIVATE)
            .edit()
            .putString("servers_json", json.encodeToString(seeded))
            .commit()

        val repo = ServerRepository(context)
        assertEquals("", repo.servers.value.first { it.id == "s1" }.password)

        repo.reorder(listOf("s2", "s1"))
        repo.markConnected("s1")

        val rawSaved = context.getSharedPreferences("smb_browser_servers_v1", Context.MODE_PRIVATE)
            .getString("servers_json", "")!!
        val persisted = json.decodeFromString<List<SmbServer>>(rawSaved)
        assertEquals(listOf("s2", "s1"), persisted.map { it.id })
        assertEquals(
            "Preserved ciphertext must not be wiped on reorder/markConnected",
            undecryptableCipher,
            persisted.first { it.id == "s1" }.password,
        )
    }

    @Test
    fun `switching server to explicit guest mode clears preserved ciphertext permanently`() {
        val undecryptableCipher = "enc:v1:11223344556677889900aabb:ccddeeff"
        val seeded = listOf(
            SmbServer(id = "s1", name = "NAS-1", host = "192.0.2.10", username = "alice", password = undecryptableCipher, isGuest = false),
        )
        context.getSharedPreferences("smb_browser_servers_v1", Context.MODE_PRIVATE)
            .edit()
            .putString("servers_json", json.encodeToString(seeded))
            .commit()

        val repo = ServerRepository(context)
        val current = repo.servers.value.single()
        repo.upsert(current.copy(username = "", password = "", isGuest = true))

        val rawSaved = context.getSharedPreferences("smb_browser_servers_v1", Context.MODE_PRIVATE)
            .getString("servers_json", "")!!
        val persisted = json.decodeFromString<List<SmbServer>>(rawSaved).single()
        assertTrue(persisted.isGuest)
        assertEquals("Guest switch must clear preserved ciphertext (A05)", "", persisted.password)
    }

    @Test
    fun `upsert and delete persist cleanly across repository restarts`() {
        val repo1 = ServerRepository(context)
        val s1 = SmbServer(id = "s1", name = "LivingRoom", host = "192.0.2.11", isGuest = true)
        val s2 = SmbServer(id = "s2", name = "Studio", host = "192.0.2.12", isGuest = true)
        repo1.upsert(s1)
        repo1.upsert(s2)

        val repo2 = ServerRepository(context)
        assertEquals(listOf("s2", "s1"), repo2.servers.value.map { it.id })

        repo2.delete("s2")
        val repo3 = ServerRepository(context)
        assertEquals(listOf("s1"), repo3.servers.value.map { it.id })
    }
}
