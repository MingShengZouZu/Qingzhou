package com.smbbrowser.app.ui.common

import androidx.compose.ui.graphics.vector.ImageVector

internal object QingzhouActionIcons {
    private const val FOLDER_BODY =
        "M 3.5 7.4 A 2.1 2.1 0 0 1 5.6 5.3 H 9.5 L 11.4 7.4 H 18.4 " +
            "A 2.1 2.1 0 0 1 20.5 9.5 V 17.4 A 2.1 2.1 0 0 1 18.4 19.5 " +
            "H 5.6 A 2.1 2.1 0 0 1 3.5 17.4 Z"
    private const val DOC_PAGE =
        "M 6.5 3.5 H 14 L 18.5 8 V 19 A 1.5 1.5 0 0 1 17 20.5 H 6.5 " +
            "A 1.5 1.5 0 0 1 5 19 V 5 A 1.5 1.5 0 0 1 6.5 3.5 Z"


    val Search: ImageVector by lazy {
        qzIcon("Search", stroke = listOf(circlePath(11f, 11f, 6.8f), "M 19.8 19.8 L 16.1 16.1"))
    }

    val Add: ImageVector by lazy {
        qzIcon("Add", stroke = listOf("M 12 5 V 19", "M 5 12 H 19"))
    }

    val Close: ImageVector by lazy {
        qzIcon("Close", stroke = listOf("M 6.5 6.5 L 17.5 17.5", "M 17.5 6.5 L 6.5 17.5"))
    }

    val Check: ImageVector by lazy {
        qzIcon("Check", stroke = listOf("M 5 12.5 L 9.8 17.2 L 19.2 7.2"))
    }

    val CheckCircle: ImageVector by lazy {
        val c = circlePath(12f, 12f, 8.5f)
        qzIcon("CheckCircle", duotoneFill = listOf(c), stroke = listOf(c, "M 8.5 12.3 L 10.9 14.7 L 15.8 9.6"))
    }

    val ErrorOutline: ImageVector by lazy {
        val c = circlePath(12f, 12f, 8.5f)
        qzIcon(
            name = "ErrorOutline",
            duotoneFill = listOf(c),
            solidFill = listOf(circlePath(12f, 15.8f, 1f)),
            stroke = listOf(c, "M 12 8 V 12.6"),
        )
    }

    val Info: ImageVector by lazy {
        val c = circlePath(12f, 12f, 8.5f)
        qzIcon(
            name = "Info",
            duotoneFill = listOf(c),
            solidFill = listOf(circlePath(12f, 8.3f, 1f)),
            stroke = listOf(c, "M 12 11.4 V 16"),
        )
    }

    val ArrowBack: ImageVector by lazy {
        qzIcon("ArrowBack", stroke = listOf("M 19 12 H 5.5", "M 11.2 6.2 L 5.4 12 L 11.2 17.8"))
    }

    val ArrowForward: ImageVector by lazy {
        qzIcon("ArrowForward", stroke = listOf("M 5 12 H 18.5", "M 12.8 6.2 L 18.6 12 L 12.8 17.8"))
    }

    val ChevronRight: ImageVector by lazy {
        qzIcon("ChevronRight", stroke = listOf("M 9.2 6.4 L 14.8 12 L 9.2 17.6"))
    }

    val ChevronLeft: ImageVector by lazy {
        qzIcon("ChevronLeft", stroke = listOf("M 14.8 6.4 L 9.2 12 L 14.8 17.6"))
    }

    val ChevronDown: ImageVector by lazy {
        qzIcon("ChevronDown", stroke = listOf("M 6.4 9.2 L 12 14.8 L 17.6 9.2"))
    }

    val ArrowUp: ImageVector by lazy {
        qzIcon("ArrowUp", stroke = listOf("M 12 19 V 5.5", "M 6.8 10.6 L 12 5.4 L 17.2 10.6"))
    }

    val ArrowDown: ImageVector by lazy {
        qzIcon("ArrowDown", stroke = listOf("M 12 5 V 18.5", "M 6.8 13.4 L 12 18.6 L 17.2 13.4"))
    }

