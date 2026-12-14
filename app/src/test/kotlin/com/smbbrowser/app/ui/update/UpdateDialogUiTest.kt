package com.smbbrowser.app.ui.update

import android.app.Application
import android.content.Context
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.smbbrowser.app.data.storage.AppSettingsRepository
import com.smbbrowser.app.data.update.AppUpdateManager
import com.smbbrowser.app.data.update.ReleaseInfo
import com.smbbrowser.app.data.update.UpdateStage
import com.smbbrowser.app.data.update.UpdateUiState
import com.smbbrowser.app.ui.common.LocalReduceMotion
import com.smbbrowser.app.ui.theme.SmbBrowserTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class, qualifiers = "w412dp-h915dp-xxhdpi")
class UpdateDialogUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var context: Context
    private lateinit var settingsRepo: AppSettingsRepository
    private lateinit var updateManager: AppUpdateManager

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        context.getSharedPreferences("smb_browser_settings_v1", Context.MODE_PRIVATE).edit().clear().commit()
        settingsRepo = AppSettingsRepository(context)
        updateManager = AppUpdateManager(
            context = context,
            settingsRepository = settingsRepo,
            releaseApiUrls = emptyList(),
        )
    }

    @Test
    fun `up to date dialog renders current status and dismisses on confirm`() {
        composeRule.setContent {
            SmbBrowserTheme(darkTheme = false) {
                CompositionLocalProvider(LocalReduceMotion provides true) {
                    UpdateDialog(
                        state = UpdateUiState(
                            stage = UpdateStage.UP_TO_DATE,
                            showDialog = true,
                        ),
                        updateManager = updateManager,
                    )
                }
            }
        }

        composeRule.onNodeWithText("当前已是最新版本").assertIsDisplayed()
        composeRule.onNodeWithText("知道了").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        assertFalse(updateManager.state.value.showDialog)
    }

    @Test
    fun `available update dialog shows release notes and actions`() {
        val sampleRelease = ReleaseInfo(
            versionName = "2.1.0",
            tagName = "v2.1.0",
            releaseNotes = "新增离线稳定性增强与体验优化",
            apkUrl = "https://example.invalid/Qingzhou-v2.1.0.apk",
            apkName = "Qingzhou-v2.1.0.apk",
            apkSizeBytes = 6_200_000L,
            htmlUrl = "https://example.invalid/releases/v2.1.0",
        )
        composeRule.setContent {
            SmbBrowserTheme(darkTheme = true) {
                CompositionLocalProvider(LocalReduceMotion provides true) {
                    val live by updateManager.state.collectAsState()
                    val rendered = if (live.showDialog) live else UpdateUiState(
                        stage = UpdateStage.AVAILABLE,
                        release = sampleRelease,
                        showDialog = true,
                    )
                    UpdateDialog(
                        state = rendered,
                        updateManager = updateManager,
                    )
                }
            }
        }

        composeRule.onNodeWithText("发现新版本").assertIsDisplayed()
        composeRule.onNodeWithText("新增离线稳定性增强与体验优化").assertIsDisplayed()
        composeRule.onNodeWithText("立即更新").assertIsDisplayed()
        composeRule.onNodeWithText("忽略此版本").assertIsDisplayed()
        composeRule.onNodeWithText("稍后再说").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        assertFalse(updateManager.state.value.showDialog)
    }

    @Test
    fun `error state displays security tamper message clearly`() {
        val errorText = "安装包 SHA-256 完整性校验失败，请重新下载官方安装包"
        composeRule.setContent {
            SmbBrowserTheme(darkTheme = false) {
                CompositionLocalProvider(LocalReduceMotion provides true) {
                    UpdateDialog(
                        state = UpdateUiState(
                            stage = UpdateStage.ERROR,
                            showDialog = true,
                            errorMessage = errorText,
                        ),
                        updateManager = updateManager,
                    )
                }
            }
        }

        composeRule.onNodeWithText(errorText).assertIsDisplayed()
        assertEquals(UpdateStage.IDLE, updateManager.state.value.stage)
    }
}
