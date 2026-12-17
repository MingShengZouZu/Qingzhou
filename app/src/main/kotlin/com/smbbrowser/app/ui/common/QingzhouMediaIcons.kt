package com.smbbrowser.app.ui.common

import androidx.compose.ui.graphics.vector.ImageVector

/**
 * Qingzhou bespoke 1.7dp thin-line & duotone media playback and document viewer icons.
 * Keeps QingzhouIcons.kt modular while giving video, audio, PDF, Office, and image viewers
 * the exact same refined optical geometry.
 */
object QingzhouMediaIcons {

    private const val PLAY_TRI = "M 7.5 5.4 L 18.8 12 L 7.5 18.6 Z"

    val Play: ImageVector by lazy {
        qzIcon("Play", duotoneFill = listOf(PLAY_TRI), stroke = listOf(PLAY_TRI), duotoneAlpha = 0.28f)
    }

    val PlayCircle: ImageVector by lazy {
        val c = circlePath(12f, 12f, 8.5f)
        qzIcon("PlayCircle", duotoneFill = listOf(c), stroke = listOf(c, "M 10 8.8 L 15.6 12 L 10 15.2 Z"))
    }

    val Pause: ImageVector by lazy {
        val l = roundRectPath(6.4f, 5.2f, 3.8f, 13.6f, 1.4f)
        val r = roundRectPath(13.8f, 5.2f, 3.8f, 13.6f, 1.4f)
        qzIcon("Pause", duotoneFill = listOf(l, r), stroke = listOf(l, r), duotoneAlpha = 0.28f)
    }

    val SkipPrevious: ImageVector by lazy {
        val tri = "M 18 6.2 L 9.8 12 L 18 17.8 Z"
        qzIcon("SkipPrevious", duotoneFill = listOf(tri), stroke = listOf("M 6.2 6 V 18", tri))
    }

    val SkipNext: ImageVector by lazy {
        val tri = "M 6 6.2 L 14.2 12 L 6 17.8 Z"
        qzIcon("SkipNext", duotoneFill = listOf(tri), stroke = listOf(tri, "M 17.8 6 V 18"))
    }

    val Replay10: ImageVector by lazy {
        qzIcon(
            name = "Replay10",
            stroke = listOf(
                "M 5.4 10.6 A 7.2 7.2 0 1 0 12 5.2 H 8.2",
                "M 10.6 2.8 L 7.8 5.2 L 10.6 7.6",
                "M 9.6 15 V 10.6 L 8.5 11.4",
                roundRectPath(12.2f, 10.6f, 3.2f, 4.4f, 1.5f),
            ),
        )
    }

    val Forward10: ImageVector by lazy {
        qzIcon(
            name = "Forward10",
            stroke = listOf(
                "M 18.6 10.6 A 7.2 7.2 0 1 1 12 5.2 H 15.8",
                "M 13.4 2.8 L 16.2 5.2 L 13.4 7.6",
                "M 9.6 15 V 10.6 L 8.5 11.4",
                roundRectPath(12.2f, 10.6f, 3.2f, 4.4f, 1.5f),
            ),
        )
    }

    val FastForward: ImageVector by lazy {
        val t1 = "M 4.5 7 L 11.5 12 L 4.5 17 Z"
        val t2 = "M 12.5 7 L 19.5 12 L 12.5 17 Z"
        qzIcon("FastForward", duotoneFill = listOf(t1, t2), stroke = listOf(t1, t2))
    }

    val FastRewind: ImageVector by lazy {
        val t1 = "M 11.5 7 L 4.5 12 L 11.5 17 Z"
        val t2 = "M 19.5 7 L 12.5 12 L 19.5 17 Z"
        qzIcon("FastRewind", duotoneFill = listOf(t1, t2), stroke = listOf(t1, t2))
    }

    val Shuffle: ImageVector by lazy {
        qzIcon(
            name = "Shuffle",
            stroke = listOf(
                "M 4.5 7 H 8 L 15.8 17 H 19.5",
                "M 16.8 14.3 L 19.5 17 L 16.8 19.7",
                "M 4.5 17 H 8 L 10.4 13.8",
                "M 13.6 10.2 L 15.8 7 H 19.5",
                "M 16.8 4.3 L 19.5 7 L 16.8 9.7",
            ),
        )
    }

