package com.smbbrowser.app.ui.servers

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.smbbrowser.app.data.model.SmbServer
import com.smbbrowser.app.data.smb.DiscoveredHost
import com.smbbrowser.app.data.smb.LanScanUpdate
import com.smbbrowser.app.data.smb.LanScanner
import com.smbbrowser.app.ui.common.QingzhouIconButton
import com.smbbrowser.app.ui.common.QingzhouIcons
import com.smbbrowser.app.ui.common.QingzhouProgressBar
import com.smbbrowser.app.ui.common.QingzhouShapeDiffusionIndication
import com.smbbrowser.app.ui.common.QingzhouSheetDialog
import com.smbbrowser.app.ui.theme.LocalQingzhouGlass
import com.smbbrowser.app.ui.theme.qingzhouGlassSurface

@Composable
fun LanDiscoverySheet(
    scanner: LanScanner,
    existingServers: List<SmbServer> = emptyList(),
    onTestConnection: suspend (SmbServer) -> Result<String>,
    onSaveAndConnect: (server: SmbServer, openImmediately: Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    var scanTrigger by remember { mutableIntStateOf(0) }
    var isScanning by remember { mutableStateOf(true) }
    var subnetLabel by remember { mutableStateOf<String?>(null) }
    var progress by remember { mutableFloatStateOf(0f) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    val hosts = remember { mutableStateListOf<DiscoveredHost>() }
    var selectedHost by remember { mutableStateOf<DiscoveredHost?>(null) }

    val existingByIp = remember(existingServers) {
        existingServers.associateBy { it.host.trim() }
    }

    LaunchedEffect(scanTrigger) {
        hosts.clear()
        isScanning = true
        progress = 0f
        errorMessage = null
        subnetLabel = null

        scanner.scanSubnet().collect { update ->
            when (update) {
                is LanScanUpdate.Started -> subnetLabel = update.subnetLabel
                is LanScanUpdate.Progress -> {
                    progress = if (update.total > 0) update.scanned.toFloat() / update.total else 1f
                }
                is LanScanUpdate.Found -> {
                    if (hosts.none { it.ip == update.host.ip }) {
                        hosts.add(update.host)
                    }
                }
                is LanScanUpdate.Error -> errorMessage = update.message
                LanScanUpdate.Finished -> {
                    isScanning = false
                    progress = 1f
                }
            }
        }
    }

    QingzhouSheetDialog(
        onDismissRequest = {
            if (selectedHost != null) {
                selectedHost = null
            } else {
                onDismiss()
            }
        },
    ) {
        AnimatedContent(
            targetState = selectedHost,
            transitionSpec = {
                val forward = targetState != null
                val enterSlide = if (forward) { w: Int -> w / 5 } else { w: Int -> -w / 5 }
                val exitSlide = if (forward) { w: Int -> -w / 5 } else { w: Int -> w / 5 }
                (slideInHorizontally(tween(200), enterSlide) + fadeIn(tween(180))) togetherWith
                    (slideOutHorizontally(tween(160), exitSlide) + fadeOut(tween(130)))
            },
            label = "lan_discovery_step",
        ) { activeHost ->
            if (activeHost != null) {
                LanQuickConnectContent(
                    host = activeHost,
                    existingServer = existingByIp[activeHost.ip],
                    onBack = { selectedHost = null },
                    onTestConnection = onTestConnection,
                    onSaveAndConnect = onSaveAndConnect,
                )
            } else {
                LanDiscoveryListContent(
                    isScanning = isScanning,
                    subnetLabel = subnetLabel,
                    progress = progress,
                    errorMessage = errorMessage,
                    hosts = hosts,
                    existingByIp = existingByIp,
                    onRescan = { scanTrigger++ },
                    onSelectHost = { selectedHost = it },
                )
            }
        }
    }
}

@Suppress("LongParameterList")
@Composable
private fun LanDiscoveryListContent(
    isScanning: Boolean,
    subnetLabel: String?,
    progress: Float,
    errorMessage: String?,
    hosts: List<DiscoveredHost>,
    existingByIp: Map<String, SmbServer>,
    onRescan: () -> Unit,
    onSelectHost: (DiscoveredHost) -> Unit,
) {
    val g = LocalQingzhouGlass.current
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "局域网 SMB 设备",
                    style = MaterialTheme.typography.titleLarge,
                )
                val subtitle = when {
                    isScanning && subnetLabel != null -> "正在扫描 $subnetLabel · 已发现 ${hosts.size} 台"
                    isScanning -> "正在探测当前局域网…"
                    subnetLabel != null -> "扫描完成（$subnetLabel）· 共发现 ${hosts.size} 台"
                    else -> "局域网自动发现"
                }
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            QingzhouIconButton(
                onClick = onRescan,
                enabled = !isScanning,
                size = 38.dp,
            ) {
                Icon(QingzhouIcons.Refresh, contentDescription = "重新扫描")
            }
        }

        if (isScanning) {
            QingzhouProgressBar(
                progress = progress.coerceIn(0.05f, 1f),
                height = 5.dp,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
            )
        }

        if (errorMessage != null) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.errorContainer,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = QingzhouIcons.ErrorOutline,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onErrorContainer,
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = errorMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                    )
                }
            }
        } else if (hosts.isEmpty() && !isScanning) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 40.dp, horizontal = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Icon(
                    imageVector = QingzhouIcons.Radar,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                    modifier = Modifier.size(44.dp),
                )
                Spacer(Modifier.height(12.dp))
                Text(
                    text = "未发现开放 SMB (445) 的设备",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "请确认电脑/NAS 与手机在同一 Wi-Fi 下且已开启文件共享",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(hosts, key = { it.ip }) { host ->
                    val alreadyAdded = host.ip in existingByIp
                    val itemShape = RoundedCornerShape(16.dp)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .qingzhouGlassSurface(shape = itemShape, borderWidth = 0.75.dp)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = QingzhouShapeDiffusionIndication,
                                onClick = { onSelectHost(host) },
                            ),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(42.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.75f)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = QingzhouIcons.Computer,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(22.dp),
                                )
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Text(
                                        text = host.displayName,
                                        style = MaterialTheme.typography.titleSmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false),
                                    )
                                    if (alreadyAdded) {
                                        Text(
                                            text = "已添加",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Medium,
                                            color = if (g.isDark) Color(0xFF6EE7B7) else Color(0xFF047857),
                                            modifier = Modifier
                                                .clip(CircleShape)
                                                .background(
                                                    if (g.isDark) Color(0x2434D399) else Color(0x18059669),
                                                )
                                                .padding(horizontal = 7.dp, vertical = 2.dp),
                                        )
                                    }
                                }
                                Text(
                                    text = "${host.ip}:${host.port} · SMB",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Icon(
                                imageVector = QingzhouIcons.ChevronRight,
                                contentDescription = "选择",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(14.dp))
    }
}
