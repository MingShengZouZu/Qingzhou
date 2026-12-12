package com.smbbrowser.app.ui.browser

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.DriveFileMove
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.DriveFileRenameOutline
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.smbbrowser.app.data.model.SmbFileItem
import com.smbbrowser.app.data.smb.SmbPathUtils
import com.smbbrowser.app.ui.common.FileCategoryBadge
import com.smbbrowser.app.ui.common.QingzhouDialog
import com.smbbrowser.app.ui.common.QingzhouGhostButton
import com.smbbrowser.app.ui.common.QingzhouPrimaryButton
import com.smbbrowser.app.ui.common.QingzhouTextField

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun FileActionSheet(
    item: SmbFileItem,
    onDismiss: () -> Unit,
    onOpen: () -> Unit,
    onDownload: () -> Unit,
    onCopy: () -> Unit = {},
    onMove: () -> Unit = {},
    onRename: () -> Unit,
    onDelete: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 8.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                FileCategoryBadge(
                    category = item.category,
                    fileName = item.name,
                    containerSize = 48.dp,
                    iconSize = 26.dp,
                )
                Spacer(Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.name,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    val subtitle = buildString {
                        append(if (item.isDirectory) "文件夹" else SmbPathUtils.formatSize(item.size))
                        val ts = SmbPathUtils.formatTimestamp(item.lastModifiedMillis)
                        if (ts.isNotEmpty()) append(" · $ts")
                    }
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Spacer(Modifier.height(16.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Spacer(Modifier.height(8.dp))

            if (!item.isDirectory) {
                ActionSheetRow(
                    icon = Icons.Rounded.Download,
                    label = "下载",
                    onClick = onDownload,
                )
                ActionSheetRow(
                    icon = Icons.AutoMirrored.Rounded.OpenInNew,
                    label = "使用其他应用打开",
                    onClick = onOpen,
                )
            } else {
                ActionSheetRow(
                    icon = Icons.AutoMirrored.Rounded.OpenInNew,
                    label = "打开文件夹",
                    onClick = onOpen,
                )
            }
            ActionSheetRow(
                icon = Icons.Rounded.ContentCopy,
                label = "复制",
                onClick = onCopy,
            )
            ActionSheetRow(
                icon = Icons.AutoMirrored.Rounded.DriveFileMove,
                label = "移动",
                onClick = onMove,
            )
            ActionSheetRow(
                icon = Icons.Rounded.DriveFileRenameOutline,
                label = "重命名",
                onClick = onRename,
            )
            ActionSheetRow(
                icon = Icons.Rounded.DeleteOutline,
                label = "删除",
                isDestructive = true,
                onClick = onDelete,
            )
            Spacer(Modifier.height(12.dp))
        }
    }
}

@Composable
private fun ActionSheetRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    isDestructive: Boolean = false,
    onClick: () -> Unit,
) {
    val tint = if (isDestructive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(imageVector = icon, contentDescription = null, tint = tint)
            Spacer(Modifier.width(16.dp))
            Text(text = label, style = MaterialTheme.typography.bodyLarge, color = tint)
        }
    }
}

@Composable
internal fun TextInputDialog(
    title: String,
    label: String,
    initialValue: String,
    confirmLabel: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    var text by remember { mutableStateOf(initialValue) }
    val error = remember(text) {
        if (text.isEmpty()) null else SmbPathUtils.validateEntryName(text)
    }

    QingzhouDialog(
        onDismissRequest = onDismiss,
        title = title,
        actions = {
            QingzhouGhostButton(
                text = "取消",
                onClick = onDismiss,
            )
            QingzhouPrimaryButton(
                text = confirmLabel,
                onClick = { onConfirm(text.trim()) },
                enabled = text.isNotBlank() && error == null,
            )
        },
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            QingzhouTextField(
                value = text,
                onValueChange = { text = it },
                label = label,
                modifier = Modifier.fillMaxWidth(),
            )
            error?.let {
                Text(
                    text = it,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }
        }
    }
}
