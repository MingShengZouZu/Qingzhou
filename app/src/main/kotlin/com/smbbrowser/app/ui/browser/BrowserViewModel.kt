package com.smbbrowser.app.ui.browser

import android.net.Uri
import android.os.SystemClock
import com.smbbrowser.app.data.model.BrowserViewMode
import com.smbbrowser.app.data.model.FileListSorter
import com.smbbrowser.app.data.model.SmbFileItem
import com.smbbrowser.app.data.model.SmbServer
import com.smbbrowser.app.data.model.SortConfig
import com.smbbrowser.app.data.model.SortDirection
import com.smbbrowser.app.data.model.SortField
import com.smbbrowser.app.data.smb.SmbClientManager
import com.smbbrowser.app.data.smb.SmbPathUtils
import com.smbbrowser.app.data.storage.ServerRepository
import com.smbbrowser.app.data.transfer.TransferManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File

data class BrowserUiState(
    val server: SmbServer,
    val currentPath: String = "",
    val loadedPath: String = "",
    val hasLoadedOnce: Boolean = false,
    val rawItems: List<SmbFileItem> = emptyList(),
    val visibleItems: List<SmbFileItem> = emptyList(),
    val isLoading: Boolean = true,
    val isSwitchingDir: Boolean = false,
    val isRefreshing: Boolean = false,
    val errorMessage: String? = null,
    val searchQuery: String = "",
    val isSearchActive: Boolean = false,
    val sortConfig: SortConfig = SortConfig(),
    val viewMode: BrowserViewMode = BrowserViewMode.LIST,
    val selectedPaths: Set<String> = emptySet(),
    val isBusyAction: Boolean = false,
) {
    val isSelectionMode: Boolean
        get() = selectedPaths.isNotEmpty()
}

sealed interface BrowserEvent {
    data class ShowMessage(val message: String) : BrowserEvent
    data class OpenLocalFile(val file: File, val mimeType: String) : BrowserEvent
}

