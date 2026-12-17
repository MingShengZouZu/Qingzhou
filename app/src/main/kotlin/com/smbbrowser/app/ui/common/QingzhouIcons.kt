package com.smbbrowser.app.ui.common

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.dp

internal fun circlePath(cx: Float, cy: Float, r: Float): String =
    "M ${cx - r} $cy A $r $r 0 1 0 ${cx + r} $cy A $r $r 0 1 0 ${cx - r} $cy Z"

internal fun roundRectPath(x: Float, y: Float, w: Float, h: Float, r: Float): String {
    val rx = r.coerceAtMost(w / 2f).coerceAtMost(h / 2f)
    val x2 = x + w
    val y2 = y + h
    return "M ${x + rx} $y H ${x2 - rx} A $rx $rx 0 0 1 $x2 ${y + rx} " +
        "V ${y2 - rx} A $rx $rx 0 0 1 ${x2 - rx} $y2 " +
        "H ${x + rx} A $rx $rx 0 0 1 $x ${y2 - rx} " +
        "V ${y + rx} A $rx $rx 0 0 1 ${x + rx} $y Z"
}

internal fun qzIcon(
    name: String,
    stroke: List<String>,
    duotoneFill: List<String> = emptyList(),
    solidFill: List<String> = emptyList(),
    strokeWidth: Float = 1.7f,
    duotoneAlpha: Float = 0.20f,
): ImageVector = ImageVector.Builder(
    name = "Qingzhou.$name",
    defaultWidth = 24.dp,
    defaultHeight = 24.dp,
    viewportWidth = 24f,
    viewportHeight = 24f,
).apply {
    val ink = SolidColor(Color.Black)
    duotoneFill.forEach { d ->
        addPath(
            pathData = PathParser().parsePathString(d).toNodes(),
            fill = ink,
            fillAlpha = duotoneAlpha,
        )
    }
    solidFill.forEach { d ->
        addPath(
            pathData = PathParser().parsePathString(d).toNodes(),
            fill = ink,
            fillAlpha = 1f,
        )
    }
    stroke.forEach { d ->
        addPath(
            pathData = PathParser().parsePathString(d).toNodes(),
            stroke = ink,
            strokeLineWidth = strokeWidth,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        )
    }
}.build()

/**
 * Qingzhou bespoke 1.7dp thin-line & duotone glass vector icon library.
 * Replaces Google Material Rounded icons with crisp geometric linework and
 * 20% translucent inner glass fills that harmonize with Day & Night liquid glass.
 */
object QingzhouIcons {

    // ---- Navigation & Primary Tabs (Duotone Glass) ----

    private const val HOME_BODY =
        "M 4.2 10.6 L 12 4.2 L 19.8 10.6 V 18.8 A 1.7 1.7 0 0 1 18.1 20.5 " +
            "H 5.9 A 1.7 1.7 0 0 1 4.2 18.8 Z"

    val Home: ImageVector by lazy {
        qzIcon(
            name = "Home",
            duotoneFill = listOf(HOME_BODY),
            stroke = listOf(HOME_BODY, "M 9.6 20.5 V 15.2 A 1 1 0 0 1 10.6 14.2 H 13.4 A 1 1 0 0 1 14.4 15.2 V 20.5"),
            duotoneAlpha = 0.14f,
        )
    }

    val HomeActive: ImageVector by lazy {
        qzIcon(
            name = "HomeActive",
            duotoneFill = listOf(HOME_BODY),
            stroke = listOf(HOME_BODY, "M 9.6 20.5 V 15.2 A 1 1 0 0 1 10.6 14.2 H 13.4 A 1 1 0 0 1 14.4 15.2 V 20.5"),
            duotoneAlpha = 0.28f,
        )
    }

