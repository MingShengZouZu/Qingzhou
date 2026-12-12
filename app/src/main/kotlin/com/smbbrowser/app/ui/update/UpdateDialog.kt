package com.smbbrowser.app.ui.update

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.InstallMobile
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.smbbrowser.app.BuildConfig
import com.smbbrowser.app.data.smb.SmbPathUtils
import com.smbbrowser.app.data.update.AppUpdateManager
import com.smbbrowser.app.data.update.InstallLaunchResult
import com.smbbrowser.app.data.update.UpdateStage
import com.smbbrowser.app.data.update.UpdateUiState
import com.smbbrowser.app.ui.common.QingzhouGhostButton
import com.smbbrowser.app.ui.common.QingzhouIconButton
import com.smbbrowser.app.ui.common.QingzhouPrimaryButton
import com.smbbrowser.app.ui.common.QingzhouProgressBar
import com.smbbrowser.app.ui.common.QingzhouSpinner
import com.smbbrowser.app.ui.common.QingzhouTonalButton
import com.smbbrowser.app.ui.common.qingzhouDialogEnter

@Composable
fun UpdateDialog(
    state: UpdateUiState,
    updateManager: AppUpdateManager,
) {
    if (!state.showDialog) return

    val context = LocalContext.current
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val primaryGlow = (if (isDark) Color(0xFF3B82F6) else Color(0xFF2563EB)).copy(alpha = if (isDark) 0.24f else 0.14f)
    val secondaryGlow = (if (isDark) Color(0xFF14B8A6) else Color(0xFF06B6D4)).copy(alpha = if (isDark) 0.18f else 0.11f)
    val shape = RoundedCornerShape(28.dp)

    val openInBrowser: () -> Unit = {
        val url = state.release?.htmlUrl ?: AppUpdateManager.GITHUB_RELEASES_PAGE
        runCatching {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }
    }

    Dialog(
        onDismissRequest = {
            if (state.stage != UpdateStage.DOWNLOADING) {
                updateManager.dismissDialogLater()
            }
        },
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnBackPress = state.stage != UpdateStage.DOWNLOADING,
            dismissOnClickOutside = state.stage != UpdateStage.DOWNLOADING,
        ),
    ) {
        Surface(
            shape = shape,
            color = MaterialTheme.colorScheme.surfaceContainerLowest,
            shadowElevation = 2.dp,
            modifier = Modifier
                .qingzhouDialogEnter()
                .padding(horizontal = 24.dp, vertical = 24.dp)
                .widthIn(max = 368.dp)
                .fillMaxWidth()
                .border(
                    width = 0.8.dp,
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = if (isDark) 0.45f else 0.6f),
                    shape = shape,
                ),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .drawBehind {
                        drawRect(
                            brush = Brush.radialGradient(
                                colors = listOf(primaryGlow, Color.Transparent),
                                center = Offset(size.width * 0.2f, size.height * 0.05f),
                                radius = size.width * 0.9f,
                            ),
                        )
                        drawRect(
                            brush = Brush.radialGradient(
                                colors = listOf(secondaryGlow, Color.Transparent),
                                center = Offset(size.width * 0.85f, size.height * 0.12f),
                                radius = size.width * 0.75f,
                            ),
                        )
                    }
                    .padding(horizontal = 20.dp, vertical = 18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                // Header row with close button
                Box(modifier = Modifier.fillMaxWidth()) {
                    if (state.stage != UpdateStage.DOWNLOADING) {
                        QingzhouIconButton(
                            onClick = { updateManager.dismissDialogLater() },
                            size = 32.dp,
                            modifier = Modifier.align(Alignment.TopEnd),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "关闭",
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }

                    val headerIcon = when (state.stage) {
                        UpdateStage.UP_TO_DATE -> Icons.Rounded.CheckCircle
                        UpdateStage.ERROR -> Icons.Rounded.ErrorOutline
                        UpdateStage.READY_TO_INSTALL -> Icons.Rounded.InstallMobile
                        else -> Icons.Rounded.SystemUpdate
                    }
                    val headerTint = when (state.stage) {
                        UpdateStage.UP_TO_DATE -> Color(0xFF10B981)
                        UpdateStage.ERROR -> MaterialTheme.colorScheme.error
                        else -> MaterialTheme.colorScheme.primary
                    }

                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = headerTint.copy(alpha = 0.14f),
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(top = 4.dp)
                            .size(54.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = headerIcon,
                                contentDescription = null,
                                tint = headerTint,
                                modifier = Modifier.size(28.dp),
                            )
                        }
                    }
                }

                Spacer(Modifier.height(12.dp))

                when (state.stage) {
                    UpdateStage.CHECKING -> {
                        Text(
                            text = "正在检查更新",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        )
                        Spacer(Modifier.height(14.dp))
                        QingzhouSpinner(size = 30.dp, strokeWidth = 2.8.dp)
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = "当前版本 v${BuildConfig.VERSION_NAME}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.height(6.dp))
                    }

                    UpdateStage.UP_TO_DATE -> {
                        Text(
                            text = "当前已是最新版本",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "轻舟 v${BuildConfig.VERSION_NAME} 已是最新正式版",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                        Spacer(Modifier.height(18.dp))
                        QingzhouPrimaryButton(
                            text = "知道了",
                            onClick = { updateManager.dismissDialogLater() },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }

                    UpdateStage.AVAILABLE -> {
                        val rel = state.release ?: return@Column
                        Text(
                            text = "发现新版本",
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        )
                        Spacer(Modifier.height(6.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                            ) {
                                Text(
                                    text = "v${BuildConfig.VERSION_NAME} → v${rel.versionName}",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
                                )
                            }
                            if (rel.apkSizeBytes > 0L) {
                                Text(
                                    text = SmbPathUtils.formatSize(rel.apkSizeBytes),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }

                        Spacer(Modifier.height(14.dp))

                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 180.dp),
                        ) {
                            Column(
                                modifier = Modifier
                                    .verticalScroll(rememberScrollState())
                                    .padding(14.dp),
                            ) {
                                Text(
                                    text = "更新内容",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.primary,
                                )
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = rel.releaseNotes,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        }

                        Spacer(Modifier.height(16.dp))

                        QingzhouPrimaryButton(
                            text = "立即更新",
                            onClick = { updateManager.startDownload() },
                            leadingIcon = Icons.Rounded.Download,
                            modifier = Modifier.fillMaxWidth(),
                        )

                        Spacer(Modifier.height(4.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            QingzhouGhostButton(
                                text = "忽略此版本",
                                onClick = { updateManager.ignoreCurrentRelease() },
                            )
                            QingzhouGhostButton(
                                text = "稍后再说",
                                onClick = { updateManager.dismissDialogLater() },
                                contentColor = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }

                    UpdateStage.DOWNLOADING -> {
                        val rel = state.release
                        val route = updateManager.downloadRoutes.getOrNull(state.activeRouteIndex)
                        val pct = (state.progressFraction * 100f).toInt().coerceIn(0, 100)

                        Text(
                            text = "正在下载 v${rel?.versionName.orEmpty()}",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        )
                        Spacer(Modifier.height(6.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            if (route != null) {
                                Surface(
                                    onClick = { updateManager.switchToNextRouteAndRetry() },
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.secondaryContainer,
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        Icon(
                                            Icons.Rounded.SwapHoriz,
                                            contentDescription = "切换线路",
                                            modifier = Modifier.size(13.dp),
                                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                        )
                                        Text(
                                            text = "${route.label} · 点此切换",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                                        )
                                    }
                                }
                            }
                        }

                        Spacer(Modifier.height(16.dp))

                        QingzhouProgressBar(
                            progress = if (state.totalBytes > 0L) state.progressFraction else null,
                            height = 7.dp,
                        )

                        Spacer(Modifier.height(10.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            val sizeLine = if (state.totalBytes > 0L) {
                                "${SmbPathUtils.formatSize(state.downloadedBytes)} / ${SmbPathUtils.formatSize(state.totalBytes)}"
                            } else {
                                SmbPathUtils.formatSize(state.downloadedBytes)
                            }
                            Text(
                                text = "$pct% · $sizeLine",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            if (state.speedBytesPerSec > 0L) {
                                Text(
                                    text = SmbPathUtils.formatSpeed(state.speedBytesPerSec),
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                        }

                        Spacer(Modifier.height(16.dp))

                        QingzhouTonalButton(
                            text = "取消下载",
                            onClick = { updateManager.cancelDownload() },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }

                    UpdateStage.READY_TO_INSTALL -> {
                        val rel = state.release
                        Text(
                            text = "安装包已就绪",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = if (state.needsInstallPermission) {
                                "系统需要授予「允许安装未知应用」权限，授权返回后再次点击即可无缝覆盖升级，数据完全保留。"
                            } else {
                                "轻舟 v${rel?.versionName.orEmpty()} 已下载并校验完成，点击立即覆盖安装（数据与设置完整保留）。"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                        Spacer(Modifier.height(18.dp))

                        if (state.needsInstallPermission) {
                            QingzhouPrimaryButton(
                                text = "前往授予安装权限",
                                onClick = {
                                    runCatching {
                                        context.startActivity(updateManager.buildInstallPermissionIntent(context))
                                    }
                                },
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Spacer(Modifier.height(8.dp))
                            QingzhouTonalButton(
                                text = "我已授权，立即安装",
                                onClick = { updateManager.launchInstall(context) },
                                modifier = Modifier.fillMaxWidth(),
                            )
                        } else {
                            QingzhouPrimaryButton(
                                text = "立即安装",
                                onClick = {
                                    val outcome = updateManager.launchInstall(context)
                                    if (outcome == InstallLaunchResult.LAUNCHED) {
                                        updateManager.dismissDialogLater()
                                    }
                                },
                                leadingIcon = Icons.Rounded.InstallMobile,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }

                    UpdateStage.ERROR -> {
                        Text(
                            text = "更新遇到问题",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = state.errorMessage ?: "请检查网络连接后重试",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                        Spacer(Modifier.height(18.dp))
                        QingzhouPrimaryButton(
                            text = if (state.release != null) "切换线路重试" else "重新检查",
                            onClick = {
                                if (state.release != null) {
                                    updateManager.switchToNextRouteAndRetry()
                                } else {
                                    updateManager.checkForUpdate(manual = true)
                                }
                            },
                            leadingIcon = Icons.Rounded.Refresh,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Spacer(Modifier.height(8.dp))
                        QingzhouTonalButton(
                            text = "前往浏览器下载",
                            onClick = openInBrowser,
                            leadingIcon = Icons.AutoMirrored.Rounded.OpenInNew,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }

                    UpdateStage.IDLE -> Unit
                }
            }
        }
    }
}
