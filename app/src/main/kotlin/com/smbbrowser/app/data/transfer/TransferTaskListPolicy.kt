package com.smbbrowser.app.data.transfer

import com.smbbrowser.app.data.model.TransferStatus
import com.smbbrowser.app.data.model.TransferTask
import java.security.MessageDigest

/**
 * Pure policies for transfer list retention (N07), monotonic terminal states (A12),
 * and version-bound preview cache keys (N05).
 */
object TransferTaskListPolicy {

    /**
     * Keeps ALL active tasks without truncation while bounding finished history to [maxHistory].
     * Fixes N07 where active tasks beyond item 70 disappeared from UI and could not be cancelled.
     */
    fun prependTask(
        existing: List<TransferTask>,
        newTask: TransferTask,
        maxHistory: Int,
    ): List<TransferTask> {
        val combined = listOf(newTask) + existing
        val active = combined.filter { it.isActive }
        val finished = combined.filterNot { it.isActive }.take(maxHistory.coerceAtLeast(0))
        return active + finished
    }

    /**
     * Monotonic state transition guard (A12): once a task reaches a terminal state
     * (COMPLETED / FAILED / CANCELLED), late progress or completion callbacks can never
     * overwrite it back to RUNNING or COMPLETED.
     */
    fun applyUpdate(
        current: TransferTask,
        transform: (TransferTask) -> TransferTask,
    ): TransferTask {
        if (!current.isActive) return current
        val next = transform(current)
        if (current.status == TransferStatus.CANCELLED && next.status != TransferStatus.CANCELLED) {
            return current
        }
        return next
    }

    /**
     * Builds a collision-resistant preview cache filename bound to remote endpoint,
     * path, size, and last-modified timestamp (fixes N05 same-length overwrite stale cache).
     */
    fun buildVersionedPreviewFileName(
        serverId: String,
        host: String,
        shareName: String,
        remotePath: String,
        size: Long,
        lastModifiedMillis: Long,
        displayName: String,
    ): String {
        val rawKey = "$serverId|$host|$shareName|$remotePath|$size|$lastModifiedMillis"
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(rawKey.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
            .take(24)
        val safeName = displayName.replace(Regex("[\\\\/:*?\"<>|]"), "_").takeLast(80)
        return "${digest}_$safeName"
    }
}
