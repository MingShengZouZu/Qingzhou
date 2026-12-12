package com.smbbrowser.app.ui.plugin

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.FolderZip
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.smbbrowser.app.data.plugin.PluginDownloadStatus
import com.smbbrowser.app.data.plugin.PluginItemState
import com.smbbrowser.app.data.plugin.PluginManager
import com.smbbrowser.app.data.plugin.PluginSpec
import com.smbbrowser.app.data.smb.SmbPathUtils
import com.smbbrowser.app.ui.common.QingzhouDangerButton
import com.smbbrowser.app.ui.common.QingzhouGhostButton
import com.smbbrowser.app.ui.common.QingzhouIconButton
import com.smbbrowser.app.ui.common.QingzhouPrimaryButton
import com.smbbrowser.app.ui.common.QingzhouProgressBar
import com.smbbrowser.app.ui.common.QingzhouSpinner
import com.smbbrowser.app.ui.common.QingzhouTonalButton
import com.smbbrowser.app.ui.common.qingzhouDialogEnter
import com.smbbrowser.plugin.sdk.QingzhouPluginIds
import kotlinx.coroutines.launch

@Composable
internal fun PluginCenterSettingsPage(
    plugins: List<PluginItemState>,
    pluginManager: PluginManager,
    topPadding: Dp,
    scrollState: ScrollState,
) {
    val scope = rememberCoroutineScope()
    var statusNotice by remember { mutableStateOf<String?>(null) }

    val localPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val res = pluginManager.importLocalDexPlugin(uri)
                statusNotice = res.fold(
                    onSuccess = { spec -> "已安装「${spec.title}」，即刻生效" },
                    onFailure = { err -> err.localizedMessage ?: "导入失败" },
                )
            }
        }
    }

    val cardBorder = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f))

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .padding(start = 16.dp, end = 16.dp, top = topPadding + 10.dp, bottom = 112.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Intro banner
        Card(
            shape = RoundedCornerShape(20.dp),
            border = cardBorder,
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
            ),
            elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Extension,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(24.dp),
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "页内插件 · 零跳转体验",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "无需安装额外 APK，不弹系统安装框。下载只读解析引擎后直接在轻舟原界面内无缝打开。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        statusNotice?.let { msg ->
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.secondaryContainer,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = msg,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(onClick = { statusNotice = null }, modifier = Modifier.size(24.dp)) {
                        Icon(Icons.Rounded.Close, contentDescription = "关闭提示", modifier = Modifier.size(16.dp))
                    }
                }
            }
        }

        plugins.forEach { item ->
            PluginCard(
                item = item,
                cardBorder = cardBorder,
                onDownload = { pluginManager.downloadAndInstallPlugin(item.spec.id) },
                onCancelDownload = { pluginManager.cancelDownload(item.spec.id) },
                onUninstall = {
                    pluginManager.uninstallPlugin(item.spec.id)
                    statusNotice = "已卸载「${item.spec.title}」"
                },
            )
        }

        // Offline local plugin import card
        QingzhouTonalButton(
            text = "导入本地插件包 (.dex.jar)",
            onClick = { localPicker.launch(arrayOf("*/*")) },
            leadingIcon = Icons.Rounded.FolderOpen,
            height = 46.dp,
            modifier = Modifier.fillMaxWidth(),
        )

        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.7f),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                text = "更多官方插件（EPUB 阅读器、Markdown 预览、代码高亮等）将陆续上架插件中心。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            )
        }
    }
}