    val MoreVert: ImageVector by lazy {
        qzIcon(
            name = "MoreVert",
            stroke = emptyList(),
            solidFill = listOf(circlePath(12f, 6f, 1.35f), circlePath(12f, 12f, 1.35f), circlePath(12f, 18f, 1.35f)),
        )
    }

    val Refresh: ImageVector by lazy {
        qzIcon(
            name = "Refresh",
            stroke = listOf("M 19.6 12 A 7.6 7.6 0 1 1 17.4 6.6", "M 19.6 4.4 V 8.6 H 15.4"),
        )
    }

    val RestartAlt: ImageVector by lazy {
        qzIcon(
            name = "RestartAlt",
            stroke = listOf("M 4.4 12 A 7.6 7.6 0 1 0 6.6 6.6", "M 4.4 4.4 V 8.6 H 8.6"),
        )
    }

    val Download: ImageVector by lazy {
        qzIcon("Download", stroke = listOf("M 12 4.5 V 15", "M 8.2 11.4 L 12 15.2 L 15.8 11.4", "M 5 19 H 19"))
    }

    val UploadFile: ImageVector by lazy {
        qzIcon(
            name = "UploadFile",
            duotoneFill = listOf(DOC_PAGE),
            stroke = listOf(DOC_PAGE, "M 14 3.5 V 8 H 18.5", "M 12 17 V 11", "M 9.4 13.5 L 12 10.9 L 14.6 13.5"),
        )
    }

    val SwapVert: ImageVector by lazy {
        qzIcon(
            name = "SwapVert",
            stroke = listOf(
                "M 8.2 18.5 V 5.5",
                "M 5.2 8.5 L 8.2 5.4 L 11.2 8.5",
                "M 15.8 5.5 V 18.5",
                "M 12.8 15.5 L 15.8 18.6 L 18.8 15.5",
            ),
        )
    }

    val SwapHoriz: ImageVector by lazy {
        qzIcon(
            name = "SwapHoriz",
            stroke = listOf(
                "M 5.5 8.5 H 18.5",
                "M 15.5 5.5 L 18.6 8.5 L 15.5 11.5",
                "M 18.5 15.5 H 5.5",
                "M 8.5 12.5 L 5.4 15.5 L 8.5 18.5",
            ),
        )
    }

    val OpenInNew: ImageVector by lazy {
        qzIcon(
            name = "OpenInNew",
            stroke = listOf(
                "M 18 13.5 V 18 A 1.8 1.8 0 0 1 16.2 19.8 H 6 A 1.8 1.8 0 0 1 4.2 18 V 7.8 A 1.8 1.8 0 0 1 6 6 H 10.5",
                "M 14.2 4.2 H 19.8 V 9.8",
                "M 10.8 13.2 L 19.5 4.5",
            ),
        )
    }

    val GridView: ImageVector by lazy {
        val r1 = roundRectPath(4f, 4f, 6.6f, 6.6f, 1.8f)
        val r2 = roundRectPath(13.4f, 4f, 6.6f, 6.6f, 1.8f)
        val r3 = roundRectPath(4f, 13.4f, 6.6f, 6.6f, 1.8f)
        val r4 = roundRectPath(13.4f, 13.4f, 6.6f, 6.6f, 1.8f)
        qzIcon("GridView", duotoneFill = listOf(r1, r4), stroke = listOf(r1, r2, r3, r4))
    }

    val ViewList: ImageVector by lazy {
        qzIcon(
            name = "ViewList",
            stroke = listOf(
                "M 9 6.5 H 19.5",
                "M 9 12 H 19.5",
                "M 9 17.5 H 19.5",
            ),
            solidFill = listOf(circlePath(5.2f, 6.5f, 1.15f), circlePath(5.2f, 12f, 1.15f), circlePath(5.2f, 17.5f, 1.15f)),
        )
    }

    val Sort: ImageVector by lazy {
        qzIcon("Sort", stroke = listOf("M 4.5 7 H 19.5", "M 4.5 12 H 15", "M 4.5 17 H 10.5"))
    }

