package com.smbbrowser.app.ui.transfers

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.smbbrowser.app.data.model.TransferDirection
import com.smbbrowser.app.data.model.TransferStatus
import com.smbbrowser.app.data.model.TransferTask
import com.smbbrowser.app.ui.common.QingzhouGhostButton
import com.smbbrowser.app.ui.common.QingzhouIconButton
import com.smbbrowser.app.ui.common.QingzhouProgressBar
import com.smbbrowser.app.data.smb.SmbPathUtils

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TransfersSheet(
    tasks: List<TransferTask>,
    onCancelTask: (String) -> Unit,
    onClearFinished: () -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val visibleTasks = remember(tasks) { tasks.filter { !it.isTransientPreview || it.isActive } }
    val activeTasks = remember(visibleTasks) { visibleTasks.filter { it.isActive } }
    val historyTasks = remember(visibleTasks) { visibleTasks.filter { !it.isActive } }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text(
                        text = "传输面板",
                        style = MaterialTheme.typography.titleLarge,
                    )
                    if (activeTasks.isNotEmpty()) {
                        val totalSpeed = activeTasks.sumOf { it.speedBytesPerSec }
                        val speedHint = if (totalSpeed > 0L) {
                            "进行中 ${activeTasks.size} 项 · ${SmbPathUtils.formatSpeed(totalSpeed)}"
                        } else {
                            "进行中 ${activeTasks.size} 项"
                        }
                        Text(
                            text = speedHint,
                            style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
                if (historyTasks.isNotEmpty()) {
                    QingzhouGhostButton(
                        text = "清空历史",
                        onClick = onClearFinished,
                        contentColor = MaterialTheme.colorScheme.primary,
                        height = 36.dp,
                    )
                }
            }

            if (visibleTasks.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 48.dp, horizontal = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SwapVert,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                        modifier = Modifier.size(44.dp),
                    )
                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = "暂无传输记录",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 480.dp),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    if (activeTasks.isNotEmpty()) {
                        item(key = "section_active") {
                            SectionLabel("正在传输 (${activeTasks.size})")
                        }
                        items(activeTasks, key = { it.id }) { task ->
                            TransferTaskCard(
                                task = task,
                                onCancel = { onCancelTask(task.id) },
                            )
                        }
                    }
                    if (historyTasks.isNotEmpty()) {
                        item(key = "section_history") {
                            SectionLabel("历史记录 (${historyTasks.size})")
                        }
                        items(historyTasks, key = { it.id }) { task ->
                            TransferTaskCard(
                                task = task,
                                onCancel = { onCancelTask(task.id) },
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
        }
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = 4.dp, top = 4.dp, bottom = 2.dp),
    )
}

@Composable
private fun TransferTaskCard(
    task: TransferTask,
    onCancel: () -> Unit,
) {
    val isUpload = task.direction == TransferDirection.UPLOAD

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(0.6.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(
                            if (isUpload) {
                                MaterialTheme.colorScheme.tertiaryContainer
                            } else {
                                MaterialTheme.colorScheme.primaryContainer
                            },
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = if (isUpload) Icons.Rounded.ArrowUpward else Icons.Rounded.ArrowDownward,
                        contentDescription = null,
                        tint = if (isUpload) {
                            MaterialTheme.colorScheme.onTertiaryContainer
                        } else {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        },
                        modifier = Modifier.size(20.dp),
                    )
                }

                Spacer(Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = task.fileName,
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "${if (isUpload) "上传至" else "下载至"} ${task.destinationLabel}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                when (task.status) {
                    TransferStatus.QUEUED, TransferStatus.RUNNING -> {
                        QingzhouIconButton(onClick = onCancel, size = 32.dp) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "取消",
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                    TransferStatus.COMPLETED -> {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = "已完成",
                            tint = MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                    TransferStatus.FAILED -> {
                        Icon(
                            imageVector = Icons.Rounded.ErrorOutline,
                            contentDescription = "失败",
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                    TransferStatus.CANCELLED -> {
                        Text(
                            text = "已取消",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            if (task.status == TransferStatus.RUNNING || task.status == TransferStatus.QUEUED) {
                QingzhouProgressBar(
                    progress = if (task.totalBytes > 0L) task.progress else null,
                    height = 6.dp,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val leftText = when (task.status) {
                    TransferStatus.QUEUED -> "等待中..."
                    TransferStatus.RUNNING -> {
                        val done = SmbPathUtils.formatSize(task.bytesTransferred)
                        val progressPart = if (task.totalBytes > 0L) {
                            "$done / ${SmbPathUtils.formatSize(task.totalBytes)}"
                        } else {
                            done
                        }
                        val etaPart = task.etaSeconds?.let { " · 剩 ${formatEta(it)}" }.orEmpty()
                        progressPart + etaPart
                    }
                    TransferStatus.COMPLETED -> {
                        val sizePart = SmbPathUtils.formatSize(task.bytesTransferred)
                        val avgPart = if (task.averageSpeedBytesPerSec > 0L) {
                            " · 均速 ${SmbPathUtils.formatSpeed(task.averageSpeedBytesPerSec)}"
                        } else {
                            ""
                        }
                        "$sizePart$avgPart"
                    }
                    TransferStatus.FAILED -> task.errorMessage ?: "传输失败"
                    TransferStatus.CANCELLED -> "已取消"
                }
                Text(
                    text = leftText,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (task.status == TransferStatus.FAILED) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(8.dp))
                when (task.status) {
                    TransferStatus.RUNNING -> {
                        val pct = if (task.totalBytes > 0L) "${(task.progress * 100).toInt()}% · " else ""
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                        ) {
                            Text(
                                text = "$pct${SmbPathUtils.formatSpeed(task.speedBytesPerSec)}",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                            )
                        }
                    }
                    TransferStatus.COMPLETED, TransferStatus.FAILED, TransferStatus.CANCELLED -> {
                        val ts = if (task.completedAt > 0L) task.completedAt else task.createdAt
                        Text(
                            text = SmbPathUtils.formatRecentTimestamp(ts),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                        )
                    }
                    TransferStatus.QUEUED -> Unit
                }
            }
        }
    }
}

private fun formatEta(seconds: Long): String = when {
    seconds < 60L -> "${seconds.coerceAtLeast(1L)}秒"
    seconds < 3600L -> "${seconds / 60}分${seconds % 60}秒"
    else -> "${seconds / 3600}时${(seconds % 3600) / 60}分"
}