    val Repeat: ImageVector by lazy {
        qzIcon(
            name = "Repeat",
            stroke = listOf(
                "M 17 4.5 L 19.8 7.3 L 17 10.1",
                "M 4.5 11 V 9.3 A 2 2 0 0 1 6.5 7.3 H 19.5",
                "M 7 19.5 L 4.2 16.7 L 7 13.9",
                "M 19.5 13 V 14.7 A 2 2 0 0 1 17.5 16.7 H 4.5",
            ),
        )
    }

    val RepeatOne: ImageVector by lazy {
        qzIcon(
            name = "RepeatOne",
            stroke = listOf(
                "M 17 4.5 L 19.8 7.3 L 17 10.1",
                "M 4.5 11 V 9.3 A 2 2 0 0 1 6.5 7.3 H 19.5",
                "M 7 19.5 L 4.2 16.7 L 7 13.9",
                "M 19.5 13 V 14.7 A 2 2 0 0 1 17.5 16.7 H 4.5",
                "M 12.2 14.2 V 9.8 L 11 10.6",
            ),
        )
    }

    val TrendingFlat: ImageVector by lazy {
        qzIcon("TrendingFlat", stroke = listOf("M 4.5 12 H 19.5", "M 15.5 8 L 19.5 12 L 15.5 16"))
    }

    val QueueMusic: ImageVector by lazy {
        val note = circlePath(16.6f, 17.2f, 2f)
        qzIcon(
            name = "QueueMusic",
            duotoneFill = listOf(note),
            stroke = listOf("M 4.5 6.8 H 16.5", "M 4.5 11.4 H 13.5", "M 4.5 16 H 11", "M 18.6 17.2 V 10.2 L 21 9.5", note),
        )
    }

    val Lyrics: ImageVector by lazy {
        val bubble = roundRectPath(4f, 4.5f, 16f, 12.2f, 2.8f)
        qzIcon(
            name = "Lyrics",
            duotoneFill = listOf(bubble),
            stroke = listOf(
                "M 6.8 4.5 H 17.2 A 2.8 2.8 0 0 1 20 7.3 V 13.9 A 2.8 2.8 0 0 1 17.2 16.7 H 10.2 L 6.2 19.8 V 16.7 " +
                    "A 2.4 2.4 0 0 1 4 14.3 V 7.3 A 2.8 2.8 0 0 1 6.8 4.5 Z",
                "M 8 9.2 H 16",
                "M 8 12.6 H 13.4",
            ),
        )
    }

    val GraphicEq: ImageVector by lazy {
        qzIcon(
            name = "GraphicEq",
            stroke = listOf("M 5 10 V 14", "M 8.5 7 V 17", "M 12 4.5 V 19.5", "M 15.5 7.8 V 16.2", "M 19 10.2 V 13.8"),
        )
    }

    val Subtitles: ImageVector by lazy {
        val box = roundRectPath(3.5f, 5.5f, 17f, 13f, 2.8f)
        qzIcon(
            name = "Subtitles",
            duotoneFill = listOf(box),
            stroke = listOf(box, "M 7 12.4 H 11.2", "M 13.8 12.4 H 17", "M 7 15.4 H 10", "M 12.6 15.4 H 17"),
        )
    }

    val SubtitlesOff: ImageVector by lazy {
        val box = roundRectPath(3.5f, 5.5f, 17f, 13f, 2.8f)
        qzIcon("SubtitlesOff", duotoneFill = listOf(box), stroke = listOf(box, "M 4 4 L 20 20"), duotoneAlpha = 0.12f)
    }

    val Fullscreen: ImageVector by lazy {
        qzIcon(
            name = "Fullscreen",
            stroke = listOf(
                "M 4.5 9 V 5.5 A 1 1 0 0 1 5.5 4.5 H 9",
                "M 15 4.5 H 18.5 A 1 1 0 0 1 19.5 5.5 V 9",
                "M 19.5 15 V 18.5 A 1 1 0 0 1 18.5 19.5 H 15",
                "M 9 19.5 H 5.5 A 1 1 0 0 1 4.5 18.5 V 15",
            ),
        )
    }