@Composable
private fun PluginCard(
    item: PluginItemState,
    cardBorder: BorderStroke,
    onDownload: () -> Unit,
    onCancelDownload: () -> Unit,
    onUninstall: () -> Unit,
) {
    val accent = when (item.spec.id) {
        QingzhouPluginIds.OFFICE -> Color(0xFF8B5CF6)
        QingzhouPluginIds.ARCHIVE -> Color(0xFFF59E0B)
        else -> MaterialTheme.colorScheme.primary
    }
    val icon = when (item.spec.id) {
        QingzhouPluginIds.OFFICE -> Icons.Rounded.Description
        QingzhouPluginIds.ARCHIVE -> Icons.Rounded.FolderZip
        else -> Icons.Rounded.Extension
    }
    val badgeShape = RoundedCornerShape(14.dp)

    Card(
        shape = RoundedCornerShape(22.dp),
        border = cardBorder,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .background(
                            Brush.linearGradient(
                                listOf(accent.copy(alpha = 0.24f), accent.copy(alpha = 0.09f)),
                            ),
                            badgeShape,
                        )
                        .border(0.7.dp, accent.copy(alpha = 0.28f), badgeShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(24.dp))
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = item.spec.title,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                            maxLines = 1,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        if (item.isInstalled) {
                            Surface(
                                shape = CircleShape,
                                color = Color(0xFF10B981).copy(alpha = 0.14f),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                                ) {
                                    Icon(
                                        Icons.Rounded.CheckCircle,
                                        contentDescription = null,
                                        tint = Color(0xFF10B981),
                                        modifier = Modifier.size(12.dp),
                                    )
                                    Text(
                                        text = "已安装",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color(0xFF10B981),
                                        maxLines = 1,
                                        softWrap = false,
                                    )
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = item.spec.supportedFormats,
                        style = MaterialTheme.typography.labelSmall,
                        color = accent,
                    )
                }
            }

            Text(
                text = item.spec.subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            when (item.download.status) {
                PluginDownloadStatus.FETCHING_META -> {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        QingzhouSpinner(size = 16.dp, strokeWidth = 2.dp)
                        Text(
                            text = "正在获取插件下载地址…",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                PluginDownloadStatus.DOWNLOADING -> {
                    val pct = (item.download.progressFraction * 100f).toInt().coerceIn(0, 100)
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        QingzhouProgressBar(
                            progress = item.download.progressFraction,
                            height = 6.dp,
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "$pct% · ${item.download.activeRouteLabel}" +
                                    if (item.download.speedBytesPerSec > 0L) " · ${SmbPathUtils.formatSpeed(item.download.speedBytesPerSec)}" else "",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            QingzhouGhostButton(
                                text = "取消",
                                onClick = onCancelDownload,
                                height = 30.dp,
                                contentPadding = PaddingValues(horizontal = 10.dp),
                            )
                        }
                    }
                }
                PluginDownloadStatus.ERROR -> {
                    if (item.isInstalled) {
                        QingzhouDangerButton(
                            text = "立即卸载",
                            onClick = onUninstall,
                            leadingIcon = Icons.Rounded.DeleteOutline,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = item.download.errorMessage ?: "下载失败",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.error,
                            )
                            QingzhouPrimaryButton(
                                text = "重试在线安装",
                                onClick = onDownload,
                                leadingIcon = Icons.Rounded.Refresh,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }
                PluginDownloadStatus.IDLE -> {
                    if (item.isInstalled) {
                        QingzhouDangerButton(
                            text = "立即卸载",
                            onClick = onUninstall,
                            leadingIcon = Icons.Rounded.DeleteOutline,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    } else {
                        QingzhouPrimaryButton(
                            text = "在线安装（${item.spec.estimatedSizeLabel}）",
                            onClick = onDownload,
                            leadingIcon = Icons.Rounded.Download,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun PluginInstallPromptDialog(
    spec: PluginSpec,
    fileName: String,
    canEditAsText: Boolean = false,
    onOpenPluginCenter: () -> Unit,
    onOpenExternal: () -> Unit,
    onEditAsText: () -> Unit = {},
    onDismiss: () -> Unit,
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLowest,
            shadowElevation = 2.dp,
            modifier = Modifier
                .qingzhouDialogEnter()
                .padding(horizontal = 24.dp)
                .widthIn(max = 360.dp)
                .fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(modifier = Modifier.fillMaxWidth()) {
                    QingzhouIconButton(
                        onClick = onDismiss,
                        size = 32.dp,
                        modifier = Modifier.align(Alignment.TopEnd),
                    ) {
                        Icon(Icons.Rounded.Close, contentDescription = "关闭", modifier = Modifier.size(18.dp))
                    }
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                        modifier = Modifier
                            .align(Alignment.Center)
                            .size(54.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.Extension,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(28.dp),
                            )
                        }
                    }
                }

                Spacer(Modifier.height(12.dp))
                Text(
                    text = "需要「${spec.title}」插件",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "「$fileName」属于可扩展格式（${spec.supportedFormats}）。安装轻舟页内插件（${spec.estimatedSizeLabel}）即可直接在轻舟内预览，无需跳转其他应用。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )

                Spacer(Modifier.height(18.dp))

                QingzhouPrimaryButton(
                    text = "前往插件中心安装",
                    onClick = onOpenPluginCenter,
                    leadingIcon = Icons.Rounded.Extension,
                    modifier = Modifier.fillMaxWidth(),
                )

                Spacer(Modifier.height(8.dp))

                QingzhouTonalButton(
                    text = "用其他应用打开",
                    onClick = onOpenExternal,
                    leadingIcon = Icons.AutoMirrored.Rounded.OpenInNew,
                    modifier = Modifier.fillMaxWidth(),
                )

                if (canEditAsText) {
                    Spacer(Modifier.height(4.dp))
                    QingzhouGhostButton(
                        text = "以纯文本打开 / 编辑",
                        onClick = onEditAsText,
                        leadingIcon = Icons.Rounded.Edit,
                        contentColor = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        }
    }
}