    private const val STAR_PATH =
        "M 12 3.8 L 14.4 8.7 L 19.8 9.5 L 15.9 13.3 L 16.8 18.7 L 12 16.1 " +
            "L 7.2 18.7 L 8.1 13.3 L 4.2 9.5 L 9.6 8.7 Z"

    val Star: ImageVector by lazy {
        qzIcon("Star", duotoneFill = listOf(STAR_PATH), stroke = listOf(STAR_PATH), duotoneAlpha = 0.45f)
    }

    val StarOutline: ImageVector by lazy {
        qzIcon("StarOutline", stroke = listOf(STAR_PATH))
    }

    val Edit: ImageVector by lazy {
        qzIcon(
            name = "Edit",
            stroke = listOf(
                "M 15.6 4.8 L 19.2 8.4 L 8.6 19 H 5 V 15.4 Z",
                "M 13.4 7 L 17 10.6",
            ),
        )
    }

    val Rename: ImageVector by lazy {
        qzIcon(
            name = "Rename",
            stroke = listOf(
                "M 14.5 5.2 L 18 8.7 L 8.4 18.3 H 4.9 V 14.8 Z",
                "M 12.5 19 H 19.5",
            ),
        )
    }

    val Delete: ImageVector by lazy {
        val bin = "M 6.5 7.5 H 17.5 L 16.7 18.6 A 1.8 1.8 0 0 1 14.9 20.3 H 9.1 A 1.8 1.8 0 0 1 7.3 18.6 Z"
        qzIcon(
            name = "Delete",
            duotoneFill = listOf(bin),
            stroke = listOf(
                "M 4.5 7.5 H 19.5",
                "M 9.2 7.5 V 5.4 A 1.4 1.4 0 0 1 10.6 4 H 13.4 A 1.4 1.4 0 0 1 14.8 5.4 V 7.5",
                bin,
                "M 10.2 11.2 V 16.4",
                "M 13.8 11.2 V 16.4",
            ),
        )
    }

    val Copy: ImageVector by lazy {
        val front = roundRectPath(8.5f, 8.5f, 11f, 11.5f, 2.2f)
        qzIcon(
            name = "Copy",
            duotoneFill = listOf(front),
            stroke = listOf(
                front,
                "M 15.5 8.5 V 6.2 A 2.2 2.2 0 0 0 13.3 4 H 6.7 A 2.2 2.2 0 0 0 4.5 6.2 V 13.8 A 2.2 2.2 0 0 0 6.7 16 H 8.5",
            ),
        )
    }

    val Paste: ImageVector by lazy {
        val board = roundRectPath(5f, 5.5f, 14f, 15f, 2.4f)
        qzIcon(
            name = "Paste",
            duotoneFill = listOf(board),
            stroke = listOf(board, roundRectPath(9f, 3.5f, 6f, 3.4f, 1.2f), "M 8.8 12 H 15.2", "M 8.8 15.5 H 13.2"),
        )
    }

    val Move: ImageVector by lazy {
        qzIcon(
            name = "Move",
            duotoneFill = listOf(FOLDER_BODY),
            stroke = listOf(FOLDER_BODY, "M 9 13.5 H 15", "M 12.6 11.1 L 15 13.5 L 12.6 15.9"),
        )
    }

    val Visibility: ImageVector by lazy {
        qzIcon(
            name = "Visibility",
            duotoneFill = listOf(circlePath(12f, 12f, 2.8f)),
            stroke = listOf(
                "M 2.8 12 C 5.2 7.6 8.4 5.8 12 5.8 C 15.6 5.8 18.8 7.6 21.2 12 C 18.8 16.4 15.6 18.2 12 18.2 C 8.4 18.2 5.2 16.4 2.8 12 Z",
                circlePath(12f, 12f, 2.8f),
            ),
        )
    }

