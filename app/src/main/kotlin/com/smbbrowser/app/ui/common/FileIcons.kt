package com.smbbrowser.app.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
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
import com.smbbrowser.app.ui.theme.AudioAccentDark
import com.smbbrowser.app.ui.theme.CodeAccent
import com.smbbrowser.app.ui.theme.DocumentAccent
import com.smbbrowser.app.ui.theme.DocumentAccentDark
import com.smbbrowser.app.ui.theme.FolderAccent
import com.smbbrowser.app.ui.theme.FolderAccentDark
import com.smbbrowser.app.ui.theme.ImageAccent
import com.smbbrowser.app.ui.theme.ImageAccentDark
import com.smbbrowser.app.ui.theme.LocalQingzhouGlass
import com.smbbrowser.app.ui.theme.OtherAccent
import com.smbbrowser.app.ui.theme.VideoAccent
import com.smbbrowser.app.ui.theme.VideoAccentDark

fun FileCategory.accentColor(isDark: Boolean = false): Color = when (this) {
    FileCategory.FOLDER -> if (isDark) FolderAccentDark else FolderAccent
    FileCategory.IMAGE -> if (isDark) ImageAccentDark else ImageAccent
    FileCategory.VIDEO -> if (isDark) VideoAccentDark else VideoAccent
    FileCategory.AUDIO -> if (isDark) AudioAccentDark else AudioAccent
    FileCategory.DOCUMENT -> if (isDark) DocumentAccentDark else DocumentAccent
    FileCategory.ARCHIVE -> if (isDark) Color(0xFFF2A466) else ArchiveAccent
    FileCategory.CODE -> if (isDark) Color(0xFF66D6DE) else CodeAccent
    FileCategory.APK -> if (isDark) Color(0xFF8BD882) else ApkAccent
    FileCategory.OTHER -> if (isDark) Color(0xFFA2B3C8) else OtherAccent
}

fun FileCategory.iconVector(): ImageVector = when (this) {
    FileCategory.FOLDER -> QingzhouIcons.Folder
    FileCategory.IMAGE -> QingzhouIcons.Image
    FileCategory.VIDEO -> QingzhouIcons.Video
    FileCategory.AUDIO -> QingzhouIcons.Audio
    FileCategory.DOCUMENT -> QingzhouIcons.Document
    FileCategory.ARCHIVE -> QingzhouIcons.Archive
    FileCategory.CODE -> QingzhouIcons.Code
    FileCategory.APK -> QingzhouIcons.Apk
    FileCategory.OTHER -> QingzhouIcons.File
}

private val BadgeDefaultShape = RoundedCornerShape(14.dp)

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
    val g = LocalQingzhouGlass.current
    val accent = category.accentColor(isDark = g.isDark)
    val shape = if (cornerRadius == 14.dp) BadgeDefaultShape else RoundedCornerShape(cornerRadius)
    val archiveTag = if (category == FileCategory.ARCHIVE) archiveFormatTag(fileName) else null
    val bgBrush = if (g.isDark) {
        Brush.linearGradient(
            colors = listOf(accent.copy(alpha = 0.16f), Color(0x4D0D1422)),
        )
    } else {
        Brush.linearGradient(
            colors = listOf(accent.copy(alpha = 0.14f), accent.copy(alpha = 0.05f)),
        )
    }
    Box(
        modifier = modifier
            .size(containerSize)
            .drawBehind {
                if (g.isDark) {
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(accent.copy(alpha = 0.22f), Color.Transparent),
                            center = Offset(size.width * 0.5f, size.height * 0.35f),
                            radius = size.maxDimension * 0.72f,
                        ),
                        radius = size.maxDimension * 0.72f,
                        center = Offset(size.width * 0.5f, size.height * 0.35f),
                    )
                }
            }
            .background(bgBrush, shape)
            .border(0.75.dp, accent.copy(alpha = if (g.isDark) 0.28f else 0.18f), shape),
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
                        .background(accent.copy(alpha = if (g.isDark) 0.85f else 0.92f), RoundedCornerShape(4.dp))
                        .padding(horizontal = if (isLarge) 5.dp else 3.5.dp, vertical = 0.5.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = archiveTag,
                        color = if (g.isDark) Color(0xFF0A111D) else Color.White,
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
