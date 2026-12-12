package com.smbbrowser.app.data.model

import kotlinx.serialization.Serializable
import java.util.UUID

@Serializable
data class FavoriteFolder(
    val id: String = UUID.randomUUID().toString(),
    val serverId: String,
    val serverName: String,
    val shareName: String,
    val path: String = "",
    val label: String,
    val createdAt: Long = System.currentTimeMillis(),
) {
    val displaySubpath: String
        get() = if (path.isBlank()) {
            "$serverName · /$shareName"
        } else {
            "$serverName · /$shareName/${path.replace('\\', '/')}"
        }
}
