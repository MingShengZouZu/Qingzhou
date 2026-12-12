package com.smbbrowser.app.data.storage

import android.content.Context
import com.smbbrowser.app.data.model.FavoriteFolder
import com.smbbrowser.app.data.smb.SmbPathUtils
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

class FavoritesRepository(context: Context) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private val _favorites = MutableStateFlow(load())
    val favorites: StateFlow<List<FavoriteFolder>> = _favorites.asStateFlow()

    private fun load(): List<FavoriteFolder> {
        val raw = prefs.getString(KEY_FAVORITES, null) ?: return emptyList()
        return runCatching {
            json.decodeFromString<List<FavoriteFolder>>(raw)
        }.getOrDefault(emptyList())
    }

    private fun save(list: List<FavoriteFolder>) {
        val encoded = json.encodeToString(list)
        prefs.edit().putString(KEY_FAVORITES, encoded).apply()
        _favorites.value = list
    }

    fun isFavorite(serverId: String, shareName: String, path: String): Boolean {
        val normPath = SmbPathUtils.normalize(path)
        return _favorites.value.any {
            it.serverId == serverId &&
                it.shareName.equals(shareName, ignoreCase = true) &&
                SmbPathUtils.normalize(it.path).equals(normPath, ignoreCase = true)
        }
    }

    /**
     * 切换收藏状态；返回 true 表示已加入收藏，false 表示已取消收藏。
     */
    fun toggle(
        serverId: String,
        serverName: String,
        shareName: String,
        path: String,
    ): Boolean {
        val normPath = SmbPathUtils.normalize(path)
        val existing = _favorites.value.firstOrNull {
            it.serverId == serverId &&
                it.shareName.equals(shareName, ignoreCase = true) &&
                SmbPathUtils.normalize(it.path).equals(normPath, ignoreCase = true)
        }
        return if (existing != null) {
            save(_favorites.value.filterNot { it.id == existing.id })
            false
        } else {
            val label = normPath.substringAfterLast('\\').ifBlank { shareName }
            val entry = FavoriteFolder(
                serverId = serverId,
                serverName = serverName,
                shareName = shareName,
                path = normPath,
                label = label,
            )
            save(listOf(entry) + _favorites.value)
            true
        }
    }

    fun remove(id: String) {
        save(_favorites.value.filterNot { it.id == id })
    }

    fun removeByServer(serverId: String) {
        val next = _favorites.value.filterNot { it.serverId == serverId }
        if (next.size != _favorites.value.size) {
            save(next)
        }
    }

    companion object {
        private const val PREFS_NAME = "smb_browser_favorites_v1"
        private const val KEY_FAVORITES = "favorite_folders_json"
    }
}
