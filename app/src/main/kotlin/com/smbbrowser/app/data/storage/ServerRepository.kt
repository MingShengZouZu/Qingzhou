package com.smbbrowser.app.data.storage

import android.content.Context
import com.smbbrowser.app.data.crypto.CredentialCipher
import com.smbbrowser.app.data.model.SmbServer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

class ServerRepository(context: Context) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private val preservedCiphertexts = mutableMapOf<String, String>()

    private val _servers = MutableStateFlow(loadServers())
    val servers: StateFlow<List<SmbServer>> = _servers.asStateFlow()

    private fun loadServers(): List<SmbServer> {
        val raw = prefs.getString(KEY_SERVERS_JSON, null) ?: return emptyList()
        var needsPlaintextMigration = false
        val loaded = runCatching {
            json.decodeFromString<List<SmbServer>>(raw).map { server ->
                val stored = server.password
                if (stored.isEmpty()) {
                    server
                } else if (CredentialCipher.isEncrypted(stored)) {
                    val decrypted = CredentialCipher.decryptResult(stored)
                    if (decrypted.isSuccess) {
                        preservedCiphertexts.remove(server.id)
                        server.copy(password = decrypted.getOrThrow())
                    } else {
                        // Preserve original ciphertext so subsequent reorder/metadata saves never wipe it
                        preservedCiphertexts[server.id] = stored
                        server.copy(password = "")
                    }
                } else {
                    // Legacy plaintext credential detected -> migrate to encrypted storage
                    needsPlaintextMigration = true
                    server
                }
            }
        }.getOrDefault(emptyList())

        if (needsPlaintextMigration && loaded.isNotEmpty()) {
            runCatching { persistEncryptedOnly(loaded) }
        }
        return loaded
    }

    private fun persistEncryptedOnly(list: List<SmbServer>) {
        // A05/A06 fix: build next cipher map & encoded JSON in a copy before mutating state or disk
        val validIds = list.map { it.id }.toSet()
        val nextPreserved = preservedCiphertexts.filterKeys { it in validIds }.toMutableMap()

        val encrypted = list.map { server ->
            val pwd = server.password
            val storedPassword = when {
                server.isGuest -> {
                    // Explicit guest mode clears any previously preserved ciphertext
                    nextPreserved.remove(server.id)
                    ""
                }
                pwd.isNotEmpty() -> {
                    nextPreserved.remove(server.id)
                    CredentialCipher.encrypt(pwd)
                }
                nextPreserved.containsKey(server.id) -> nextPreserved.getValue(server.id)
                else -> ""
            }
            server.copy(password = storedPassword)
        }
        val encoded = json.encodeToString(encrypted)
        check(prefs.edit().putString(KEY_SERVERS_JSON, encoded).commit()) { "服务器配置持久化失败" }
        preservedCiphertexts.clear()
        preservedCiphertexts.putAll(nextPreserved)
    }

    private fun persist(list: List<SmbServer>) {
        persistEncryptedOnly(list)
        _servers.value = list
    }

    fun upsert(server: SmbServer) {
        val current = _servers.value.toMutableList()
        val idx = current.indexOfFirst { it.id == server.id }
        if (idx >= 0) {
            current[idx] = server
        } else {
            current.add(0, server)
        }
        persist(current)
    }

    fun delete(serverId: String) {
        persist(_servers.value.filterNot { it.id == serverId })
    }

    fun reorder(orderedIds: List<String>) {
        if (orderedIds.isEmpty()) return
        val current = _servers.value
        val byId = current.associateBy { it.id }
        val reordered = buildList {
            orderedIds.forEach { id -> byId[id]?.let(::add) }
            val seen = orderedIds.toHashSet()
            current.forEach { srv -> if (srv.id !in seen) add(srv) }
        }
        if (reordered.map { it.id } != current.map { it.id }) {
            persist(reordered)
        }
    }

    fun markConnected(serverId: String) {
        val now = System.currentTimeMillis()
        persist(
            _servers.value.map {
                if (it.id == serverId) it.copy(lastConnectedAt = now) else it
            },
        )
    }

    fun findById(serverId: String): SmbServer? {
        return _servers.value.firstOrNull { it.id == serverId }
    }

    companion object {
        private const val PREFS_NAME = "smb_browser_servers_v1"
        private const val KEY_SERVERS_JSON = "servers_json"
    }
}