    val Server: ImageVector by lazy {
        val top = roundRectPath(3.5f, 4.2f, 17f, 6.2f, 2.2f)
        val bot = roundRectPath(3.5f, 13.6f, 17f, 6.2f, 2.2f)
        qzIcon(
            name = "Server",
            duotoneFill = listOf(top, bot),
            solidFill = listOf(circlePath(7.5f, 7.3f, 0.95f), circlePath(7.5f, 16.7f, 0.95f)),
            stroke = listOf(top, bot, "M 13.2 7.3 H 17.2", "M 13.2 16.7 H 17.2"),
            duotoneAlpha = 0.14f,
        )
    }

    val ServerActive: ImageVector by lazy {
        val top = roundRectPath(3.5f, 4.2f, 17f, 6.2f, 2.2f)
        val bot = roundRectPath(3.5f, 13.6f, 17f, 6.2f, 2.2f)
        qzIcon(
            name = "ServerActive",
            duotoneFill = listOf(top, bot),
            solidFill = listOf(circlePath(7.5f, 7.3f, 0.95f), circlePath(7.5f, 16.7f, 0.95f)),
            stroke = listOf(top, bot, "M 13.2 7.3 H 17.2", "M 13.2 16.7 H 17.2"),
            duotoneAlpha = 0.28f,
        )
    }

    private const val SETTINGS_SPOKES =
        "M 12 3.2 V 5.6 M 12 18.4 V 20.8 M 4.4 7.6 L 6.5 8.8 M 17.5 15.2 L 19.6 16.4 " +
            "M 4.4 16.4 L 6.5 15.2 M 17.5 8.8 L 19.6 7.6"

    val Settings: ImageVector by lazy {
        val core = circlePath(12f, 12f, 3.4f)
        val ring = circlePath(12f, 12f, 6.6f)
        qzIcon(
            name = "Settings",
            duotoneFill = listOf(core),
            stroke = listOf(core, ring, SETTINGS_SPOKES),
            duotoneAlpha = 0.14f,
        )
    }

    val SettingsActive: ImageVector by lazy {
        val core = circlePath(12f, 12f, 3.4f)
        val ring = circlePath(12f, 12f, 6.6f)
        qzIcon(
            name = "SettingsActive",
            duotoneFill = listOf(ring),
            stroke = listOf(core, ring, SETTINGS_SPOKES),
            duotoneAlpha = 0.26f,
        )
    }

    // ---- File & Media Categories (Duotone Glass) ----

    private const val FOLDER_BODY =
        "M 3.5 7.4 A 2.1 2.1 0 0 1 5.6 5.3 H 9.5 L 11.4 7.4 H 18.4 " +
            "A 2.1 2.1 0 0 1 20.5 9.5 V 17.4 A 2.1 2.1 0 0 1 18.4 19.5 " +
            "H 5.6 A 2.1 2.1 0 0 1 3.5 17.4 Z"

    val Folder: ImageVector by lazy {
        qzIcon("Folder", duotoneFill = listOf(FOLDER_BODY), stroke = listOf(FOLDER_BODY))
    }

    val FolderOpen: ImageVector by lazy {
        val flap = "M 3.5 10.4 H 19.2 A 1.4 1.4 0 0 1 20.5 12.2 L 19.1 17.9 A 2 2 0 0 1 17.2 19.5 H 5.4 " +
            "A 1.9 1.9 0 0 1 3.5 17.6 Z"
        qzIcon(
            name = "FolderOpen",
            duotoneFill = listOf(flap),
            stroke = listOf(
                "M 3.5 17.6 V 7.2 A 1.9 1.9 0 0 1 5.4 5.3 H 9.3 L 11.1 7.2 H 17.4 A 1.9 1.9 0 0 1 19.3 9.1 V 10.4",
                flap,
            ),
        )
    }

    val FolderShared: ImageVector by lazy {
        qzIcon(
            name = "FolderShared",
            duotoneFill = listOf(FOLDER_BODY),
            stroke = listOf(
                FOLDER_BODY,
                circlePath(12f, 12.2f, 1.5f),
                "M 9.3 16.4 A 2.8 2.4 0 0 1 14.7 16.4",
            ),
        )
    }

