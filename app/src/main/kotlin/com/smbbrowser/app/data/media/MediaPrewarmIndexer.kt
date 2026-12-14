package com.smbbrowser.app.data.media

import androidx.compose.runtime.Immutable
import com.smbbrowser.app.data.model.FileCategory
import com.smbbrowser.app.data.model.SmbFileItem
import com.smbbrowser.app.data.model.SmbServer
import com.smbbrowser.app.data.smb.SmbClientManager
import com.smbbrowser.app.data.storage.RecentFilesRepository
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
import kotlinx.coroutines.withContext
import java.net.InetSocketAddress
import java.net.Socket
import java.util.concurrent.ConcurrentHashMap

@Immutable
data class PrewarmStatus(
    val isRunning: Boolean = false,
    val scannedDirs: Int = 0,
    val warmedThumbs: Int = 0,
    val lastFinishedAt: Long = 0L,
)

/**
 * Lightweight background pre-indexer & thumbnail pre-warmer (inspired by shader pre-warming).
 *
 * Softly scans reachable SMB servers up to depth 2 with strict directory/file caps and low
 * concurrency, populating [RecentFilesRepository.indexedMedia] and warming [ThumbnailLoader]
 * disk cache so Home Search, 图片/视频/文档/音频 categories, and 回忆 work immediately.
 */
class MediaPrewarmIndexer(
    private val smbClient: SmbClientManager,
    private val recentFilesRepository: RecentFilesRepository,
    private val thumbnailLoader: ThumbnailLoader,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var activeJob: Job? = null
    private val revokedServerIds = ConcurrentHashMap.newKeySet<String>()

    private val _status = MutableStateFlow(PrewarmStatus())
    val status: StateFlow<PrewarmStatus> = _status.asStateFlow()

    /** N10 fix: immediately revoke a deleted server so in-flight prewarm stops indexing it. */
    fun cancelServer(serverId: String) {
        revokedServerIds.add(serverId)
        activeJob?.cancel()
    }

    fun triggerPrewarm(
        servers: List<SmbServer>,
        enableThumbnails: Boolean,
        force: Boolean = false,
    ) {
        if (servers.isEmpty()) return
        servers.forEach { revokedServerIds.remove(it.id) }
        if (activeJob?.isActive == true) {
            if (!force) return
            activeJob?.cancel()
        }
        val now = System.currentTimeMillis()
        if (!force && _status.value.lastFinishedAt > 0L && now - _status.value.lastFinishedAt < COOLDOWN_MS) {
            return
        }

        activeJob = scope.launch {
            if (!force) {
                // Keep cold launch 100% uncontended for first-frame rendering.
                delay(1400L)
            }
            _status.update { it.copy(isRunning = true, scannedDirs = 0, warmedThumbs = 0) }

            val thumbCandidates = mutableListOf<Pair<SmbServer, SmbFileItem>>()
            var scannedDirs = 0

            try {
                for (server in servers) {
                    if (revokedServerIds.contains(server.id)) continue
                    if (!isHostReachable(server.host, server.port)) continue

                    val shareNames = resolveShares(server)
                    if (shareNames.isEmpty()) continue

                    var serverDirsScanned = 0
                    for (shareName in shareNames) {
                        if (serverDirsScanned >= MAX_DIRS_PER_SERVER) break
                        val shareServer = server.copy(shareName = shareName)
                        val queue = ArrayDeque<Pair<String, Int>>()
                        queue.add("" to 0)

                        while (
                            queue.isNotEmpty() &&
                            serverDirsScanned < MAX_DIRS_PER_SERVER &&
                            !revokedServerIds.contains(server.id)
                        ) {
                            val (path, depth) = queue.removeFirst()
                            val items = smbClient.listDirectory(shareServer, path).getOrNull()
                            if (items == null || revokedServerIds.contains(server.id)) continue
                            serverDirsScanned++
                            scannedDirs++
                            _status.update { it.copy(scannedDirs = scannedDirs) }

                            val files = items.filter { !it.isDirectory }
                            if (files.isNotEmpty()) {
                                recentFilesRepository.indexDirectoryFiles(shareServer, files)
                                files.forEach { file ->
                                    if (
                                        (file.category == FileCategory.IMAGE || file.category == FileCategory.VIDEO) &&
                                        file.size > 0L
                                    ) {
                                        thumbCandidates.add(shareServer to file)
                                    }
                                }
                            }

                            if (depth < MAX_DEPTH) {
                                items
                                    .asSequence()
                                    .filter { it.isDirectory && !shouldSkipDir(it.name) }
                                    .sortedByDescending { it.lastModifiedMillis }
                                    .take(MAX_SUBDIRS_PER_LEVEL)
                                    .forEach { dir ->
                                        queue.add(dir.path to (depth + 1))
                                    }
                            }

                            // Gentle pacing so foreground SMB browsing never stalls.
                            delay(45L)
                        }
                    }
                }

                if (enableThumbnails && thumbCandidates.isNotEmpty()) {
                    val prioritized = thumbCandidates
                        .distinctBy { (srv, item) -> "${srv.id}|${srv.shareName}|${item.path}" }
                        .sortedByDescending { (_, item) -> item.lastModifiedMillis }
                        .take(MAX_PREWARM_THUMBS)

                    var warmed = 0
                    for ((srv, item) in prioritized) {
                        runCatching {
                            thumbnailLoader.loadThumbnail(srv, item)
                        }
                        warmed++
                        _status.update { it.copy(warmedThumbs = warmed) }
                        delay(70L)
                    }
                }
            } finally {
                _status.update {
                    it.copy(
                        isRunning = false,
                        lastFinishedAt = System.currentTimeMillis(),
                    )
                }
            }
        }
    }

    private suspend fun resolveShares(server: SmbServer): List<String> {
        if (server.shareName.isNotBlank()) return listOf(server.shareName)
        val shares = smbClient.listShares(server).getOrNull().orEmpty()
        return shares
            .asSequence()
            .map { it.name.trim() }
            .filter { name ->
                name.isNotBlank() &&
                    !name.endsWith("$") &&
                    !name.equals("IPC$", ignoreCase = true) &&
                    !name.equals("print$", ignoreCase = true)
            }
            .take(MAX_SHARES_PER_SERVER)
            .toList()
    }

    private suspend fun isHostReachable(host: String, port: Int): Boolean = withContext(Dispatchers.IO) {
        val cleanHost = host.trim()
        if (cleanHost.isEmpty()) return@withContext false
        runCatching {
            Socket().use { socket ->
                socket.connect(InetSocketAddress(cleanHost, port), 450)
            }
            true
        }.getOrDefault(false)
    }

    private fun shouldSkipDir(name: String): Boolean {
        val lower = name.lowercase()
        return lower.startsWith(".") ||
            lower.startsWith("$") ||
            lower.startsWith("#") ||
            lower.startsWith("@") ||
            lower == "system volume information" ||
            lower == "node_modules" ||
            lower == "windows" ||
            lower == "program files" ||
            lower == "program files (x86)"
    }

    companion object {
        private const val COOLDOWN_MS = 5 * 60 * 1000L
        private const val MAX_SHARES_PER_SERVER = 8
        private const val MAX_DEPTH = 3
        private const val MAX_SUBDIRS_PER_LEVEL = 10
        private const val MAX_DIRS_PER_SERVER = 45
        private const val MAX_PREWARM_THUMBS = 24
    }
}