    val VisibilityOff: ImageVector by lazy {
        qzIcon(
            name = "VisibilityOff",
            stroke = listOf(
                "M 3.2 12 C 5.4 8 8.4 6.2 12 6.2 C 15.6 6.2 18.6 8 20.8 12",
                "M 6.4 15.8 C 8.1 17.2 10 17.8 12 17.8 C 15.2 17.8 18 16.2 20.2 12.8",
                "M 4 4 L 20 20",
            ),
        )
    }

    val SelectAll: ImageVector by lazy {
        val inner = roundRectPath(8f, 8f, 8f, 8f, 1.6f)
        qzIcon(
            name = "SelectAll",
            duotoneFill = listOf(inner),
            stroke = listOf(
                inner,
                "M 4.5 8 V 6 A 1.5 1.5 0 0 1 6 4.5 H 8",
                "M 16 4.5 H 18 A 1.5 1.5 0 0 1 19.5 6 V 8",
                "M 19.5 16 V 18 A 1.5 1.5 0 0 1 18 19.5 H 16",
                "M 8 19.5 H 6 A 1.5 1.5 0 0 1 4.5 18 V 16",
            ),
        )
    }

    val Save: ImageVector by lazy {
        val body = "M 5.5 4 H 16 L 19.5 7.5 V 18.5 A 1.5 1.5 0 0 1 18 20 H 6 A 1.5 1.5 0 0 1 4.5 18.5 V 5.5 A 1.5 1.5 0 0 1 5.5 4 Z"
        qzIcon(
            name = "Save",
            duotoneFill = listOf(body),
            stroke = listOf(body, "M 8 4 V 9 H 15 V 4", "M 7.8 20 V 14 H 16.2 V 20"),
        )
    }

    val Lock: ImageVector by lazy {
        val body = roundRectPath(5f, 10.5f, 14f, 9.5f, 2.4f)
        qzIcon(
            name = "Lock",
            duotoneFill = listOf(body),
            solidFill = listOf(circlePath(12f, 15.2f, 1.15f)),
            stroke = listOf(body, "M 8.2 10.5 V 7.8 A 3.8 3.8 0 0 1 15.8 7.8 V 10.5"),
        )
    }

    private const val SHIELD_BODY =
        "M 12 3.5 L 19 6.4 V 11.8 C 19 16.2 16 19.2 12 20.6 C 8 19.2 5 16.2 5 11.8 V 6.4 Z"

    val Shield: ImageVector by lazy {
        qzIcon("Shield", duotoneFill = listOf(SHIELD_BODY), stroke = listOf(SHIELD_BODY))
    }

    val VerifiedUser: ImageVector by lazy {
        qzIcon("VerifiedUser", duotoneFill = listOf(SHIELD_BODY), stroke = listOf(SHIELD_BODY, "M 9 12.2 L 11.1 14.3 L 15.4 10"))
    }

    val GppBad: ImageVector by lazy {
        qzIcon("GppBad", duotoneFill = listOf(SHIELD_BODY), stroke = listOf(SHIELD_BODY, "M 9.6 9.8 L 14.4 14.6", "M 14.4 9.8 L 9.6 14.6"))
    }

    val CloudOff: ImageVector by lazy {
        qzIcon(
            name = "CloudOff",
            stroke = listOf(
                "M 7.2 17.5 H 16.5 A 3.6 3.6 0 0 0 17.5 10.4 A 5.2 5.2 0 0 0 8.2 8.2",
                "M 5.6 10.8 A 3.4 3.4 0 0 0 7.2 17.5",
                "M 4 4 L 20 20",
            ),
        )
    }

    val Tune: ImageVector by lazy {
        qzIcon(
            name = "Tune",
            stroke = listOf(
                "M 4.5 7 H 8.5 M 12.5 7 H 19.5",
                circlePath(10.5f, 7f, 2f),
                "M 4.5 12 H 13.5 M 17.5 12 H 19.5",
                circlePath(15.5f, 12f, 2f),
                "M 4.5 17 H 7.5 M 11.5 17 H 19.5",
                circlePath(9.5f, 17f, 2f),
            ),
        )
    }

