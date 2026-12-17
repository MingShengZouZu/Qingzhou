package com.smbbrowser.app.ui.onboarding

import android.app.Application
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.smbbrowser.app.ui.common.LocalReduceMotion
import com.smbbrowser.app.ui.theme.SmbBrowserTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class, qualifiers = "w412dp-h915dp-xxhdpi")
class OnboardingScreenUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `onboarding steps through all 4 slides with back navigation and finishes cleanly`() {
        var finishCount = 0
        composeRule.setContent {
            SmbBrowserTheme(darkTheme = false) {
                CompositionLocalProvider(LocalReduceMotion provides true) {
                    OnboardingScreen(onFinish = { finishCount++ })
                }
            }
        }

        // Page 1: Brand cover
        composeRule.onNodeWithText("1 / 4").assertIsDisplayed()
        composeRule.onNodeWithText("轻舟").assertIsDisplayed()
        composeRule.onNodeWithText("跳过").assertIsDisplayed()

        // Advance to Page 2: SMB2-SMB3.1.1
        composeRule.onNodeWithText("下一步").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("2 / 4").assertIsDisplayed()
        composeRule.onNodeWithText("SMB2-SMB3.1.1").assertIsDisplayed()
        composeRule.onNodeWithText("上一步").assertIsDisplayed()

        // Navigate back to Page 1 cleanly without jumping
        composeRule.onNodeWithText("上一步").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("1 / 4").assertIsDisplayed()

        // Step forward to final page (4 / 4)
        repeat(3) {
            composeRule.onNodeWithText("下一步").performClick()
            composeRule.waitForIdle()
        }
        composeRule.onNodeWithText("4 / 4").assertIsDisplayed()
        composeRule.onNodeWithText("开启轻舟之旅").assertIsDisplayed().performClick()
        composeRule.waitForIdle()

        assertEquals(1, finishCount)
    }

    @Test
    fun `skip button on first page finishes onboarding immediately`() {
        var finishCount = 0
        composeRule.setContent {
            SmbBrowserTheme(darkTheme = true) {
                CompositionLocalProvider(LocalReduceMotion provides true) {
                    OnboardingScreen(onFinish = { finishCount++ })
                }
            }
        }

        composeRule.onNodeWithText("跳过").performClick()
        composeRule.waitForIdle()
        assertEquals(1, finishCount)
    }

    @Test
    fun `first-run onboarding with zero servers offers direct LAN scan setup CTA on final slide`() {
        var finishCount = 0
        var scanCount = 0
        composeRule.setContent {
            SmbBrowserTheme(darkTheme = false) {
                CompositionLocalProvider(LocalReduceMotion provides true) {
                    OnboardingScreen(
                        onFinish = { finishCount++ },
                        promptDeviceSetup = true,
                        onStartLanScan = { scanCount++ },
                    )
                }
            }
        }

        repeat(3) {
            composeRule.onNodeWithText("下一步").performClick()
            composeRule.waitForIdle()
        }
        composeRule.onNodeWithText("稍后配置").assertIsDisplayed()
        composeRule.onNodeWithText("扫描局域网设备").assertIsDisplayed().performClick()
        composeRule.waitForIdle()

        assertEquals(0, finishCount)
        assertEquals(1, scanCount)
    }
}
