package com.theo.remote.ui

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

/**
 * Icônes de Hush 3.0, style « Plein doux » (B) : formes pleines aux coins arrondis,
 * traits épais et ronds pour celles faites de lignes. Option « Nouvelles icônes » :
 * coupée, on retrouve les icônes Material d'avant.
 */
object HI {
    private val on get() = com.theo.remote.Features.flags.value.modernIcons

    val Play get() = if (on) B.Play else Icons.Rounded.PlayArrow
    val Pause get() = if (on) B.Pause else Icons.Rounded.Pause
    val Next get() = if (on) B.Next else Icons.Rounded.SkipNext
    val Prev get() = if (on) B.Prev else Icons.Rounded.SkipPrevious
    val Shuffle get() = if (on) B.Shuffle else Icons.Rounded.Shuffle
    val Heart get() = if (on) B.Heart else Icons.Rounded.Favorite
    val HeartOutline get() = if (on) B.HeartOutline else Icons.Rounded.FavoriteBorder
    val Lyrics get() = if (on) B.Lyrics else Icons.Rounded.ChatBubbleOutline
    val Queue get() = if (on) B.Queue else Icons.AutoMirrored.Rounded.QueueMusic
    val More get() = if (on) B.More else Icons.Rounded.MoreHoriz
    val MoreV get() = if (on) B.MoreV else Icons.Rounded.MoreVert
    val Home get() = if (on) B.Home else Icons.Rounded.Home
    val Search get() = if (on) B.Search else Icons.Rounded.Search
    val Close get() = if (on) B.Close else Icons.Rounded.Close
    val Down get() = if (on) B.Down else Icons.Rounded.KeyboardArrowDown
    val Add get() = if (on) B.Add else Icons.Rounded.Add
    val Check get() = if (on) B.Check else Icons.Rounded.Check
    val Back get() = B.Back
    val Repeat get() = B.Repeat
    val Radio get() = B.Radio

    /** Les dessins eux-mêmes (24 × 24). */
    object B {
        private val ink = SolidColor(Color.Black)

        private class P(val d: String, val fill: Boolean, val stroke: Float = 0f, val evenOdd: Boolean = false)
        private fun fill(d: String, edge: Float = 0f, evenOdd: Boolean = false) = P(d, true, edge, evenOdd)
        private fun line(d: String, w: Float = 2.3f) = P(d, false, w)

        private fun icon(name: String, vararg parts: P): ImageVector {
            val b = ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f)
            for (p in parts) b.addPath(
                pathData = addPathNodes(p.d),
                pathFillType = if (p.evenOdd) PathFillType.EvenOdd else PathFillType.NonZero,
                fill = if (p.fill) ink else null,
                stroke = if (p.stroke > 0f) ink else null,
                strokeLineWidth = p.stroke,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            )
            return b.build()
        }

