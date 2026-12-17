package com.smbbrowser.app.ui.browser

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.smbbrowser.app.data.smb.SmbPathUtils
import com.smbbrowser.app.ui.common.QingzhouIcons
import com.smbbrowser.app.ui.theme.LocalQingzhouGlass

@Composable
internal fun BreadcrumbBar(
    serverName: String,
    currentPath: String,
    shareName: String,
    onGoHome: () -> Unit,
    onGoDeviceRoot: () -> Unit,
    onNavigate: (String) -> Unit,
) {
    val g = LocalQingzhouGlass.current
    val segments = remember(currentPath, shareName) {
        SmbPathUtils.breadcrumbs(currentPath, rootLabel = shareName.ifBlank { "根目录" })
    }
    val scrollState = rememberScrollState()

    LaunchedEffect(segments.size, currentPath) {
        scrollState.scrollTo(scrollState.maxValue)
    }

    val idleBorder = BorderStroke(0.7.dp, g.rimStart.copy(alpha = if (g.isDark) 0.24f else 0.78f))
    val activeBg = if (g.isDark) g.primaryBtnTop else g.primaryBtnBottom
    val activeBorder = BorderStroke(0.85.dp, g.primaryBtnBorder)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(scrollState)
            .padding(horizontal = 16.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Surface(
            onClick = onGoHome,
            shape = CircleShape,
            color = g.pillTop,
            border = idleBorder,
        ) {
            Text(
                text = "Home",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
            )
        }
        Icon(
            imageVector = QingzhouIcons.ChevronRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.42f),
            modifier = Modifier.size(15.dp),
        )
        Surface(
            onClick = onGoDeviceRoot,
            shape = CircleShape,
            color = g.pillTop,
            border = idleBorder,
        ) {
            Text(
                text = serverName,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
            )
        }
        Icon(
            imageVector = QingzhouIcons.ChevronRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.42f),
            modifier = Modifier.size(15.dp),
        )

        segments.forEachIndexed { index, segment ->
            val isLast = index == segments.lastIndex
            Surface(
                onClick = { if (!isLast) onNavigate(segment.path) },
                shape = CircleShape,
                color = if (isLast) activeBg else g.pillTop,
                border = if (isLast) activeBorder else idleBorder,
            ) {
                Text(
                    text = segment.label,
                    style = MaterialTheme.typography.labelMedium,
                    color = if (isLast) g.primaryBtnContent else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
                )
            }
            if (!isLast) {
                Icon(
                    imageVector = QingzhouIcons.ChevronRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.42f),
                    modifier = Modifier.size(15.dp),
                )
            }
        }
    }
}
