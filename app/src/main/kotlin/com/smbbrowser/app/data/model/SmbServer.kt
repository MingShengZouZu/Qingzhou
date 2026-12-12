package com.smbbrowser.app.data.model

import androidx.compose.runtime.Immutable
import kotlinx.serialization.Serializable
import java.util.UUID

@Immutable
@Serializable
data class SmbServer(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val host: String,
    val port: Int = 445,
    val shareName: String = "",
    val isGuest: Boolean = false,
    val username: String = "",
    val password: String = "",
    val domain: String = "",
    val lastConnectedAt: Long = 0L,
) {
    val hostDisplay: String
        get() = buildString {
            append(host.trim())
            if (port != 445) {
                append(":$port")
            }
        }

    val displayAddress: String
        get() = buildString {
            append(host.trim())
            if (port != 445) {
                append(":$port")
            }
            val cleanShare = shareName.trim().trim('/', '\\')
            if (cleanShare.isNotEmpty()) {
                append("/$cleanShare")
            }
        }
}
