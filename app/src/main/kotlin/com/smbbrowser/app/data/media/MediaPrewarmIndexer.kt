package com.smbbrowser.app.data.media

import android.content.Context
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
    val currentServerName: String = "",
    val activeServerIndex: Int = 0,
    val totalServers: Int = 0,
)

/** Persistent per-server prewarm timestamp storage so cold launches skip recently indexed devices. */
interface PrewarmCooldownStore {
    fun getLastPrewarmedAt(serverId: String): Long
    fun markPrewarmed(serverId: String, timestampMs: Long)
    fun remove(serverId: String)
}

class SharedPrefsPrewarmCooldownStore(context: Context) : PrewarmCooldownStore {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    override fun getLastPrewarmedAt(serverId: String): Long = prefs.getLong(KEY_PREFIX + serverId, 0L)

    override fun markPrewarmed(serverId: String, timestampMs: Long) {
        prefs.edit().putLong(KEY_PREFIX + serverId, timestampMs).apply()
    }

    override fun remove(serverId: String) {
        prefs.edit().remove(KEY_PREFIX + serverId).apply()
    }

    private companion object {
        const val PREFS_NAME = "qingzhou_prewarm_state"
        const val KEY_PREFIX = "server_last_prewarm_"
    }
}

class InMemoryPrewarmCooldownStore : PrewarmCooldownStore {
    private val map = ConcurrentHashMap<String, Long>()
    override fun getLastPrewarmedAt(serverId: String): Long = map[serverId] ?: 0L
    override fun markPrewarmed(serverId: String, timestampMs: Long) {
        map[serverId] = timestampMs
    }
    override fun remove(serverId: String) {
        map.remove(serverId)
    }
}

/**
 * Lightweight background pre-indexer & thumbnail pre-warmer.
 *
 * Persists per-server cooldown timestamps so repeated cold launches do NOT rescan recently indexed
 * devices, while ensuring every reachable due server gets fair directory & thumbnail budgets.
 */
