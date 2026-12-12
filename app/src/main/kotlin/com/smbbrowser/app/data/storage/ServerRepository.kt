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

    private val _servers = MutableStateFlow(loadServers())
    val servers: StateFlow<List<SmbServer>> = _servers.asStateFlow()

    private fun loadServers(): List<SmbServer> {
        val raw = prefs.getString(KEY_SERVERS_JSON, null) ?: return emptyList()
        return runCatching {
            json.decodeFromString<List<SmbServer>>(raw).map { server ->
                server.copy(password = CredentialCipher.decrypt(server.password))
            }
        }.getOrDefault(emptyList())
    }

    private fun persist(list: List<SmbServer>) {
        val encrypted = list.map { server ->
            server.copy(password = CredentialCipher.encrypt(server.password))
        }
        val encoded = json.encodeToString(encrypted)
        prefs.edit().putString(KEY_SERVERS_JSON, encoded).apply()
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
