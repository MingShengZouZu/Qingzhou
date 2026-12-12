package com.smbbrowser.app.data.model

import androidx.compose.runtime.Immutable
import kotlinx.serialization.Serializable
import java.util.UUID

@Serializable
enum class TransferDirection {
    DOWNLOAD,
    UPLOAD,
}

@Serializable
enum class TransferStatus {
    QUEUED,
    RUNNING,
    COMPLETED,
    FAILED,
    CANCELLED,
}

@Immutable
@Serializable
data class TransferTask(
    val id: String = UUID.randomUUID().toString(),
    val fileName: String,
    val direction: TransferDirection,
    val serverName: String,
    val remotePath: String,
    val destinationLabel: String,
    val bytesTransferred: Long = 0L,
    val totalBytes: Long = -1L,
    val speedBytesPerSec: Long = 0L,
    val averageSpeedBytesPerSec: Long = 0L,
    val status: TransferStatus = TransferStatus.QUEUED,
    val errorMessage: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val completedAt: Long = 0L,
    val isTransientPreview: Boolean = false,
) {
    val progress: Float
        get() = if (totalBytes > 0L) {
            (bytesTransferred.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)
        } else {
            if (status == TransferStatus.COMPLETED) 1f else 0f
        }

    val isActive: Boolean
        get() = status == TransferStatus.QUEUED || status == TransferStatus.RUNNING

    val etaSeconds: Long?
        get() {
            if (status != TransferStatus.RUNNING || totalBytes <= 0L || speedBytesPerSec <= 0L) return null
            val remaining = (totalBytes - bytesTransferred).coerceAtLeast(0L)
            return remaining / speedBytesPerSec
        }
}
