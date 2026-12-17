package com.smbbrowser.app.data.media

import com.smbbrowser.app.data.model.FileCategory
import com.smbbrowser.app.data.model.SmbFileItem
import com.smbbrowser.app.data.smb.SmbPathUtils
import com.smbbrowser.app.data.storage.RecentFileRecord

/**
 * Natural episode ordering & subtitle matcher for sequential video playback.
 *
 * Ensures "第2集" < "第10集", "EP02" < "EP10", "S01E02" < "S01E10" instead of
 * naive lexicographical sorting.
 */
object NaturalEpisodeSorter {
    private val TOKEN_REGEX = Regex("\\d+|\\D+")

    fun compareNatural(a: String, b: String): Int {
        val tokensA = TOKEN_REGEX.findAll(a.lowercase()).map { it.value }.toList()
        val tokensB = TOKEN_REGEX.findAll(b.lowercase()).map { it.value }.toList()
        val limit = minOf(tokensA.size, tokensB.size)
        for (i in 0 until limit) {
            val ta = tokensA[i]
            val tb = tokensB[i]
            if (ta == tb) continue
            val isNumA = ta[0].isDigit()
            val isNumB = tb[0].isDigit()
            if (isNumA && isNumB) {
                val strippedA = ta.trimStart('0')
                val strippedB = tb.trimStart('0')
                if (strippedA.length != strippedB.length) {
                    return strippedA.length.compareTo(strippedB.length)
                }
                val numCmp = strippedA.compareTo(strippedB)
                if (numCmp != 0) return numCmp
                if (ta.length != tb.length) return ta.length.compareTo(tb.length)
            } else {
                val strCmp = ta.compareTo(tb)
                if (strCmp != 0) return strCmp
            }
        }
        return tokensA.size.compareTo(tokensB.size)
    }

    fun sortEpisodes(videos: List<SmbFileItem>): List<SmbFileItem> =
        videos.distinctBy { it.path }.sortedWith { x, y -> compareNatural(x.name, y.name) }

    fun sameServerCategoryItems(
        records: List<RecentFileRecord>,
        anchor: RecentFileRecord,
        anchorItem: SmbFileItem,
        category: FileCategory,
    ): List<SmbFileItem> {
        val list = records
            .filter {
                it.serverId == anchor.serverId &&
                    it.shareName == anchor.shareName &&
                    it.toSmbFileItem().category == category
            }
            .distinctBy { it.path }
            .map { it.toSmbFileItem() }
        return if (list.any { it.path == anchorItem.path }) list else listOf(anchorItem)
    }

    fun sameDirectoryVideos(
        records: List<RecentFileRecord>,
        anchor: RecentFileRecord,
        anchorItem: SmbFileItem,
    ): List<SmbFileItem> {
        val parentDir = SmbPathUtils.parentOf(anchor.path)
        val sameDir = sortEpisodes(
            records.filter {
                it.serverId == anchor.serverId &&
                    it.shareName == anchor.shareName &&
                    SmbPathUtils.parentOf(it.path) == parentDir &&
                    it.toSmbFileItem().category == FileCategory.VIDEO
            }.map { it.toSmbFileItem() },
        )
        return if (sameDir.any { it.path == anchorItem.path }) sameDir else listOf(anchorItem)
    }

    fun findMatchingSubtitle(video: SmbFileItem, subtitles: List<SmbFileItem>): SmbFileItem? {
        if (subtitles.isEmpty()) return null
        val base = video.name.substringBeforeLast('.').lowercase()
        return subtitles.firstOrNull { sub ->
            sub.name.substringBeforeLast('.').lowercase() == base
        } ?: subtitles.firstOrNull { sub ->
            sub.name.lowercase().startsWith(base)
        }
    }
}
