package com.smbbrowser.app.ui.home

import android.app.Application
import android.content.Context
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.test.core.app.ApplicationProvider
import com.smbbrowser.app.HomeTab
import com.smbbrowser.app.data.media.ThumbnailLoader
import com.smbbrowser.app.data.smb.SmbClientManager
import com.smbbrowser.app.data.storage.RecentFileRecord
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
class HomeDockAndCategorySheetUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `floating dock switches between Home, Devices, and Settings tabs`() {
        var activeTab by mutableStateOf(HomeTab.HOME)
        val clickedTabs = mutableListOf<HomeTab>()

        composeRule.setContent {
            SmbBrowserTheme(darkTheme = false) {
                CompositionLocalProvider(LocalReduceMotion provides true) {
                    QingzhouFloatingDock(
                        activeTab = activeTab,
                        onSelectTab = { tab ->
                            clickedTabs.add(tab)
                            activeTab = tab
                        },
                    )
                }
            }
        }

        composeRule.onNodeWithText("设备").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("设置").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("首页").assertIsDisplayed().performClick()
        composeRule.waitForIdle()

        assertEquals(listOf(HomeTab.DEVICES, HomeTab.SETTINGS, HomeTab.HOME), clickedTabs)
        assertEquals(HomeTab.HOME, activeTab)
    }

    @Test
    fun `category media sheet filters records by fine-grained file extension chips`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val thumbLoader = ThumbnailLoader(context, SmbClientManager())
        val records = listOf(
            sampleDoc("d1", "Architecture.pdf"),
            sampleDoc("d2", "Roadmap.docx"),
            sampleDoc("d3", "Notes.md"),
        )
        var opened: RecentFileRecord? = null

        composeRule.setContent {
            SmbBrowserTheme(darkTheme = false) {
                CompositionLocalProvider(LocalReduceMotion provides true) {
                    CategoryMediaSheet(
                        type = QuickMediaType.DOCUMENTS,
                        records = records,
                        serverMap = emptyMap(),
                        thumbnailLoader = thumbLoader,
                        enableThumbnails = false,
                        initialScroll = 0 to 0,
                        onScrollChange = { _, _ -> },
                        onOpenRecord = { opened = it },
                        onLocateRecord = {},
                        onGoToDevices = {},
                        onDismiss = {},
                    )
                }
            }
        }

        // All 3 documents visible initially
        composeRule.onNodeWithText("Architecture.pdf").assertIsDisplayed()
        composeRule.onNodeWithText("Roadmap.docx").assertIsDisplayed()
        composeRule.onNodeWithText("Notes.md").assertIsDisplayed()

        // Filter by PDF chip
        composeRule.onNodeWithTag("category_filter_PDF").assertIsDisplayed().performSemanticsAction(SemanticsActions.OnClick)
        composeRule.waitForIdle()
        composeRule.onNodeWithText("筛选 1 / 3 项", substring = true).assertIsDisplayed()
        composeRule.onNodeWithText("Architecture.pdf").assertIsDisplayed()
        composeRule.onNodeWithText("Roadmap.docx").assertDoesNotExist()

        // Click filtered item -> triggers onOpenRecord
        composeRule.onNodeWithText("Architecture.pdf").performSemanticsAction(SemanticsActions.OnClick)
        composeRule.waitForIdle()
        assertEquals("d1", opened?.id)

        // Reset to All
        composeRule.onNodeWithTag("category_filter_ALL").performSemanticsAction(SemanticsActions.OnClick)
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Notes.md").assertIsDisplayed()
    }

    private fun sampleDoc(id: String, name: String): RecentFileRecord = RecentFileRecord(
        id = id,
        serverId = "srv-1",
        serverName = "HomeNAS",
        shareName = "Docs",
        path = "work/$name",
        name = name,
        size = 2048L,
        lastModifiedMillis = 1_700_000_000_000L,
        visitedAt = 1_700_000_000_000L,
    )
}