    val FolderSpecial: ImageVector by lazy {
        qzIcon(
            name = "FolderSpecial",
            duotoneFill = listOf(FOLDER_BODY),
            stroke = listOf(
                FOLDER_BODY,
                "M 12 10.6 L 12.8 12.3 L 14.7 12.6 L 13.3 13.9 L 13.6 15.8 L 12 14.9 L 10.4 15.8 " +
                    "L 10.7 13.9 L 9.3 12.6 L 11.2 12.3 Z",
            ),
        )
    }

    val FolderOff: ImageVector by lazy {
        qzIcon(
            name = "FolderOff",
            duotoneFill = listOf(FOLDER_BODY),
            stroke = listOf(FOLDER_BODY, "M 4 4 L 20 20"),
            duotoneAlpha = 0.12f,
        )
    }

    val NewFolder: ImageVector by lazy {
        qzIcon(
            name = "NewFolder",
            duotoneFill = listOf(FOLDER_BODY),
            stroke = listOf(FOLDER_BODY, "M 12 11 V 16", "M 9.5 13.5 H 14.5"),
        )
    }

    val Image: ImageVector by lazy {
        val frame = roundRectPath(3.5f, 4.5f, 17f, 15f, 3.2f)
        qzIcon(
            name = "Image",
            duotoneFill = listOf(frame),
            stroke = listOf(
                frame,
                circlePath(9f, 9.5f, 1.4f),
                "M 4.8 17.2 L 9.2 12.8 L 12.4 16 L 14.8 13.6 L 19.2 17.6",
            ),
        )
    }

    val Video: ImageVector by lazy {
        val frame = roundRectPath(3.5f, 5f, 17f, 14f, 3.2f)
        qzIcon(
            name = "Video",
            duotoneFill = listOf(frame),
            stroke = listOf(frame, "M 10.4 9.2 L 15.3 12 L 10.4 14.8 Z"),
        )
    }

    val Audio: ImageVector by lazy {
        val c1 = circlePath(7.2f, 17.2f, 2.5f)
        val c2 = circlePath(16.8f, 15.2f, 2.5f)
        qzIcon(
            name = "Audio",
            duotoneFill = listOf(c1, c2),
            stroke = listOf("M 9.7 17.2 V 6.6 L 19.3 4.8 V 15.2", c1, c2),
        )
    }

    private const val DOC_PAGE =
        "M 6.5 3.5 H 14 L 18.5 8 V 19 A 1.5 1.5 0 0 1 17 20.5 H 6.5 A 1.5 1.5 0 0 1 5 19 V 5 A 1.5 1.5 0 0 1 6.5 3.5 Z"

    val Document: ImageVector by lazy {
        qzIcon(
            name = "Document",
            duotoneFill = listOf(DOC_PAGE),
            stroke = listOf(DOC_PAGE, "M 14 3.5 V 8 H 18.5", "M 8.5 12.5 H 15.5", "M 8.5 16 H 13.3"),
        )
    }

    val File: ImageVector by lazy {
        qzIcon(
            name = "File",
            duotoneFill = listOf(DOC_PAGE),
            stroke = listOf(DOC_PAGE, "M 14 3.5 V 8 H 18.5"),
        )
    }

    val Archive: ImageVector by lazy {
        val box = roundRectPath(4f, 5f, 16f, 14.5f, 2.8f)
        qzIcon(
            name = "Archive",
            duotoneFill = listOf(box),
            stroke = listOf(
                box,
                "M 4 9.5 H 20",
                "M 12 9.5 V 19.5",
                "M 10.5 12 H 13.5",
                "M 10.5 15 H 13.5",
            ),
        )
    }

