package com.smbbrowser.app.data.storage

import android.content.Context
import androidx.compose.runtime.Immutable
import com.smbbrowser.app.data.model.FileCategory
import com.smbbrowser.app.data.model.SmbFileItem
import com.smbbrowser.app.data.model.SmbServer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Immutable
@Serializable
data class RecentFileRecord(
    val id: String,
    val serverId: String,
    val serverName: String,
    val shareName: String,
    val path: String,
    val name: String,
    val size: Long,
    val lastModifiedMillis: Long,
    val visitedAt: Long,
) {
    fun toSmbFileItem(): SmbFileItem = SmbFileItem(
        name = name,
        path = path,
        isDirectory = false,
        size = size,
        lastModifiedMillis = lastModifiedMillis,
    )

    val locationLabel: String
        get() {
            val parent = path.replace('\\', '/').substringBeforeLast('/', "")
            return if (parent.isBlank()) {
                "$serverName / $shareName"
            } else {
                "$serverName / $shareName / ${parent.substringAfterLast('/')}"
            }
        }
}

class RecentFilesRepository(context: Context) {
    private val legacyPrefs = context.getSharedPreferences(LEGACY_PREFS_NAME, Context.MODE_PRIVATE)
    private val db = MediaIndexDatabase(context)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private val _recentFiles = MutableStateFlow<List<RecentFileRecord>>(emptyList())
    val recentFiles: StateFlow<List<RecentFileRecord>> = _recentFiles.asStateFlow()

    // In-memory hot window for instant Home UI rendering (top 1,200 newest items);
    // full 20,000+ corpus lives in SQLite + FTS5 and is queried directly on search.
    private val _indexedMedia = MutableStateFlow<List<RecentFileRecord>>(emptyList())
    val indexedMedia: StateFlow<List<RecentFileRecord>> = _indexedMedia.asStateFlow()

    private val _totalIndexedCount = MutableStateFlow(0)
    val totalIndexedCount: StateFlow<Int> = _totalIndexedCount.asStateFlow()

    init {
        scope.launch {
            migrateLegacyPrefsIfNeeded()
            _recentFiles.value = db.loadRecent(MAX_RECENT)
            _indexedMedia.value = db.loadIndexed(HOT_INDEX_WINDOW)
            _totalIndexedCount.value = db.countIndexed()
        }
    }

    fun recordVisit(server: SmbServer, item: SmbFileItem) {
        if (item.isDirectory || server.shareName.isBlank()) return
        val now = System.currentTimeMillis()
        val id = "${server.id}|${server.shareName}|${item.path}"
        val entry = RecentFileRecord(
            id = id,
            serverId = server.id,
            serverName = server.name,
            shareName = server.shareName,
            path = item.path,
            name = item.name,
            size = item.size,
            lastModifiedMillis = item.lastModifiedMillis,
            visitedAt = now,
        )
        _recentFiles.update { current ->
            (listOf(entry) + current.filterNot { it.id == id }).take(MAX_RECENT)
        }
        val shouldIndex = isIndexableCategory(item.category)
        if (shouldIndex) {
            _indexedMedia.update { current ->
                (listOf(entry) + current.filterNot { it.id == id }).take(HOT_INDEX_WINDOW)
            }
        }
        scope.launch {
            runCatching {
                db.upsertRecent(entry, MAX_RECENT)
                if (shouldIndex) {
                    db.upsertIndexedBatch(listOf(entry), MAX_INDEXED)
                    _totalIndexedCount.value = db.countIndexed()
                }
            }
        }
    }

    fun indexDirectoryFiles(server: SmbServer, items: List<SmbFileItem>) {
        if (server.shareName.isBlank() || items.isEmpty()) return
        val now = System.currentTimeMillis()
        val candidates = items
            .asSequence()
            .filter { !it.isDirectory && isIndexableCategory(it.category) }
            .sortedByDescending { it.lastModifiedMillis }
            .take(MAX_PER_DIR_INDEX)
            .map { item ->
                RecentFileRecord(
                    id = "${server.id}|${server.shareName}|${item.path}",
                    serverId = server.id,
                    serverName = server.name,
                    shareName = server.shareName,
                    path = item.path,
                    name = item.name,
                    size = item.size,
                    lastModifiedMillis = item.lastModifiedMillis,
                    visitedAt = now,
                )
            }
            .toList()
        if (candidates.isEmpty()) return

        _indexedMedia.update { current ->
            val newIds = candidates.mapTo(HashSet(candidates.size)) { it.id }
            (candidates + current.filterNot { it.id in newIds }).take(HOT_INDEX_WINDOW)
        }
        scope.launch {
            runCatching {
                db.upsertIndexedBatch(candidates, MAX_INDEXED)
                _totalIndexedCount.value = db.countIndexed()
            }
        }
    }

    suspend fun searchIndexed(query: String, limit: Int = 80): List<RecentFileRecord> =
        withContext(Dispatchers.IO) {
            db.searchIndexed(query, limit)
        }

    fun clearRecentFiles() {
        _recentFiles.value = emptyList()
        scope.launch { runCatching { db.clearRecent() } }
    }

    fun removeByServer(serverId: String) {
        _recentFiles.update { list -> list.filterNot { it.serverId == serverId } }
        _indexedMedia.update { list -> list.filterNot { it.serverId == serverId } }
        scope.launch {
            runCatching {
                db.removeByServer(serverId)
                _totalIndexedCount.value = db.countIndexed()
            }
        }
    }

    private fun migrateLegacyPrefsIfNeeded() {
        if (legacyPrefs.getBoolean(KEY_MIGRATED_TO_SQLITE, false)) return
        val oldRecent = loadLegacyList(KEY_RECENT_FILES)
        val oldIndexed = loadLegacyList(KEY_INDEXED_MEDIA)
        runCatching {
            oldRecent.reversed().forEach { db.upsertRecent(it, MAX_RECENT) }
            if (oldIndexed.isNotEmpty()) {
                db.upsertIndexedBatch(oldIndexed, MAX_INDEXED)
            }
            legacyPrefs.edit()
                .remove(KEY_RECENT_FILES)
                .remove(KEY_INDEXED_MEDIA)
                .putBoolean(KEY_MIGRATED_TO_SQLITE, true)
                .apply()
        }
    }

    private fun loadLegacyList(key: String): List<RecentFileRecord> {
        val raw = legacyPrefs.getString(key, null) ?: return emptyList()
        return runCatching {
            json.decodeFromString<List<RecentFileRecord>>(raw)
        }.getOrDefault(emptyList())
    }

    private fun isIndexableCategory(category: FileCategory): Boolean = when (category) {
        FileCategory.IMAGE,
        FileCategory.VIDEO,
        FileCategory.DOCUMENT,
        FileCategory.CODE,
        FileCategory.AUDIO,
        -> true
        else -> false
    }

    companion object {
        private const val LEGACY_PREFS_NAME = "qingzhou_recent_files_v1"
        private const val KEY_RECENT_FILES = "recent_files"
        private const val KEY_INDEXED_MEDIA = "indexed_media"
        private const val KEY_MIGRATED_TO_SQLITE = "migrated_to_sqlite_v1"

        private const val MAX_RECENT = 50
        private const val HOT_INDEX_WINDOW = 1200
        private const val MAX_INDEXED = 20_000
        private const val MAX_PER_DIR_INDEX = 200
    }
}
