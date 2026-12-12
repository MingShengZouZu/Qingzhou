package com.smbbrowser.app.data.model

enum class SortField(val label: String) {
    NAME("名称"),
    SIZE("大小"),
    MODIFIED("修改时间"),
}

enum class SortDirection {
    ASC,
    DESC,
}

enum class BrowserViewMode {
    LIST,
    GRID,
}

data class SortConfig(
    val field: SortField = SortField.NAME,
    val direction: SortDirection = SortDirection.ASC,
    val foldersFirst: Boolean = true,
)

object FileListSorter {
    fun filterAndSort(
        items: List<SmbFileItem>,
        query: String,
        sort: SortConfig,
    ): List<SmbFileItem> {
        val trimmed = query.trim()
        val filtered = if (trimmed.isEmpty()) {
            items
        } else {
            items.filter { it.name.contains(trimmed, ignoreCase = true) }
        }

        val comparator = Comparator<SmbFileItem> { a, b ->
            if (sort.foldersFirst && a.isDirectory != b.isDirectory) {
                return@Comparator if (a.isDirectory) -1 else 1
            }
            val raw = when (sort.field) {
                SortField.NAME -> a.name.compareTo(b.name, ignoreCase = true)
                SortField.SIZE -> a.size.compareTo(b.size)
                SortField.MODIFIED -> a.lastModifiedMillis.compareTo(b.lastModifiedMillis)
            }
            val directed = if (sort.direction == SortDirection.ASC) raw else -raw
            if (directed != 0) directed else a.name.compareTo(b.name, ignoreCase = true)
        }
        return filtered.sortedWith(comparator)
    }
}
