package com.smbbrowser.app.data.transfer

import com.smbbrowser.app.data.model.TransferDirection
import com.smbbrowser.app.data.model.TransferStatus
import com.smbbrowser.app.data.model.TransferTask
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class TransferTaskListPolicyTest {

    private fun sampleTask(id: String, status: TransferStatus) = TransferTask(
        id = id,
        fileName = "$id.bin",
        direction = TransferDirection.DOWNLOAD,
        serverName = "NAS",
        remotePath = "/$id.bin",
        destinationLabel = "Downloads",
        totalBytes = 1024L,
        status = status,
    )

    @Test
    fun prependTask_neverTruncatesActiveTasksBeyondSeventy() {
        // Reproduces N07: adding 75 active tasks must retain all 75 active tasks
        var list = (1..60).map { sampleTask("done-$it", TransferStatus.COMPLETED) }
        for (i in 1..75) {
            list = TransferTaskListPolicy.prependTask(list, sampleTask("active-$i", TransferStatus.RUNNING), maxHistory = 50)
        }
        val activeCount = list.count { it.isActive }
        val finishedCount = list.count { !it.isActive }
        assertEquals(75, activeCount)
        assertEquals(50, finishedCount)
    }

    @Test
    fun applyUpdate_cancelledTaskNeverRevertsToRunningOrCompleted() {
        // Reproduces A12: late progress / completion callbacks must never overwrite CANCELLED
        val cancelled = sampleTask("preview-1", TransferStatus.CANCELLED)
        val afterProgress = TransferTaskListPolicy.applyUpdate(cancelled) {
            it.copy(status = TransferStatus.RUNNING, bytesTransferred = 512L)
        }
        val afterComplete = TransferTaskListPolicy.applyUpdate(cancelled) {
            it.copy(status = TransferStatus.COMPLETED, bytesTransferred = 1024L)
        }
        assertEquals(TransferStatus.CANCELLED, afterProgress.status)
        assertEquals(TransferStatus.CANCELLED, afterComplete.status)
    }

    @Test
    fun buildVersionedPreviewFileName_changesWhenEqualLengthFileMtimeChanges() {
        // Reproduces N05: Equal.txt overwritten AAA -> BBB (same 3 bytes, newer mtime)
        val v1 = TransferTaskListPolicy.buildVersionedPreviewFileName(
            serverId = "srv1",
            host = "192.168.1.10",
            shareName = "LabA",
            remotePath = "Equal.txt",
            size = 3L,
            lastModifiedMillis = 1_700_000_000_000L,
            displayName = "Equal.txt",
        )
        val v2 = TransferTaskListPolicy.buildVersionedPreviewFileName(
            serverId = "srv1",
            host = "192.168.1.10",
            shareName = "LabA",
            remotePath = "Equal.txt",
            size = 3L,
            lastModifiedMillis = 1_700_000_001_250L,
            displayName = "Equal.txt",
        )
        assertNotEquals(v1, v2)
    }
}
