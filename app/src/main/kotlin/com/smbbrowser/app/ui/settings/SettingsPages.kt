package com.smbbrowser.app.ui.settings

import android.content.Context
import android.os.Build
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.smbbrowser.app.BuildConfig
import com.smbbrowser.app.R
import com.smbbrowser.app.data.media.PrewarmStatus
import com.smbbrowser.app.data.model.BrowserViewMode
import com.smbbrowser.app.data.smb.SmbPathUtils
import com.smbbrowser.app.data.storage.AppSettings
import com.smbbrowser.app.data.storage.MiniPlayerSide
import com.smbbrowser.app.data.storage.ThemeMode
import com.smbbrowser.app.ui.common.QingzhouChip
import com.smbbrowser.app.ui.common.QingzhouDangerButton
import com.smbbrowser.app.ui.common.QingzhouPrimaryButton
import com.smbbrowser.app.ui.common.QingzhouSwitch
import com.smbbrowser.app.ui.common.QingzhouTonalButton
import java.io.File

internal data class CacheStats(val fileCount: Int, val totalBytes: Long)

@Composable
internal fun AppearanceSettingsPage(
    settings: AppSettings,
    topPadding: Dp,
    scrollState: ScrollState,
    onThemeModeChange: (ThemeMode) -> Unit,
    onDynamicColorChange: (Boolean) -> Unit,
    onReduceMotionChange: (Boolean) -> Unit,
    onPlumSnowBackdropChange: (Boolean) -> Unit,
) {
    val cardBorder = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f))

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .padding(start = 16.dp, end = 16.dp, top = topPadding + 8.dp, bottom = 112.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Card(
            shape = RoundedCornerShape(20.dp),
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
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Text("深浅色模式", style = MaterialTheme.typography.titleMedium)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    ThemeMode.entries.forEach { mode ->
                        QingzhouChip(
                            selected = settings.themeMode == mode,
                            onClick = { onThemeModeChange(mode) },
                            label = mode.label,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }

                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Material You 动态取色", style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = "跟随系统壁纸配色",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        QingzhouSwitch(
                            checked = settings.dynamicColor,
                            onCheckedChange = onDynamicColorChange,
                        )
                    }
                }
            }
        }

        Card(
            shape = RoundedCornerShape(20.dp),
            border = cardBorder,
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
            ),
            elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column {
                SettingsToggleRow(
                    title = "踏雪寻梅动态背景",
                    subtitle = "对角水墨梅枝、景深飘雪与 3D 陀螺仪视差，随深浅主题自动切换",
                    checked = settings.plumSnowBackdrop,
                    onCheckedChange = onPlumSnowBackdropChange,
                )
                HorizontalDivider(
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
                    modifier = Modifier.padding(horizontal = 16.dp),
                )
                SettingsToggleRow(
                    title = "减弱动态效果",
                    subtitle = "关闭实时顶栏模糊、3D 视差飘雪、唱片旋转与弹性动效，适配低配机型并省电",
                    checked = settings.reduceMotion,
                    onCheckedChange = onReduceMotionChange,
                )
            }
        }
    }
}

