package com.smbbrowser.app.ui.common

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.smbbrowser.app.data.model.SmbServer
import com.smbbrowser.app.data.smb.SmbProtocolProbe
import com.smbbrowser.app.data.smb.SmbProtocolStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext

enum class HomeDeviceBadgeTone {
    EMPTY,
    CHECKING,
    ALL_ONLINE,
    PARTIAL_OFFLINE,
    ALL_OFFLINE,
}

data class HomeDeviceBadgeState(
    val label: String,
    val tone: HomeDeviceBadgeTone,
    val onlineCount: Int,
    val offlineCount: Int,
)

/**
 * Pure calculation for the Home screen device status pill so Home immediately reflects
 * live online/offline states rather than showing a static total count.
 */
fun resolveHomeDeviceBadge(
    servers: List<SmbServer>,
    protocolMap: Map<String, SmbProtocolStatus>,
): HomeDeviceBadgeState {
    if (servers.isEmpty()) {
        return HomeDeviceBadgeState("添加设备", HomeDeviceBadgeTone.EMPTY, 0, 0)
    }
    var online = 0
    var offline = 0
    var probedCount = 0
    for (srv in servers) {
        when (protocolMap[srv.id]) {
            is SmbProtocolStatus.Supported, is SmbProtocolStatus.Unsupported -> {
                online++
                probedCount++
            }
            is SmbProtocolStatus.Offline -> {
                offline++
                probedCount++
            }
            null -> Unit
        }
    }
    if (probedCount == 0) {
        return HomeDeviceBadgeState("${servers.size} 台设备", HomeDeviceBadgeTone.CHECKING, 0, 0)
    }
    return when {
        offline == 0 -> HomeDeviceBadgeState(
            label = if (servers.size == 1) "在线" else "$online 台在线",
            tone = HomeDeviceBadgeTone.ALL_ONLINE,
            onlineCount = online,
            offlineCount = 0,
        )
        online == 0 -> HomeDeviceBadgeState(
            label = if (servers.size == 1) "设备离线" else "$offline 台离线",
            tone = HomeDeviceBadgeTone.ALL_OFFLINE,
            onlineCount = 0,
            offlineCount = offline,
        )
        else -> HomeDeviceBadgeState(
            label = "$online/${servers.size} 在线",
            tone = HomeDeviceBadgeTone.PARTIAL_OFFLINE,
            onlineCount = online,
            offlineCount = offline,
        )
    }
}

/**
 * Shared live SMB server reachability tracker hoisted at root so both Home and Devices
 * stay synchronized on startup, tab switches, app resume, and 15s foreground intervals.
 */
@Composable
fun rememberLiveServerProtocols(
    servers: List<SmbServer>,
    triggerKey: Any?,
    isForeground: Boolean = true,
): Map<String, SmbProtocolStatus> {
    var protocolMap by remember { mutableStateOf<Map<String, SmbProtocolStatus>>(emptyMap()) }
    var resumeEpoch by remember { mutableIntStateOf(0) }
    val lifecycleOwner = LocalLifecycleOwner.current

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                resumeEpoch++
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val serverProbeKey = remember(servers) { servers.joinToString("|") { "${it.id}:${it.host}:${it.port}" } }
    LaunchedEffect(serverProbeKey, triggerKey, resumeEpoch, isForeground) {
        if (servers.isEmpty()) {
            protocolMap = emptyMap()
            return@LaunchedEffect
        }
        if (!isForeground) return@LaunchedEffect
        delay(220L)
        while (isActive) {
            val probed = withContext(Dispatchers.IO) {
                coroutineScope {
                    servers.map { srv ->
                        async { srv.id to SmbProtocolProbe.probe(srv.host, srv.port) }
                    }.awaitAll().toMap()
                }
            }
            protocolMap = probed
            delay(15_000L)
        }
    }
    return protocolMap
}