class MediaPrewarmIndexer(
    private val smbClient: SmbClientManager,
    private val recentFilesRepository: RecentFilesRepository,
    private val thumbnailLoader: ThumbnailLoader,
    private val cooldownStore: PrewarmCooldownStore = InMemoryPrewarmCooldownStore(),
    private val clock: () -> Long = { System.currentTimeMillis() },
    private val reachabilityChecker: suspend (String, Int) -> Boolean = ::defaultReachabilityCheck,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var activeJob: Job? = null
    private val revokedServerIds = ConcurrentHashMap.newKeySet<String>()

    private val _status = MutableStateFlow(PrewarmStatus())
    val status: StateFlow<PrewarmStatus> = _status.asStateFlow()

    /** N10 fix: immediately revoke a deleted server so in-flight prewarm stops indexing it. */
    fun cancelServer(serverId: String) {
        revokedServerIds.add(serverId)
        cooldownStore.remove(serverId)
        activeJob?.cancel()
    }

    /** Returns only servers eligible for prewarm right now (all servers when [force] is true). */
    internal fun selectDueServers(servers: List<SmbServer>, force: Boolean, nowMs: Long = clock()): List<SmbServer> {
        if (force) return servers
        return servers.filter { srv ->
            val lastAt = cooldownStore.getLastPrewarmedAt(srv.id)
            lastAt <= 0L || (nowMs - lastAt) >= AUTO_COOLDOWN_MS
        }
    }

    /** Fairly distributes the thumbnail budget across all scanned servers before recency fill. */
    internal fun selectBalancedThumbnails(
        candidatesByServer: Map<String, List<Pair<SmbServer, SmbFileItem>>>,
        budget: Int = MAX_PREWARM_THUMBS,
    ): List<Pair<SmbServer, SmbFileItem>> {
        if (candidatesByServer.isEmpty() || budget <= 0) return emptyList()
        val perServerSorted = candidatesByServer.values
            .map { list ->
                list.distinctBy { (srv, item) -> "${srv.id}|${srv.shareName}|${item.path}" }
                    .sortedByDescending { (_, item) -> item.lastModifiedMillis }
            }
            .filter { it.isNotEmpty() }
        if (perServerSorted.isEmpty()) return emptyList()

        val result = ArrayList<Pair<SmbServer, SmbFileItem>>(budget)
        val seenKeys = HashSet<String>()
        val perServerShare = (budget / perServerSorted.size).coerceAtLeast(1)

        for (serverList in perServerSorted) {
            for (pair in serverList.take(perServerShare)) {
                val key = "${pair.first.id}|${pair.first.shareName}|${pair.second.path}"
                if (result.size < budget && seenKeys.add(key)) {
                    result.add(pair)
                }
            }
        }
        if (result.size < budget) {
            val remainder = perServerSorted
                .flatten()
                .sortedByDescending { (_, item) -> item.lastModifiedMillis }
            for (pair in remainder) {
                if (result.size >= budget) break
                val key = "${pair.first.id}|${pair.first.shareName}|${pair.second.path}"
                if (seenKeys.add(key)) {
                    result.add(pair)
                }
            }
        }
        return result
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

        val now = clock()
        val dueServers = selectDueServers(servers, force = force, nowMs = now)
        if (dueServers.isEmpty()) return

        activeJob = scope.launch {
            if (!force) {
                // Keep cold launch 100% uncontended for first-frame rendering.
                delay(1400L)
            }
            _status.update {
                it.copy(
                    isRunning = true,
                    scannedDirs = 0,
                    warmedThumbs = 0,
                    currentServerName = "",
                    activeServerIndex = 0,
                    totalServers = dueServers.size,
                )
            }

            val thumbCandidatesByServer = LinkedHashMap<String, MutableList<Pair<SmbServer, SmbFileItem>>>()
            var scannedDirs = 0

            try {
                for ((index, server) in dueServers.withIndex()) {
                    if (revokedServerIds.contains(server.id)) continue
                    _status.update {
                        it.copy(
                            currentServerName = server.name.ifBlank { server.host },
                            activeServerIndex = index + 1,
                        )
                    }
                    if (!reachabilityChecker(server.host, server.port)) continue

                    val shareNames = resolveShares(server)
                    if (shareNames.isEmpty()) continue

                    var serverDirsScanned = 0
                    val serverThumbList = thumbCandidatesByServer.getOrPut(server.id) { mutableListOf() }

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
                                        serverThumbList.add(shareServer to file)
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

                    // Mark cooldown only when this server was actually reachable & scanned
                    if (serverDirsScanned > 0 && !revokedServerIds.contains(server.id)) {
                        cooldownStore.markPrewarmed(server.id, clock())
                    }
                }

                if (enableThumbnails && thumbCandidatesByServer.isNotEmpty()) {
                    val prioritized = selectBalancedThumbnails(thumbCandidatesByServer, MAX_PREWARM_THUMBS)
                    var warmed = 0
                    for ((srv, item) in prioritized) {
                        if (revokedServerIds.contains(srv.id)) continue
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
                        currentServerName = "",
                        lastFinishedAt = clock(),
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
        const val AUTO_COOLDOWN_MS = 6 * 60 * 60 * 1000L
        private const val MAX_SHARES_PER_SERVER = 8
        private const val MAX_DEPTH = 3
        private const val MAX_SUBDIRS_PER_LEVEL = 10
        private const val MAX_DIRS_PER_SERVER = 45
        private const val MAX_PREWARM_THUMBS = 24

        private suspend fun defaultReachabilityCheck(host: String, port: Int): Boolean =
            withContext(Dispatchers.IO) {
                val cleanHost = host.trim()
                if (cleanHost.isEmpty()) return@withContext false
                runCatching {
                    Socket().use { socket ->
                        socket.connect(InetSocketAddress(cleanHost, port), 450)
                    }
                    true
                }.getOrDefault(false)
            }
    }
}