        val Play by lazy { icon("play", fill("M7.5 5.8v12.4a1 1 0 0 0 1.5.9l10-6.2a1 1 0 0 0 0-1.8L9 4.9a1 1 0 0 0-1.5.9z")) }
        val Pause by lazy {
            icon("pause",
                fill("M7.6 4.5h1.2a1.6 1.6 0 0 1 1.6 1.6v11.8a1.6 1.6 0 0 1-1.6 1.6H7.6A1.6 1.6 0 0 1 6 17.9V6.1a1.6 1.6 0 0 1 1.6-1.6z"),
                fill("M15.2 4.5h1.2a1.6 1.6 0 0 1 1.6 1.6v11.8a1.6 1.6 0 0 1-1.6 1.6h-1.2a1.6 1.6 0 0 1-1.6-1.6V6.1a1.6 1.6 0 0 1 1.6-1.6z"))
        }
        val Prev by lazy {
            icon("prev",
                fill("M6.3 5a1.3 1.3 0 0 1 1.3 1.3v11.4a1.3 1.3 0 0 1-2.6 0V6.3A1.3 1.3 0 0 1 6.3 5z"),
                fill("M18.5 6.2v11.6a.8.8 0 0 1-1.3.6L9.6 12.6a.8.8 0 0 1 0-1.2l7.6-5.8a.8.8 0 0 1 1.3.6z", edge = 1.4f))
        }
        val Next by lazy {
            icon("next",
                fill("M17.7 5a1.3 1.3 0 0 1 1.3 1.3v11.4a1.3 1.3 0 0 1-2.6 0V6.3A1.3 1.3 0 0 1 17.7 5z"),
                fill("M5.5 6.2v11.6a.8.8 0 0 0 1.3.6l7.6-5.8a.8.8 0 0 0 0-1.2L6.8 5.6a.8.8 0 0 0-1.3.6z", edge = 1.4f))
        }
        val Shuffle by lazy {
            icon("shuffle",
                line("M3 7h3.5c2 0 3 1 4 2.5l3 5c1 1.5 2 2.5 4 2.5H21"),
                line("M3 17h3.5c1.3 0 2.2-.4 3-1.2"),
                line("M14 8.2c.8-.8 1.7-1.2 3-1.2H21"),
                line("M18 4l3 3-3 3"),
                line("M18 14l3 3-3 3"))
        }
        val Heart by lazy { icon("heart", fill("M12 20s-7.5-4.6-7.5-10.2A4.3 4.3 0 0 1 12 7a4.3 4.3 0 0 1 7.5 2.8C19.5 15.4 12 20 12 20z", edge = 1.4f)) }
        val HeartOutline by lazy { icon("heart-o", line("M12 20s-7.5-4.6-7.5-10.2A4.3 4.3 0 0 1 12 7a4.3 4.3 0 0 1 7.5 2.8C19.5 15.4 12 20 12 20z", 2.1f)) }
        val Lyrics by lazy {
            icon("lyrics", fill(
                "M5 4.5h14a2.5 2.5 0 0 1 2.5 2.5v8a2.5 2.5 0 0 1-2.5 2.5h-6.5l-4.2 3.2a.6.6 0 0 1-1-.5V17.5H5A2.5 2.5 0 0 1 2.5 15V7A2.5 2.5 0 0 1 5 4.5z" +
                    "M8.3 8.7h7.4a.9.9 0 0 1 0 1.8H8.3a.9.9 0 0 1 0-1.8z" +
                    "M8.3 11.9h3.9a.9.9 0 0 1 0 1.8H8.3a.9.9 0 0 1 0-1.8z",
                evenOdd = true))
        }
        val Queue by lazy {
            icon("queue",
                line("M4 6h12M4 11h12M4 16h7"),
                fill("M16 14.2v5.6a.6.6 0 0 0 .9.5l4.3-2.8a.6.6 0 0 0 0-1l-4.3-2.8a.6.6 0 0 0-.9.5z"))
        }
        val Repeat by lazy {
            icon("repeat",
                line("M17 3l3 3-3 3"), line("M4 11V9a3 3 0 0 1 3-3h13"),
                line("M7 21l-3-3 3-3"), line("M20 13v2a3 3 0 0 1-3 3H4"))
        }
        val More by lazy {
            icon("more", fill("M6 10a2 2 0 1 1 0 4a2 2 0 1 1 0-4zM12 10a2 2 0 1 1 0 4a2 2 0 1 1 0-4zM18 10a2 2 0 1 1 0 4a2 2 0 1 1 0-4z"))
        }
        val MoreV by lazy {
            icon("more-v", fill("M12 4a2 2 0 1 1 0 4a2 2 0 1 1 0-4zM12 10a2 2 0 1 1 0 4a2 2 0 1 1 0-4zM12 16a2 2 0 1 1 0 4a2 2 0 1 1 0-4z"))
        }
        val Home by lazy {
            icon("home", fill("M3.6 10.6l7.5-6.2a1.4 1.4 0 0 1 1.8 0l7.5 6.2c.3.3.5.7.5 1.1V19a1.6 1.6 0 0 1-1.6 1.6H15v-5.2a1 1 0 0 0-1-1h-4a1 1 0 0 0-1 1v5.2H4.7A1.6 1.6 0 0 1 3.1 19v-7.3c0-.4.2-.8.5-1.1z"))
        }
        val Search by lazy { icon("search", line("M11 4.5a6.5 6.5 0 1 1 0 13a6.5 6.5 0 1 1 0-13z", 2.4f), line("M16 16l4.5 4.5", 2.4f)) }
        val Close by lazy { icon("close", line("M6 6l12 12M18 6L6 18", 2.4f)) }
        val Back by lazy { icon("back", line("M14.5 5.5L8 12l6.5 6.5", 2.4f)) }
        val Down by lazy { icon("down", line("M6 9.5l6 6 6-6", 2.4f)) }
        val Add by lazy { icon("add", line("M12 5v14M5 12h14", 2.4f)) }
        val Check by lazy { icon("check", line("M5 12.5l4.5 4.5L19 7.5", 2.4f)) }
        /** DJ Hush : une petite antenne qui émet. */
        val Radio by lazy {
            icon("radio",
                fill("M12 10a2 2 0 1 1 0 4a2 2 0 1 1 0-4z"),
                line("M8.2 8.2a5.4 5.4 0 0 0 0 7.6M15.8 8.2a5.4 5.4 0 0 1 0 7.6"),
                line("M5.4 5.4a9.4 9.4 0 0 0 0 13.2M18.6 5.4a9.4 9.4 0 0 1 0 13.2"))
        }
    }
}
