package com.smbbrowser.app.ui.preview

import android.content.res.Configuration
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import com.smbbrowser.app.data.model.SmbServer
import com.smbbrowser.app.data.storage.AppSettings
import com.smbbrowser.app.data.storage.ThemeMode
import com.smbbrowser.app.ui.onboarding.OnboardingScreen
import com.smbbrowser.app.ui.servers.ServersScreen
import com.smbbrowser.app.ui.settings.SettingsScreen
import com.smbbrowser.app.ui.theme.SmbBrowserTheme

private val sampleNow = System.currentTimeMillis()

private val sampleServers = listOf(
    SmbServer(
        id = "1",
        name = "客厅群晖 NAS",
        host = "192.168.1.20",
        port = 445,
        shareName = "",
        isGuest = false,
        username = "nasadmin",
        lastConnectedAt = sampleNow - 15 * 60_000L,
    ),
    SmbServer(
        id = "2",
        name = "书房 Windows 11",
        host = "192.168.1.108",
        port = 445,
        shareName = "Movies",
        isGuest = false,
        username = "user@outlook.com",
        lastConnectedAt = sampleNow - 400L * 24L * 3600L * 1000L,
    ),
    SmbServer(
        id = "3",
        name = "路由器共享盘",
        host = "192.168.1.1",
        port = 445,
        shareName = "Public",
        isGuest = true,
        lastConnectedAt = 0L,
    ),
)

@Preview(
    name = "首页-浅色",
    showSystemUi = true,
    uiMode = Configuration.UI_MODE_NIGHT_NO,
)
@Preview(
    name = "首页-深色",
    showSystemUi = true,
    uiMode = Configuration.UI_MODE_NIGHT_YES,
)
@Composable
fun ServersScreenPreview() {
    SmbBrowserTheme {
        ServersScreen(
            servers = sampleServers,
            activeTransferCount = 2,
            onOpenServer = {},
            onAddServer = {},
            onScanLan = {},
            onEditServer = {},
            onDeleteServer = {},
            onOpenTransfers = {},
        )
    }
}

@Preview(
    name = "初次启动引导-浅色",
    showSystemUi = true,
    uiMode = Configuration.UI_MODE_NIGHT_NO,
)
@Preview(
    name = "初次启动引导-深色",
    showSystemUi = true,
    uiMode = Configuration.UI_MODE_NIGHT_YES,
)
@Composable
fun OnboardingScreenPreview() {
    SmbBrowserTheme {
        OnboardingScreen(onFinish = {})
    }
}

@Preview(
    name = "外观与存储设置-浅色",
    showSystemUi = true,
    uiMode = Configuration.UI_MODE_NIGHT_NO,
)
@Preview(
    name = "外观与存储设置-深色",
    showSystemUi = true,
    uiMode = Configuration.UI_MODE_NIGHT_YES,
)
@Composable
fun SettingsScreenPreview() {
    SmbBrowserTheme {
        SettingsScreen(
            settings = AppSettings(
                customDownloadTreeUri = "content://com.android.externalstorage.documents/tree/primary%3ADownload%2FSMB",
                customDownloadLabel = "内部存储 / Download / SMB",
                themeMode = ThemeMode.SYSTEM,
                dynamicColor = false,
            ),
            onThemeModeChange = {},
            onDynamicColorChange = {},
            onPickDownloadDir = {},
            onResetDownloadDir = {},
            onCacheCleared = {},
            onReplayOnboarding = {},
            onBack = {},
        )
    }
}