class BrowserController(
    private val server: SmbServer,
    private val smbClient: SmbClientManager,
    private val serverRepository: ServerRepository,
    private val transferManager: TransferManager,
    initialPath: String = "",
    initialViewMode: BrowserViewMode = BrowserViewMode.LIST,
    showHiddenFiles: Boolean = false,
    private val onDirectoryLoaded: (SmbServer, List<SmbFileItem>) -> Unit = { _, _ -> },
) {
    private data class CachedDir(
        val rawItems: List<SmbFileItem>,
        val visibleItems: List<SmbFileItem>,
        val sortConfig: SortConfig,
        val showHidden: Boolean,
    )

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val normalizedInitialPath = SmbPathUtils.normalize(initialPath)
    private var showHidden: Boolean = showHiddenFiles
    private var loadJob: Job? = null
    private var hasMarkedConnected: Boolean = false
    private val dirCache = LinkedHashMap<String, CachedDir>()

    private val _uiState = MutableStateFlow(
        BrowserUiState(
            server = server,
            currentPath = normalizedInitialPath,
            viewMode = initialViewMode,
        ),
    )
    val uiState: StateFlow<BrowserUiState> = _uiState.asStateFlow()

    private val _events = MutableSharedFlow<BrowserEvent>(extraBufferCapacity = 8)
    val events: SharedFlow<BrowserEvent> = _events.asSharedFlow()

    init {
        loadPath(normalizedInitialPath, isRefresh = false)
    }

    fun navigateTo(path: String) {
        val normalized = SmbPathUtils.normalize(path)
        val curState = _uiState.value
        val validCached = dirCache[normalized]?.takeIf {
            it.sortConfig == curState.sortConfig && it.showHidden == showHidden
        }
        _uiState.update { state ->
            if (validCached != null) {
                state.copy(
                    currentPath = normalized,
                    loadedPath = normalized,
                    hasLoadedOnce = true,
                    rawItems = validCached.rawItems,
                    visibleItems = validCached.visibleItems,
                    selectedPaths = emptySet(),
                    searchQuery = "",
                    isSearchActive = false,
                    isLoading = false,
                    isSwitchingDir = false,
                    errorMessage = null,
                )
            } else {
                state.copy(
                    currentPath = normalized,
                    selectedPaths = emptySet(),
                    searchQuery = "",
                    isSearchActive = false,
                )
            }
        }
        loadPath(normalized, isRefresh = false, silent = validCached != null)
    }

    fun navigateUp(): Boolean {
        val current = _uiState.value.currentPath
        if (current.isEmpty()) return false
        navigateTo(SmbPathUtils.parentOf(current))
        return true
    }

    fun refresh() {
        loadPath(_uiState.value.currentPath, isRefresh = true)
    }

    fun setShowHiddenFiles(show: Boolean) {
        if (showHidden == show) return
        showHidden = show
        _uiState.update { state ->
            state.copy(
                visibleItems = computeVisible(state.rawItems, state.searchQuery, state.sortConfig),
            )
        }
    }

    fun setSearchActive(active: Boolean) {
        _uiState.update { state ->
            val nextQuery = if (active) state.searchQuery else ""
            state.copy(
                isSearchActive = active,
                searchQuery = nextQuery,
                visibleItems = computeVisible(state.rawItems, nextQuery, state.sortConfig),
            )
        }
    }

    fun updateSearchQuery(query: String) {
        _uiState.update { state ->
            state.copy(
                searchQuery = query,
                visibleItems = computeVisible(state.rawItems, query, state.sortConfig),
            )
        }
    }

    fun updateSortField(field: SortField) {
        _uiState.update { state ->
            val nextDirection = if (state.sortConfig.field == field) {
                if (state.sortConfig.direction == SortDirection.ASC) SortDirection.DESC else SortDirection.ASC
            } else {
                SortDirection.ASC
            }
            val nextSort = state.sortConfig.copy(field = field, direction = nextDirection)
            state.copy(
                sortConfig = nextSort,
                visibleItems = computeVisible(state.rawItems, state.searchQuery, nextSort),
            )
        }
    }

    fun toggleFoldersFirst() {
        _uiState.update { state ->
            val nextSort = state.sortConfig.copy(foldersFirst = !state.sortConfig.foldersFirst)
            state.copy(
                sortConfig = nextSort,
                visibleItems = computeVisible(state.rawItems, state.searchQuery, nextSort),
            )
        }
    }

    fun toggleViewMode() {
        _uiState.update { state ->
            val next = if (state.viewMode == BrowserViewMode.LIST) BrowserViewMode.GRID else BrowserViewMode.LIST
            state.copy(viewMode = next)
        }
    }

    fun toggleSelect(item: SmbFileItem) {
        _uiState.update { state ->
            val next = state.selectedPaths.toMutableSet()
            if (!next.add(item.path)) next.remove(item.path)
            state.copy(selectedPaths = next)
        }
    }

    fun selectAll() {
        _uiState.update { state ->
            state.copy(selectedPaths = state.visibleItems.map { it.path }.toSet())
        }
    }

    fun clearSelection() {
        _uiState.update { it.copy(selectedPaths = emptySet()) }
    }

    fun createFolder(name: String) {
        val current = _uiState.value.currentPath
        scope.launch {
            _uiState.update { it.copy(isBusyAction = true) }
            val result = smbClient.createDirectory(server, current, name)
            _uiState.update { it.copy(isBusyAction = false) }
            result.onSuccess {
                _events.tryEmit(BrowserEvent.ShowMessage("已创建文件夹“${name.trim()}”"))
                loadPath(current, isRefresh = true)
            }.onFailure { err ->
                _events.tryEmit(BrowserEvent.ShowMessage(err.localizedMessage ?: "创建文件夹失败"))
            }
        }
    }

    fun renameItem(item: SmbFileItem, newName: String) {
        val current = _uiState.value.currentPath
        scope.launch {
            _uiState.update { it.copy(isBusyAction = true) }
            val result = smbClient.rename(server, item, newName)
            _uiState.update { it.copy(isBusyAction = false) }
            result.onSuccess {
                _events.tryEmit(BrowserEvent.ShowMessage("已重命名为“${newName.trim()}”"))
                loadPath(current, isRefresh = true)
            }.onFailure { err ->
                _events.tryEmit(BrowserEvent.ShowMessage(err.localizedMessage ?: "重命名失败"))
            }
        }
    }

    fun deleteItems(items: List<SmbFileItem>) {
        if (items.isEmpty()) return
        val current = _uiState.value.currentPath
        scope.launch {
            _uiState.update { it.copy(isBusyAction = true, selectedPaths = emptySet()) }
            var successCount = 0
            var lastError: String? = null
            for (item in items) {
                smbClient.delete(server, item)
                    .onSuccess { successCount++ }
                    .onFailure { lastError = it.localizedMessage }
            }
            _uiState.update { it.copy(isBusyAction = false) }
            val msg = when {
                successCount == items.size -> "已删除 $successCount 项"
                successCount > 0 -> "已删除 $successCount/${items.size} 项（部分失败：${lastError ?: "未知错误"}）"
                else -> "删除失败：${lastError ?: "未知错误"}"
            }
            _events.tryEmit(BrowserEvent.ShowMessage(msg))
            loadPath(current, isRefresh = true)
        }
    }

    fun pasteItems(
        sourceServer: SmbServer,
        items: List<SmbFileItem>,
        isMove: Boolean,
        onFinished: () -> Unit = {},
    ) {
        if (items.isEmpty()) return
        val targetDir = _uiState.value.currentPath
        val sameShare = sourceServer.id == server.id &&
            sourceServer.shareName.equals(server.shareName, ignoreCase = true)

        scope.launch {
            _uiState.update { it.copy(isBusyAction = true) }
            var successCount = 0
            var lastError: String? = null
            for (item in items) {
                val res = if (isMove && sameShare) {
                    smbClient.moveItem(server, item, targetDir)
                } else {
                    // N01 fix: cross-share move deletes only individually verified source files & empty dirs
                    smbClient.copyItem(
                        sourceServer = sourceServer,
                        item = item,
                        targetServer = server,
                        targetDirPath = targetDir,
                        deleteVerifiedSource = isMove,
                    )
                }
                res.onSuccess { successCount++ }
                    .onFailure { lastError = it.localizedMessage }
            }
            _uiState.update { it.copy(isBusyAction = false) }
            val verb = if (isMove) "移动" else "复制"
            val msg = when {
                successCount == items.size -> "已${verb} $successCount 项到当前目录"
                successCount > 0 -> "已${verb} $successCount/${items.size} 项（部分失败：${lastError ?: "未知错误"}）"
                else -> "${verb}失败：${lastError ?: "未知错误"}"
            }
            _events.tryEmit(BrowserEvent.ShowMessage(msg))
            loadPath(targetDir, isRefresh = true)
            onFinished()
        }
    }

    fun downloadItems(items: List<SmbFileItem>) {
        val files = items.filter { !it.isDirectory }
        if (files.isEmpty()) {
            _events.tryEmit(BrowserEvent.ShowMessage("当前仅支持下载文件（暂不支持整目录打包下载）"))
            return
        }
        files.forEach { transferManager.enqueueDownload(server, it) }
        clearSelection()
        _events.tryEmit(BrowserEvent.ShowMessage("已将 ${files.size} 个文件加入下载队列"))
    }

    fun uploadUris(uris: List<Uri>) {
        if (uris.isEmpty()) return
        val current = _uiState.value.currentPath
        uris.forEach { uri ->
            transferManager.enqueueUpload(server, current, uri) {
                scope.launch {
                    if (_uiState.value.currentPath == current) {
                        loadPath(current, isRefresh = true)
                    }
                }
            }
        }
        _events.tryEmit(BrowserEvent.ShowMessage("已将 ${uris.size} 个文件加入上传队列"))
    }

    fun openFileExternally(item: SmbFileItem) {
        if (item.isDirectory) return
        scope.launch {
            _events.tryEmit(BrowserEvent.ShowMessage("正在缓存“${item.name}”以打开..."))
            val result = transferManager.downloadToCacheForOpen(server, item)
            result.onSuccess { file ->
                _events.tryEmit(
                    BrowserEvent.OpenLocalFile(
                        file = file,
                        mimeType = SmbPathUtils.guessMimeType(item.name),
                    ),
                )
            }.onFailure { err ->
                _events.tryEmit(BrowserEvent.ShowMessage(err.localizedMessage ?: "打开文件失败"))
            }
        }
    }

    private fun loadPath(path: String, isRefresh: Boolean, silent: Boolean = false) {
        loadJob?.cancel()
        loadJob = scope.launch {
            val isColdLoad = !_uiState.value.hasLoadedOnce
            val coldLoadStartedAt = if (isColdLoad) SystemClock.uptimeMillis() else 0L
            var shimmerJob: Job? = null
            if (silent) {
                // Let the 420ms directory entrance animation finish completely before background revalidation
                delay(520L)
            } else if (isColdLoad && !isRefresh) {
                // Defer skeleton mounting by 280ms so fast LAN shares never mount/tear-down
                // ShimmerListSkeleton mid-slide during the Shares -> Browser route transition.
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        isSwitchingDir = false,
                        isRefreshing = false,
                        errorMessage = null,
                    )
                }
                shimmerJob = scope.launch {
                    delay(280L)
                    _uiState.update { state ->
                        if (!state.hasLoadedOnce && state.currentPath == path && state.errorMessage == null) {
                            state.copy(isLoading = true)
                        } else {
                            state
                        }
                    }
                }
            } else {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        isSwitchingDir = !isColdLoad && !isRefresh,
                        isRefreshing = isRefresh,
                        errorMessage = null,
                    )
                }
            }
            val result = smbClient.listDirectory(server, path)
            shimmerJob?.cancel()
            result.onSuccess { items ->
                val currentSort = _uiState.value.sortConfig
                val currentQuery = _uiState.value.searchQuery
                val currentShowHidden = showHidden
                val sortedVisible = withContext(Dispatchers.Default) {
                    computeVisible(items, currentQuery, currentSort)
                }
                if (currentQuery.isEmpty()) {
                    dirCache[path] = CachedDir(
                        rawItems = items,
                        visibleItems = sortedVisible,
                        sortConfig = currentSort,
                        showHidden = currentShowHidden,
                    )
                    if (dirCache.size > 40) {
                        val oldestKey = dirCache.keys.firstOrNull()
                        if (oldestKey != null) dirCache.remove(oldestKey)
                    }
                }
                // On cold entry from Shares -> Browser, let the ~210ms route slide finish before
                // committing the LazyColumn items so the slide stays locked at 120fps.
                if (isColdLoad && !isRefresh) {
                    val elapsed = SystemClock.uptimeMillis() - coldLoadStartedAt
                    val remaining = 210L - elapsed
                    if (remaining > 0L) {
                        delay(remaining)
                    }
                }
                _uiState.update { state ->
                    if (state.currentPath != path) return@update state
                    val finalVisible = if (state.searchQuery == currentQuery && state.sortConfig == currentSort) {
                        sortedVisible
                    } else {
                        computeVisible(items, state.searchQuery, state.sortConfig)
                    }
                    // On silent background revalidation, skip emitting a new state if nothing changed!
                    if (silent && state.loadedPath == path && state.visibleItems == finalVisible && !state.isLoading && !state.isRefreshing) {
                        return@update state
                    }
                    state.copy(
                        loadedPath = path,
                        hasLoadedOnce = true,
                        rawItems = items,
                        visibleItems = finalVisible,
                        isLoading = false,
                        isSwitchingDir = false,
                        isRefreshing = false,
                        errorMessage = null,
                    )
                }
                // Defer global repository writes (SQLite media indexing + markConnected) until after
                // the page slide & item cascade settle, preventing top-level app recomposition mid-animation.
                val shouldMarkConnected = !hasMarkedConnected
                if (shouldMarkConnected) hasMarkedConnected = true
                scope.launch {
                    delay(520L)
                    if (shouldMarkConnected) {
                        serverRepository.markConnected(server.id)
                    }
                    onDirectoryLoaded(server, items)
                }
            }.onFailure { err ->
                _uiState.update { state ->
                    if (state.currentPath != path) return@update state
                    state.copy(
                        hasLoadedOnce = true,
                        isLoading = false,
                        isSwitchingDir = false,
                        isRefreshing = false,
                        errorMessage = if (dirCache.containsKey(path)) null else (err.localizedMessage ?: "无法连接到共享目录，请检查网络和服务器状态"),
                    )
                }
            }
        }
    }

    private fun computeVisible(
        raw: List<SmbFileItem>,
        query: String,
        sort: SortConfig,
    ): List<SmbFileItem> {
        val base = if (showHidden) {
            raw
        } else {
            raw.filterNot { item ->
                item.name.startsWith(".") ||
                    item.name.equals("desktop.ini", ignoreCase = true) ||
                    item.name.equals("thumbs.db", ignoreCase = true)
            }
        }
        return FileListSorter.filterAndSort(base, query, sort)
    }

    fun dispose() {
        scope.cancel()
    }
}