    val Palette: ImageVector by lazy {
        val body = "M 12 3.8 A 8.2 8.2 0 1 0 12 20.2 C 13.6 20.2 14.4 19.2 14.4 18 C 14.4 17.1 13.9 16.4 14.8 15.8 " +
            "C 15.4 15.4 16.4 15.5 17.4 15.5 A 3.2 3.2 0 0 0 20.2 12 A 8.2 8.2 0 0 0 12 3.8 Z"
        qzIcon(
            name = "Palette",
            duotoneFill = listOf(body),
            solidFill = listOf(
                circlePath(8.3f, 10.4f, 1.05f),
                circlePath(11.3f, 7.6f, 1.05f),
                circlePath(15.2f, 8.6f, 1.05f),
                circlePath(7.8f, 14.2f, 1.05f),
            ),
            stroke = listOf(body),
        )
    }

    val SystemUpdate: ImageVector by lazy {
        val phone = roundRectPath(6.5f, 3.5f, 11f, 17f, 2.4f)
        qzIcon(
            name = "SystemUpdate",
            duotoneFill = listOf(phone),
            stroke = listOf(phone, "M 12 8.2 V 14.8", "M 9.4 12.4 L 12 15 L 14.6 12.4"),
        )
    }

    val InstallMobile: ImageVector by lazy {
        val phone = roundRectPath(6.5f, 3.5f, 11f, 17f, 2.4f)
        qzIcon(
            name = "InstallMobile",
            duotoneFill = listOf(phone),
            stroke = listOf(phone, "M 10 17.5 H 14", "M 12 7.5 V 13.5", "M 9.6 11.2 L 12 13.6 L 14.4 11.2"),
        )
    }

    val Cleaning: ImageVector by lazy {
        qzIcon(
            name = "Cleaning",
            stroke = listOf(
                "M 15.5 4.2 L 19.8 8.5 L 11.2 17.1 L 6.9 12.8 Z",
                "M 4.5 19.5 H 19.5",
                "M 6.9 12.8 L 5 19.5",
                "M 11.2 17.1 L 13 19.5",
            ),
        )
    }

    val AutoAwesome: ImageVector by lazy {
        val bigStar = "M 11 4.2 L 12.8 9.2 L 17.8 11 L 12.8 12.8 L 11 17.8 L 9.2 12.8 L 4.2 11 L 9.2 9.2 Z"
        qzIcon(
            name = "AutoAwesome",
            duotoneFill = listOf(bigStar),
            stroke = listOf(bigStar, "M 18 15.2 L 18.8 17.2 L 20.8 18 L 18.8 18.8 L 18 20.8 L 17.2 18.8 L 15.2 18 L 17.2 17.2 Z"),
        )
    }

    val TouchApp: ImageVector by lazy {
        qzIcon(
            name = "TouchApp",
            stroke = listOf(
                "M 9.5 12.5 V 6.8 A 1.7 1.7 0 0 1 12.9 6.8 V 11.2",
                "M 12.9 10.6 A 1.6 1.6 0 0 1 16 11.2 V 12.4",
                "M 16 11.8 A 1.6 1.6 0 0 1 19 12.5 V 15.2 A 5.2 5.2 0 0 1 13.8 20.4 H 11.6 " +
                    "A 4.8 4.8 0 0 1 7.4 17.8 L 5.6 14.2 A 1.5 1.5 0 0 1 8.1 12.6 L 9.5 14",
                "M 7.8 5.2 A 4.4 4.4 0 0 1 14.6 5.2",
            ),
        )
    }

    val DragIndicator: ImageVector by lazy {
        qzIcon(
            name = "DragIndicator",
            stroke = emptyList(),
            solidFill = listOf(
                circlePath(9.2f, 6.5f, 1.2f),
                circlePath(14.8f, 6.5f, 1.2f),
                circlePath(9.2f, 12f, 1.2f),
                circlePath(14.8f, 12f, 1.2f),
                circlePath(9.2f, 17.5f, 1.2f),
                circlePath(14.8f, 17.5f, 1.2f),
            ),
        )
    }
}