@Composable
internal fun InteractionSettingsPage(
    settings: AppSettings,
    topPadding: Dp,
    scrollState: ScrollState,
    onHomeSearchExpandedChange: (Boolean) -> Unit,
    onFavoriteBackToHomeChange: (Boolean) -> Unit,
    onMiniPlayerDefaultSideChange: (MiniPlayerSide) -> Unit,
) {
    val cardBorder = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f))

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .padding(start = 16.dp, end = 16.dp, top = topPadding + 8.dp, bottom = 112.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Card(
            shape = RoundedCornerShape(20.dp),
            border = cardBorder,
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
            ),
            elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column {
                SettingsToggleRow(
                    title = "首页搜索框默认展开",
                    subtitle = "关闭后收缩为右上角搜索图标，点击单行展开",
                    checked = settings.homeSearchExpandedByDefault,
                    onCheckedChange = onHomeSearchExpandedChange,
                )
                HorizontalDivider(
                    modifier = Modifier.padding(horizontal = 18.dp),
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
                )
                SettingsToggleRow(
                    title = "常用目录返回直达首页",
                    subtitle = "从首页常用目录进入后，按返回直接回到首页",
                    checked = settings.favoriteBackToHome,
                    onCheckedChange = onFavoriteBackToHomeChange,
                )
            }
        }

        Card(
            shape = RoundedCornerShape(20.dp),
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
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text("悬浮音频条默认位置", style = MaterialTheme.typography.titleMedium)
                Text(
                    text = "空闲或侧滑时自动贴边收纳到靠近的一侧",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    MiniPlayerSide.entries.forEach { side ->
                        QingzhouChip(
                            selected = settings.miniPlayerDefaultSide == side,
                            onClick = { onMiniPlayerDefaultSideChange(side) },
                            label = side.label,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun BrowsingSettingsPage(
    settings: AppSettings,
    topPadding: Dp,
    scrollState: ScrollState,
    onShowHiddenFilesChange: (Boolean) -> Unit,
    onDefaultViewModeChange: (BrowserViewMode) -> Unit,
    onEnableThumbnailsChange: (Boolean) -> Unit,
    onBackgroundKeepAliveChange: (Boolean) -> Unit,
) {
    val cardBorder = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f))

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .padding(start = 16.dp, end = 16.dp, top = topPadding + 8.dp, bottom = 112.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Card(
            shape = RoundedCornerShape(20.dp),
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
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text("默认目录视图", style = MaterialTheme.typography.titleMedium)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    val modes = listOf(
                        BrowserViewMode.LIST to "列表视图",
                        BrowserViewMode.GRID to "网格视图",
                    )
                    modes.forEach { (mode, label) ->
                        QingzhouChip(
                            selected = settings.defaultViewMode == mode,
                            onClick = { onDefaultViewModeChange(mode) },
                            label = label,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }

        Card(
            shape = RoundedCornerShape(20.dp),
            border = cardBorder,
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
            ),
            elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column {
                SettingsToggleRow(
                    title = "显示隐藏文件",
                    subtitle = "包含 . 开头项与系统隐藏文件",
                    checked = settings.showHiddenFiles,
                    onCheckedChange = onShowHiddenFilesChange,
                )
                HorizontalDivider(
                    modifier = Modifier.padding(horizontal = 18.dp),
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
                )
                SettingsToggleRow(
                    title = "加载媒体缩略图",
                    subtitle = "自动生成图片、视频与封面预览",
                    checked = settings.enableThumbnails,
                    onCheckedChange = onEnableThumbnailsChange,
                )
                HorizontalDivider(
                    modifier = Modifier.padding(horizontal = 18.dp),
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
                )
                SettingsToggleRow(
                    title = "后台常驻保活",
                    subtitle = "防止后台传输与音频被系统回收",
                    checked = settings.backgroundKeepAlive,
                    onCheckedChange = onBackgroundKeepAliveChange,
                )
            }
        }
    }
}

@Composable
private fun SettingsToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(Modifier.width(12.dp))
        QingzhouSwitch(
            checked = checked,
            onCheckedChange = onCheckedChange,
        )
    }
}

@Composable
internal fun StorageSettingsPage(
    settings: AppSettings,
    topPadding: Dp,
    scrollState: ScrollState,
    cacheFileCount: Int,
    cacheBytes: Long,
    indexedMediaCount: Int,
    prewarmStatus: PrewarmStatus,
    onTriggerPrewarm: () -> Unit,
    onClearCache: () -> Unit,
    onPickDownloadDir: () -> Unit,
    onResetDownloadDir: () -> Unit,
) {
    val cardBorder = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f))

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .padding(start = 16.dp, end = 16.dp, top = topPadding + 8.dp, bottom = 112.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Prewarm media index & thumbnail shader-style cache card
        Card(
            shape = RoundedCornerShape(20.dp),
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
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.85f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary,
                        )
                    }
                    Spacer(Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("媒体索引与缩略图预热", style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = if (prewarmStatus.isRunning) {
                                "正在预热中 · 已扫描 ${prewarmStatus.scannedDirs} 个目录 · 预热 ${prewarmStatus.warmedThumbs} 张缩略图"
                            } else {
                                "已索引 $indexedMediaCount 个文件，让首页搜索与分类即刻可用"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                QingzhouTonalButton(
                    text = if (prewarmStatus.isRunning) "正在后台预热索引…" else "立即重新预热索引",
                    onClick = onTriggerPrewarm,
                    enabled = !prewarmStatus.isRunning,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }

        // Cache card
        Card(
            shape = RoundedCornerShape(20.dp),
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
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.8f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Storage,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    }
                    Spacer(Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("缩略图与预览缓存", style = MaterialTheme.typography.titleMedium)
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = SmbPathUtils.formatSize(cacheBytes),
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        text = "$cacheFileCount 个缓存文件",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                QingzhouDangerButton(
                    text = "一键清理缓存",
                    onClick = onClearCache,
                    enabled = cacheFileCount > 0,
                    leadingIcon = Icons.Rounded.CleaningServices,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }

        // Download directory card
        Card(
            shape = RoundedCornerShape(20.dp),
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
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.85f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.FolderOpen,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onTertiaryContainer,
                        )
                    }
                    Spacer(Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("下载保存目录", style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = settings.effectiveDownloadLabel,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    QingzhouPrimaryButton(
                        text = "选择自定义目录",
                        onClick = onPickDownloadDir,
                        modifier = Modifier.weight(1f),
                    )
                    if (settings.customDownloadTreeUri != null) {
                        QingzhouTonalButton(
                            text = "恢复默认",
                            onClick = onResetDownloadDir,
                            leadingIcon = Icons.Rounded.RestartAlt,
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun AboutSettingsPage(
    topPadding: Dp,
    scrollState: ScrollState,
    autoCheckUpdate: Boolean = true,
    availableUpdateVersion: String? = null,
    onAutoCheckUpdateChange: (Boolean) -> Unit = {},
    onCheckUpdate: () -> Unit = {},
    onReplayOnboarding: () -> Unit,
) {
    val cardBorder = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f))

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .padding(start = 16.dp, end = 16.dp, top = topPadding + 10.dp, bottom = 112.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Spacer(Modifier.height(8.dp))
        Image(
            painter = painterResource(id = R.drawable.ic_brand_logo),
            contentDescription = "轻舟图标",
            modifier = Modifier.size(76.dp),
        )
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = "轻舟",
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.SemiBold),
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "版本 ${BuildConfig.VERSION_NAME} · 局域网 SMB 文件与影音空间",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        Card(
            shape = RoundedCornerShape(20.dp),
            border = cardBorder,
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
            ),
            elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.Shield,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text("协议与安全说明", style = MaterialTheme.typography.titleSmall)
                }
                Text(
                    text = "支持 SMB 2.0.2 / 2.1 / 3.0 / 3.0.2 / 3.1.1 现代协议，兼容 Windows 10/11、macOS、Linux Samba 与主流 NAS；出于安全考虑不支持已淘汰的 SMB1 协议。登录凭据使用 Android Keystore AES-256-GCM 硬件级加密存储。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        Card(
            shape = RoundedCornerShape(20.dp),
            border = cardBorder,
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
            ),
            elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(onClick = onCheckUpdate)
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SystemUpdate,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(22.dp),
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text("检查更新", style = MaterialTheme.typography.titleSmall)
                            if (availableUpdateVersion != null) {
                                Box(
                                    modifier = Modifier
                                        .size(7.dp)
                                        .clip(CircleShape)
                                        .background(Color(0xFFEF4444)),
                                )
                            }
                        }
                        Text(
                            text = if (availableUpdateVersion != null) {
                                "发现新版本 v$availableUpdateVersion，点击查看"
                            } else {
                                "当前版本 v${BuildConfig.VERSION_NAME} · 支持国内镜像加速"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = if (availableUpdateVersion != null) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                        )
                    }
                    Icon(
                        imageVector = Icons.Rounded.ChevronRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                HorizontalDivider(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("启动时自动检查更新", style = MaterialTheme.typography.titleSmall)
                        Text(
                            text = "每 24 小时后台静默检测一次新版本",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    QingzhouSwitch(
                        checked = autoCheckUpdate,
                        onCheckedChange = onAutoCheckUpdateChange,
                    )
                }
            }
        }

        Surface(
            onClick = onReplayOnboarding,
            shape = RoundedCornerShape(16.dp),
            border = cardBorder,
            color = MaterialTheme.colorScheme.surfaceContainerLowest,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("重新查看欢迎引导", style = MaterialTheme.typography.titleSmall)
                Icon(
                    imageVector = Icons.Rounded.ChevronRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

private fun cacheDirs(context: Context): List<File> = listOf(
    File(context.cacheDir, "preview"),
    File(context.cacheDir, "thumbnails"),
)

internal fun computeAppCacheStats(context: Context): CacheStats {
    var count = 0
    var bytes = 0L
    for (dir in cacheDirs(context)) {
        if (!dir.exists()) continue
        dir.walkTopDown().forEach { f ->
            if (f.isFile) {
                count++
                bytes += f.length()
            }
        }
    }
    return CacheStats(count, bytes)
}

internal fun clearAppCache(context: Context): Long {
    var freed = 0L
    for (dir in cacheDirs(context)) {
        if (!dir.exists()) continue
        dir.walkBottomUp().forEach { f ->
            if (f != dir) {
                if (f.isFile) freed += f.length()
                f.delete()
            }
        }
    }
    return freed
}
