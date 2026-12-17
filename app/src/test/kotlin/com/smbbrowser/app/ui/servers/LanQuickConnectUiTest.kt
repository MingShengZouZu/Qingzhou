package com.smbbrowser.app.ui.servers

import android.app.Application
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import com.smbbrowser.app.data.model.SmbServer
import com.smbbrowser.app.data.smb.DiscoveredHost
import com.smbbrowser.app.ui.common.LocalReduceMotion
import com.smbbrowser.app.ui.theme.SmbBrowserTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class, qualifiers = "w412dp-h915dp-xxhdpi")
class LanQuickConnectUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val sampleHost = DiscoveredHost(ip = "192.168.1.88", hostName = "Office-PC", port = 445)

    @Test
    fun `when guest probe is rejected guide highlights credential tips and verifies account login`() {
        var savedServer: SmbServer? = null
        var openedImmediately = false

        composeRule.setContent {
            SmbBrowserTheme(darkTheme = false) {
                CompositionLocalProvider(LocalReduceMotion provides true) {
                    LanQuickConnectContent(
                        host = sampleHost,
                        existingServer = null,
                        onBack = {},
                        onTestConnection = { candidate ->
                            if (candidate.isGuest) {
                                Result.failure(IllegalStateException("Guest disabled"))
                            } else {
                                Result.success("连接成功（SMB_3_1_1）")
                            }
                        },
                        onSaveAndConnect = { server, openNow ->
                            savedServer = server
                            openedImmediately = openNow
                        },
                    )
                }
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithText("连接 Office-PC").assertIsDisplayed()
        composeRule.onNodeWithText("需要账号密码").assertIsDisplayed()
        composeRule.onNodeWithText("登录凭据核对").assertIsDisplayed()
        composeRule.onNodeWithText("非开机 PIN", substring = true).assertIsDisplayed()

        composeRule.onAllNodes(hasSetTextAction())[0].performTextInput("alice@outlook.com")
        composeRule.onNodeWithText("验证并进入").performClick()
        composeRule.waitForIdle()

        assertEquals("alice@outlook.com", savedServer?.username)
        assertFalse(savedServer?.isGuest ?: true)
        assertTrue(openedImmediately)
    }

    @Test
    fun `when guest probe succeeds guide auto-selects guest mode for one-tap entry`() {
        var savedServer: SmbServer? = null
        var openedImmediately = false

        composeRule.setContent {
            SmbBrowserTheme(darkTheme = true) {
                CompositionLocalProvider(LocalReduceMotion provides true) {
                    LanQuickConnectContent(
                        host = sampleHost,
                        existingServer = null,
                        onBack = {},
                        onTestConnection = { Result.success("连接成功（SMB_3_1_1，发现 2 个共享目录）") },
                        onSaveAndConnect = { server, openNow ->
                            savedServer = server
                            openedImmediately = openNow
                        },
                    )
                }
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithText("支持访客免密").assertIsDisplayed()
        composeRule.onNodeWithText("保存并进入").assertIsDisplayed().performClick()
        composeRule.waitForIdle()

        assertEquals("192.168.1.88", savedServer?.host)
        assertTrue(savedServer?.isGuest == true)
        assertTrue(openedImmediately)
    }
}
