package com.smbbrowser.app.ui.common

import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class QingzhouIconsTest {

    @Test
    fun `all core QingzhouIcons build valid 24dp vector graphics`() {
        val icons = listOf(
            QingzhouIcons.Home, QingzhouIcons.HomeActive,
            QingzhouIcons.Server, QingzhouIcons.ServerActive,
            QingzhouIcons.Settings, QingzhouIcons.SettingsActive,
            QingzhouIcons.Folder, QingzhouIcons.FolderOpen,
            QingzhouIcons.FolderShared, QingzhouIcons.FolderSpecial,
            QingzhouIcons.FolderOff, QingzhouIcons.NewFolder,
            QingzhouIcons.Image, QingzhouIcons.Video, QingzhouIcons.Audio,
            QingzhouIcons.Document, QingzhouIcons.File,
            QingzhouIcons.Archive, QingzhouIcons.Unarchive,
            QingzhouIcons.Code, QingzhouIcons.Apk,
            QingzhouIcons.Storage, QingzhouIcons.Computer,
            QingzhouIcons.Lan, QingzhouIcons.Radar, QingzhouIcons.Extension,
            QingzhouIcons.Search, QingzhouIcons.Add, QingzhouIcons.Close,
            QingzhouIcons.Check, QingzhouIcons.CheckCircle,
            QingzhouIcons.ErrorOutline, QingzhouIcons.Info,
            QingzhouIcons.ArrowBack, QingzhouIcons.ArrowForward,
            QingzhouIcons.ChevronRight, QingzhouIcons.ChevronLeft, QingzhouIcons.ChevronDown,
            QingzhouIcons.ArrowUp, QingzhouIcons.ArrowDown,
            QingzhouIcons.MoreVert, QingzhouIcons.Refresh, QingzhouIcons.RestartAlt,
            QingzhouIcons.Download, QingzhouIcons.UploadFile,
            QingzhouIcons.SwapVert, QingzhouIcons.SwapHoriz, QingzhouIcons.OpenInNew,
            QingzhouIcons.GridView, QingzhouIcons.ViewList, QingzhouIcons.Sort,
            QingzhouIcons.Star, QingzhouIcons.StarOutline,
            QingzhouIcons.Edit, QingzhouIcons.Rename, QingzhouIcons.Delete,
            QingzhouIcons.Copy, QingzhouIcons.Paste, QingzhouIcons.Move,
            QingzhouIcons.Visibility, QingzhouIcons.VisibilityOff,
            QingzhouIcons.SelectAll, QingzhouIcons.Save, QingzhouIcons.Lock,
            QingzhouIcons.Shield, QingzhouIcons.VerifiedUser, QingzhouIcons.GppBad,
            QingzhouIcons.CloudOff, QingzhouIcons.Tune, QingzhouIcons.Palette,
            QingzhouIcons.SystemUpdate, QingzhouIcons.InstallMobile,
            QingzhouIcons.Cleaning, QingzhouIcons.AutoAwesome,
            QingzhouIcons.TouchApp, QingzhouIcons.DragIndicator,
        )
        icons.forEach { vec ->
            assertEquals(24.dp, vec.defaultWidth)
            assertEquals(24.dp, vec.defaultHeight)
            assertTrue("${vec.name} should have vector path nodes", vec.root.size > 0)
        }
    }

    @Test
    fun `all QingzhouMediaIcons build valid 24dp vector graphics`() {
        val icons = listOf(
            QingzhouMediaIcons.Play, QingzhouMediaIcons.PlayCircle, QingzhouMediaIcons.Pause,
            QingzhouMediaIcons.SkipPrevious, QingzhouMediaIcons.SkipNext,
            QingzhouMediaIcons.Replay10, QingzhouMediaIcons.Forward10,
            QingzhouMediaIcons.FastForward, QingzhouMediaIcons.FastRewind,
            QingzhouMediaIcons.Shuffle, QingzhouMediaIcons.Repeat, QingzhouMediaIcons.RepeatOne,
            QingzhouMediaIcons.TrendingFlat, QingzhouMediaIcons.QueueMusic,
            QingzhouMediaIcons.Lyrics, QingzhouMediaIcons.GraphicEq,
            QingzhouMediaIcons.Subtitles, QingzhouMediaIcons.SubtitlesOff,
            QingzhouMediaIcons.Fullscreen, QingzhouMediaIcons.FullscreenExit,
            QingzhouMediaIcons.VolumeUp, QingzhouMediaIcons.VolumeOff,
            QingzhouMediaIcons.Brightness, QingzhouMediaIcons.TextIncrease, QingzhouMediaIcons.TextDecrease,
            QingzhouMediaIcons.Slideshow, QingzhouMediaIcons.ListBulleted, QingzhouMediaIcons.BrokenImage,
        )
        icons.forEach { vec ->
            assertEquals(24.dp, vec.defaultWidth)
            assertEquals(24.dp, vec.defaultHeight)
            assertTrue("${vec.name} should have vector path nodes", vec.root.size > 0)
        }
    }
}
