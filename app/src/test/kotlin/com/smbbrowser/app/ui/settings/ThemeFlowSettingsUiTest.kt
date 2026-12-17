package com.smbbrowser.app.ui.settings

import android.app.Application
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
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
class ThemeFlowSettingsUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `diurnal theme flow panel updates schedule via presets and 30-minute steppers`() {
        var dayMin by mutableIntStateOf(6 * 60 + 30)
        var nightMin by mutableIntStateOf(18 * 60 + 30)

        composeRule.setContent {
            SmbBrowserTheme(darkTheme = false) {
                CompositionLocalProvider(LocalReduceMotion provides true) {
                    ThemeFlowSettingsPanel(
                        dayStartMinute = dayMin,
                        nightStartMinute = nightMin,
                        onScheduleChange = { d, n ->
                            dayMin = d
                            nightMin = n
                        },
                    )
                }
            }
        }

        composeRule.onNodeWithText("昼夜流转时段").assertIsDisplayed()
        composeRule.onNodeWithText("冬 · 踏雪寻梅").assertIsDisplayed()
        composeRule.onNodeWithText("06:30").assertIsDisplayed()
        composeRule.onNodeWithText("18:30").assertIsDisplayed()

        // Tap preset chip
        composeRule.onNodeWithText("早起模式 06:00/18:00").performClick()
        composeRule.waitForIdle()
        assertEquals(6 * 60, dayMin)
        assertEquals(18 * 60, nightMin)

        // Step day start forward +30m via first "+" button
        composeRule.onAllNodesWithText("+")[0].performClick()
        composeRule.waitForIdle()
        assertEquals(6 * 60 + 30, dayMin)
    }
}