    val Unarchive: ImageVector by lazy {
        val box = roundRectPath(4f, 7.5f, 16f, 12f, 2.6f)
        qzIcon(
            name = "Unarchive",
            duotoneFill = listOf(box),
            stroke = listOf(box, "M 12 15.5 V 4.5", "M 8.8 7.5 L 12 4.3 L 15.2 7.5"),
        )
    }

    val Code: ImageVector by lazy {
        qzIcon(
            name = "Code",
            stroke = listOf("M 8.5 7.5 L 4 12 L 8.5 16.5", "M 15.5 7.5 L 20 12 L 15.5 16.5", "M 13.5 5.5 L 10.5 18.5"),
        )
    }

    val Apk: ImageVector by lazy {
        val box = roundRectPath(5f, 8.5f, 14f, 10.8f, 2.6f)
        qzIcon(
            name = "Apk",
            duotoneFill = listOf(box),
            stroke = listOf(
                box,
                "M 8.5 8.5 A 3.5 3.5 0 0 1 15.5 8.5",
                "M 7.8 5 L 9.5 6.8",
                "M 16.2 5 L 14.5 6.8",
                "M 9.8 13.8 L 11.4 15.4 L 14.4 12.4",
            ),
        )
    }

    val Storage: ImageVector by lazy {
        val drive = roundRectPath(3.5f, 6f, 17f, 12f, 3f)
        qzIcon(
            name = "Storage",
            duotoneFill = listOf(drive),
            solidFill = listOf(circlePath(7.5f, 14.5f, 0.9f)),
            stroke = listOf(drive, "M 3.5 11.5 H 20.5", "M 12 14.5 H 17"),
        )
    }

    val Computer: ImageVector by lazy {
        val screen = roundRectPath(3.5f, 4.5f, 17f, 11.5f, 2.4f)
        qzIcon(
            name = "Computer",
            duotoneFill = listOf(screen),
            stroke = listOf(screen, "M 9 19.5 H 15", "M 12 16 V 19.5"),
        )
    }

    val Lan: ImageVector by lazy {
        val top = roundRectPath(9f, 3.5f, 6f, 4.5f, 1.2f)
        val bl = roundRectPath(3.5f, 16f, 6f, 4.5f, 1.2f)
        val br = roundRectPath(14.5f, 16f, 6f, 4.5f, 1.2f)
        qzIcon(
            name = "Lan",
            duotoneFill = listOf(top, bl, br),
            stroke = listOf(top, bl, br, "M 12 8 V 12", "M 6.5 16 V 12 H 17.5 V 16"),
        )
    }

    val Radar: ImageVector by lazy {
        val outer = circlePath(12f, 12f, 8.2f)
        val mid = circlePath(12f, 12f, 4.4f)
        qzIcon(
            name = "Radar",
            duotoneFill = listOf(outer),
            solidFill = listOf(circlePath(12f, 12f, 1.2f)),
            stroke = listOf(outer, mid, "M 12 12 L 17.8 6.2"),
            duotoneAlpha = 0.14f,
        )
    }

    val Extension: ImageVector by lazy {
        val body = roundRectPath(4.5f, 6.5f, 13f, 13f, 2.4f)
        qzIcon(
            name = "Extension",
            duotoneFill = listOf(body),
            stroke = listOf(
                "M 4.5 9 A 2.2 2.2 0 0 1 6.7 6.8 H 9.2 A 2 2 0 1 1 12.8 6.8 H 15.3 A 2.2 2.2 0 0 1 17.5 9 " +
                    "V 11.2 A 2 2 0 1 1 17.5 14.8 V 17.3 A 2.2 2.2 0 0 1 15.3 19.5 H 6.7 " +
                    "A 2.2 2.2 0 0 1 4.5 17.3 Z",
            ),
        )
    }

    // ---- Core Actions & Navigation Arrows ----

