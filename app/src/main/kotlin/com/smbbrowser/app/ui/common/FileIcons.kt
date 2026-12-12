package com.smbbrowser.app.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.InsertDriveFile
import androidx.compose.material.icons.rounded.Android
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FolderZip
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.smbbrowser.app.data.model.FileCategory
import com.smbbrowser.app.ui.theme.ApkAccent
import com.smbbrowser.app.ui.theme.ArchiveAccent
import com.smbbrowser.app.ui.theme.AudioAccent
import com.smbbrowser.app.ui.theme.CodeAccent
import com.smbbrowser.app.ui.theme.DocumentAccent
import com.smbbrowser.app.ui.theme.FolderAccent
import com.smbbrowser.app.ui.theme.ImageAccent
import com.smbbrowser.app.ui.theme.OtherAccent
import com.smbbrowser.app.ui.theme.VideoAccent

fun FileCategory.accentColor(): Color = when (this) {
    FileCategory.FOLDER -> FolderAccent
    FileCategory.IMAGE -> ImageAccent
    FileCategory.VIDEO -> VideoAccent
    FileCategory.AUDIO -> AudioAccent
    FileCategory.DOCUMENT -> DocumentAccent
    FileCategory.ARCHIVE -> ArchiveAccent
    FileCategory.CODE -> CodeAccent
    FileCategory.APK -> ApkAccent
    FileCategory.OTHER -> OtherAccent
}

fun FileCategory.iconVector(): ImageVector = when (this) {
    FileCategory.FOLDER -> Icons.Rounded.Folder
    FileCategory.IMAGE -> Icons.Rounded.Image
    FileCategory.VIDEO -> Icons.Rounded.Movie
    FileCategory.AUDIO -> Icons.Rounded.AudioFile
    FileCategory.DOCUMENT -> Icons.Rounded.Description
    FileCategory.ARCHIVE -> Icons.Rounded.FolderZip
    FileCategory.CODE -> Icons.Rounded.Code
    FileCategory.APK -> Icons.Rounded.Android
    FileCategory.OTHER -> Icons.AutoMirrored.Rounded.InsertDriveFile
}

private val BadgeDefaultShape = RoundedCornerShape(14.dp)

private fun FileCategory.accentBrush(): Brush {
    val c = accentColor()
    return Brush.linearGradient(
        colors = listOf(c.copy(alpha = 0.24f), c.copy(alpha = 0.09f)),
    )
}

private fun archiveFormatTag(fileName: String): String? {
    if (fileName.isBlank()) return null
    val lower = fileName.lowercase()
    return when {
        lower.endsWith(".tar.gz") || lower.endsWith(".tgz") -> "TGZ"
        lower.endsWith(".tar.bz2") || lower.endsWith(".tbz2") -> "TBZ2"
        lower.endsWith(".tar.xz") || lower.endsWith(".txz") -> "TXZ"
        lower.endsWith(".7z") -> "7Z"
        lower.endsWith(".zip") -> "ZIP"
        lower.endsWith(".rar") -> "RAR"
        lower.endsWith(".tar") -> "TAR"
        lower.endsWith(".gz") -> "GZ"
        lower.endsWith(".bz2") -> "BZ2"
        lower.endsWith(".xz") -> "XZ"
        else -> {
            val ext = lower.substringAfterLast('.', "")
            if (ext.isNotEmpty() && ext != lower) ext.uppercase().take(4) else null
        }
    }
}

@Composable
fun FileCategoryBadge(
    category: FileCategory,
    modifier: Modifier = Modifier,
    fileName: String = "",
    containerSize: Dp = 44.dp,
    iconSize: Dp = 24.dp,
    cornerRadius: Dp = 14.dp,
) {
    val accent = category.accentColor()
    val shape = if (cornerRadius == 14.dp) BadgeDefaultShape else RoundedCornerShape(cornerRadius)
    val archiveTag = if (category == FileCategory.ARCHIVE) archiveFormatTag(fileName) else null
    Box(
        modifier = modifier
            .size(containerSize)
            .background(category.accentBrush(), shape)
            .border(0.6.dp, accent.copy(alpha = 0.22f), shape),
        contentAlignment = Alignment.Center,
    ) {
        if (archiveTag != null) {
            val isLarge = containerSize >= 50.dp
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Icon(
                    imageVector = category.iconVector(),
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(if (isLarge) iconSize * 0.78f else iconSize * 0.72f),
                )
                Box(
                    modifier = Modifier
                        .padding(top = 1.dp)
                        .background(accent, RoundedCornerShape(4.dp))
                        .padding(horizontal = if (isLarge) 5.dp else 3.5.dp, vertical = 0.5.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = archiveTag,
                        color = Color.White,
                        fontSize = if (isLarge) 9.sp else 7.5.sp,
                        lineHeight = if (isLarge) 10.sp else 8.5.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Clip,
                    )
                }
            }
        } else {
            Icon(
                imageVector = category.iconVector(),
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(iconSize),
            )
        }
    }
}