    val FullscreenExit: ImageVector by lazy {
        qzIcon(
            name = "FullscreenExit",
            stroke = listOf(
                "M 9 4.5 V 8 A 1 1 0 0 1 8 9 H 4.5",
                "M 19.5 9 H 16 A 1 1 0 0 1 15 8 V 4.5",
                "M 15 19.5 V 16 A 1 1 0 0 1 16 15 H 19.5",
                "M 4.5 15 H 8 A 1 1 0 0 1 9 16 V 19.5",
            ),
        )
    }

    private const val SPEAKER_BODY = "M 4.5 9.6 H 8.2 L 13 5.5 V 18.5 L 8.2 14.4 H 4.5 Z"

    val VolumeUp: ImageVector by lazy {
        qzIcon(
            name = "VolumeUp",
            duotoneFill = listOf(SPEAKER_BODY),
            stroke = listOf(
                SPEAKER_BODY,
                "M 16 9.2 A 3.8 3.8 0 0 1 16 14.8",
                "M 18.6 6.8 A 7.2 7.2 0 0 1 18.6 17.2",
            ),
        )
    }

    val VolumeOff: ImageVector by lazy {
        qzIcon(
            name = "VolumeOff",
            duotoneFill = listOf(SPEAKER_BODY),
            stroke = listOf(SPEAKER_BODY, "M 16 9.5 L 20.5 14.5", "M 20.5 9.5 L 16 14.5"),
        )
    }

    val Brightness: ImageVector by lazy {
        val sun = circlePath(12f, 12f, 4f)
        qzIcon(
            name = "Brightness",
            duotoneFill = listOf(sun),
            stroke = listOf(
                sun,
                "M 12 3.5 V 5.5 M 12 18.5 V 20.5 M 3.5 12 H 5.5 M 18.5 12 H 20.5",
                "M 6 6 L 7.4 7.4 M 16.6 16.6 L 18 18 M 18 6 L 16.6 7.4 M 7.4 16.6 L 6 18",
            ),
        )
    }

    val TextIncrease: ImageVector by lazy {
        qzIcon("TextIncrease", stroke = listOf("M 4 17.5 L 8.2 6.5 L 12.4 17.5", "M 5.4 14 H 11", "M 17.2 9 V 15", "M 14.2 12 H 20.2"))
    }

    val TextDecrease: ImageVector by lazy {
        qzIcon("TextDecrease", stroke = listOf("M 4 17.5 L 8.2 6.5 L 12.4 17.5", "M 5.4 14 H 11", "M 14.4 12 H 20.2"))
    }

    val Slideshow: ImageVector by lazy {
        val frame = roundRectPath(3.5f, 4.5f, 17f, 12.5f, 2.4f)
        qzIcon(
            name = "Slideshow",
            duotoneFill = listOf(frame),
            stroke = listOf(frame, "M 10.5 8.5 L 14.6 10.8 L 10.5 13.1 Z", "M 9 20 H 15", "M 12 17 V 20"),
        )
    }

    val ListBulleted: ImageVector by lazy {
        qzIcon(
            name = "ListBulleted",
            stroke = listOf("M 9.2 7 H 19.5", "M 9.2 12 H 19.5", "M 9.2 17 H 19.5"),
            solidFill = listOf(circlePath(5.2f, 7f, 1.15f), circlePath(5.2f, 12f, 1.15f), circlePath(5.2f, 17f, 1.15f)),
        )
    }

    val BrokenImage: ImageVector by lazy {
        val frame = roundRectPath(3.5f, 4.5f, 17f, 15f, 3f)
        qzIcon(
            name = "BrokenImage",
            duotoneFill = listOf(frame),
            stroke = listOf(frame, "M 4.5 13 L 8.5 10.5 L 11.5 13.5 L 14.8 10.2 L 19.5 13.5"),
            duotoneAlpha = 0.14f,
        )
    }
}