    val Search: ImageVector get() = QingzhouActionIcons.Search
    val Add: ImageVector get() = QingzhouActionIcons.Add
    val Close: ImageVector get() = QingzhouActionIcons.Close
    val Check: ImageVector get() = QingzhouActionIcons.Check
    val CheckCircle: ImageVector get() = QingzhouActionIcons.CheckCircle
    val ErrorOutline: ImageVector get() = QingzhouActionIcons.ErrorOutline
    val Info: ImageVector get() = QingzhouActionIcons.Info
    val ArrowBack: ImageVector get() = QingzhouActionIcons.ArrowBack
    val ArrowForward: ImageVector get() = QingzhouActionIcons.ArrowForward
    val ChevronRight: ImageVector get() = QingzhouActionIcons.ChevronRight
    val ChevronLeft: ImageVector get() = QingzhouActionIcons.ChevronLeft
    val ChevronDown: ImageVector get() = QingzhouActionIcons.ChevronDown
    val ArrowUp: ImageVector get() = QingzhouActionIcons.ArrowUp
    val ArrowDown: ImageVector get() = QingzhouActionIcons.ArrowDown
    val MoreVert: ImageVector get() = QingzhouActionIcons.MoreVert
    val Refresh: ImageVector get() = QingzhouActionIcons.Refresh
    val RestartAlt: ImageVector get() = QingzhouActionIcons.RestartAlt
    val Download: ImageVector get() = QingzhouActionIcons.Download
    val UploadFile: ImageVector get() = QingzhouActionIcons.UploadFile
    val SwapVert: ImageVector get() = QingzhouActionIcons.SwapVert
    val SwapHoriz: ImageVector get() = QingzhouActionIcons.SwapHoriz
    val OpenInNew: ImageVector get() = QingzhouActionIcons.OpenInNew
    val GridView: ImageVector get() = QingzhouActionIcons.GridView
    val ViewList: ImageVector get() = QingzhouActionIcons.ViewList
    val Sort: ImageVector get() = QingzhouActionIcons.Sort
    val Star: ImageVector get() = QingzhouActionIcons.Star
    val StarOutline: ImageVector get() = QingzhouActionIcons.StarOutline
    val Edit: ImageVector get() = QingzhouActionIcons.Edit
    val Rename: ImageVector get() = QingzhouActionIcons.Rename
    val Delete: ImageVector get() = QingzhouActionIcons.Delete
    val Copy: ImageVector get() = QingzhouActionIcons.Copy
    val Paste: ImageVector get() = QingzhouActionIcons.Paste
    val Move: ImageVector get() = QingzhouActionIcons.Move
    val Visibility: ImageVector get() = QingzhouActionIcons.Visibility
    val VisibilityOff: ImageVector get() = QingzhouActionIcons.VisibilityOff
    val SelectAll: ImageVector get() = QingzhouActionIcons.SelectAll
    val Save: ImageVector get() = QingzhouActionIcons.Save
    val Lock: ImageVector get() = QingzhouActionIcons.Lock
    val Shield: ImageVector get() = QingzhouActionIcons.Shield
    val VerifiedUser: ImageVector get() = QingzhouActionIcons.VerifiedUser
    val GppBad: ImageVector get() = QingzhouActionIcons.GppBad
    val CloudOff: ImageVector get() = QingzhouActionIcons.CloudOff
    val Tune: ImageVector get() = QingzhouActionIcons.Tune
    val Palette: ImageVector get() = QingzhouActionIcons.Palette
    val SystemUpdate: ImageVector get() = QingzhouActionIcons.SystemUpdate
    val InstallMobile: ImageVector get() = QingzhouActionIcons.InstallMobile
    val Cleaning: ImageVector get() = QingzhouActionIcons.Cleaning
    val AutoAwesome: ImageVector get() = QingzhouActionIcons.AutoAwesome
    val TouchApp: ImageVector get() = QingzhouActionIcons.TouchApp
    val DragIndicator: ImageVector get() = QingzhouActionIcons.DragIndicator
}
