package com.theo.remote.ui

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material.icons.rounded.Style
import androidx.compose.material.icons.rounded.SwapVert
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
    val Settings get() = if (on) B.Settings else Icons.Rounded.Settings
    val Refresh get() = if (on) B.Refresh else Icons.Rounded.Refresh
    val Stats get() = if (on) B.Stats else Icons.Rounded.BarChart
    val Star get() = if (on) B.Star else Icons.Rounded.Star
    val StarOutline get() = if (on) B.StarOutline else Icons.Rounded.StarBorder
    val Edit get() = if (on) B.Edit else Icons.Rounded.Edit
    val Broom get() = if (on) B.Broom else Icons.Rounded.CleaningServices
    val Mic get() = if (on) B.Mic else Icons.Rounded.Mic
    val Swap get() = if (on) B.Swap else Icons.Rounded.SwapVert
    val Cards get() = if (on) B.Cards else Icons.Rounded.Style
    val Sparkle get() = if (on) B.Sparkle else Icons.Rounded.AutoAwesome
    val Library get() = if (on) B.Library else Icons.Rounded.LibraryMusic
    val Flow get() = B.Flow
    val Globe get() = B.Globe
    val Back get() = B.Back
    val PlaylistAdd get() = B.PlaylistAdd
    val Headphones get() = B.Headphones
    val Eq get() = B.Eq
    val Remove get() = B.Remove
    val Delete get() = B.Delete
    val Chevron get() = B.Chevron
    val Drag get() = B.Drag
    val VolUp get() = B.VolUp
    val VolDown get() = B.VolDown
    val Album get() = B.Album
    val Note get() = B.Note
    val Bluetooth get() = B.Bluetooth
    val Cast get() = B.Cast
    val Speaker get() = B.Speaker
    val Phone get() = B.Phone
    val Folder get() = B.Folder
    val Info get() = B.Info
    val Share get() = B.Share
    val Timer get() = B.Timer
    val Lock get() = B.Lock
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
        val Settings by lazy { icon("settings", fill("M19.08 13.31 L21.30 14.40 L20.27 16.88 L17.93 16.08 L16.08 17.93 L16.88 20.27 L14.40 21.30 L13.31 19.08 L10.69 19.08 L9.60 21.30 L7.12 20.27 L7.92 17.93 L6.07 16.08 L3.73 16.88 L2.70 14.40 L4.92 13.31 L4.92 10.69 L2.70 9.60 L3.73 7.12 L6.07 7.92 L7.92 6.07 L7.12 3.73 L9.60 2.70 L10.69 4.92 L13.31 4.92 L14.40 2.70 L16.88 3.73 L16.08 6.07 L17.93 7.92 L20.27 7.12 L21.30 9.60 L19.08 10.69zM12 9a3 3 0 1 1 0 6a3 3 0 1 1 0-6z", edge = 1.2f, evenOdd = true)) }
        val Refresh by lazy { icon("refresh", line("M19.5 12a7.5 7.5 0 1 1-2.2-5.3"), fill("M20 4v5h-5z", edge = 1.4f)) }
        val Stats by lazy {
            icon("stats",
                fill("M6.6 12h0a1.6 1.6 0 0 1 1.6 1.6v3.8A1.6 1.6 0 0 1 6.6 19h0A1.6 1.6 0 0 1 5 17.4v-3.8A1.6 1.6 0 0 1 6.6 12z"),
                fill("M12 5h0a1.6 1.6 0 0 1 1.6 1.6v10.8A1.6 1.6 0 0 1 12 19h0a1.6 1.6 0 0 1-1.6-1.6V6.6A1.6 1.6 0 0 1 12 5z"),
                fill("M17.4 9h0a1.6 1.6 0 0 1 1.6 1.6v6.8a1.6 1.6 0 0 1-1.6 1.6h0a1.6 1.6 0 0 1-1.6-1.6v-6.8A1.6 1.6 0 0 1 17.4 9z"))
        }
        val Star by lazy { icon("star", fill("M12 3.5l2.6 5.3 5.9.9-4.25 4.1 1 5.8L12 16.9l-5.25 2.7 1-5.8L3.5 9.7l5.9-.9z", edge = 1.6f)) }
        val StarOutline by lazy { icon("star-o", line("M12 3.5l2.6 5.3 5.9.9-4.25 4.1 1 5.8L12 16.9l-5.25 2.7 1-5.8L3.5 9.7l5.9-.9z", 2.0f)) }
        val Edit by lazy { icon("edit", fill("M15.2 4.8a2 2 0 0 1 2.8 0l1.2 1.2a2 2 0 0 1 0 2.8L9 19H5v-4z", edge = 1.4f)) }
        val Broom by lazy {
            icon("broom",
                line("M12 3v7"),
                fill("M7.5 10h9a1 1 0 0 1 1 1v2h-11v-2a1 1 0 0 1 1-1z"),
                fill("M6 14.5h12l-1 5.5H7z", edge = 1.4f))
        }
        val Mic by lazy {
            icon("mic",
                fill("M12 3a3 3 0 0 1 3 3v5a3 3 0 0 1-6 0V6a3 3 0 0 1 3-3z"),
                line("M6.5 11a5.5 5.5 0 0 0 11 0"), line("M12 16.5V20.5"))
        }
        val Swap by lazy { icon("swap", line("M8 18V6M4.5 9.5L8 6l3.5 3.5M16 6v12M12.5 14.5L16 18l3.5-3.5")) }
        val Cards by lazy {
            icon("cards",
                line("M4 8v10"),
                fill("M9 4h9a2 2 0 0 1 2 2v12a2 2 0 0 1-2 2H9a2 2 0 0 1-2-2V6a2 2 0 0 1 2-2z"))
        }
        val Sparkle by lazy {
            icon("sparkle",
                fill("M10.5 3l1.7 4.6 4.6 1.7-4.6 1.7-1.7 4.6-1.7-4.6L4.2 9.3l4.6-1.7z", edge = 1.2f),
                fill("M17.5 13.5l.9 2.4 2.4.9-2.4.9-.9 2.4-.9-2.4-2.4-.9 2.4-.9z", edge = 1.0f))
        }
        val Library by lazy {
            icon("library",
                line("M3.5 7.5v11a2 2 0 0 0 2 2h11"),
                fill("M9 3h10a2 2 0 0 1 2 2v10a2 2 0 0 1-2 2H9a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2z" +
                    "M13.2 6.5v4.6a2 2 0 1 0 1.3 1.9V8.6h2.3V6.5z", evenOdd = true))
        }
        /** Ordre parfait : une courbe qui monte puis redescend. */
        val Flow by lazy { icon("flow", line("M3 19c2.5 0 3.5-2.5 5-6.5S11 5 13.5 5s3.2 4 4.3 7.5S19.8 19 21 19"), line("M3 21h18", 1.8f)) }
        val Globe by lazy { icon("globe", line("M12 3a9 9 0 1 1 0 18a9 9 0 1 1 0-18z", 2.0f), line("M3.5 12h17", 2.0f), line("M12 3c-2.6 2.6-3.8 5.6-3.8 9s1.2 6.4 3.8 9M12 3c2.6 2.6 3.8 5.6 3.8 9s-1.2 6.4-3.8 9", 2.0f)) }
        val PlaylistAdd by lazy { icon("playlistadd", line("M4 6h11M4 11h11M4 16h7"), line("M17.5 13v7M14 16.5h7")) }
        val Headphones by lazy { icon("headphones", line("M4 15v-3a8 8 0 0 1 16 0v3", 2.1f), fill("M4 14h2.5a1.5 1.5 0 0 1 1.5 1.5v3A1.5 1.5 0 0 1 6.5 20h-1A1.5 1.5 0 0 1 4 18.5z"), fill("M20 14h-2.5a1.5 1.5 0 0 0-1.5 1.5v3a1.5 1.5 0 0 0 1.5 1.5h1a1.5 1.5 0 0 0 1.5-1.5z")) }
        val Eq by lazy { icon("eq", line("M6 9v6M10 5v14M14 8v8M18 10v4", 2.4f)) }
        val Remove by lazy { icon("remove", line("M12 3.5a8.5 8.5 0 1 1 0 17a8.5 8.5 0 1 1 0-17z", 2.0f), line("M8 12h8", 2.2f)) }
        val Delete by lazy { icon("delete", fill("M6.5 8h11l-.8 11a1.8 1.8 0 0 1-1.8 1.6H9.1a1.8 1.8 0 0 1-1.8-1.6z"), line("M4.5 6h15", 2.0f), line("M9.5 5.5V4h5v1.5", 2.0f)) }
        val Chevron by lazy { icon("chevron", line("M9.5 5.5L16 12l-6.5 6.5", 2.4f)) }
        val Drag by lazy { icon("drag", line("M5 9h14M5 15h14", 2.4f)) }
        val VolUp by lazy { icon("volup", fill("M4 9.5h3l4.5-4v13L7 14.5H4a1 1 0 0 1-1-1v-3a1 1 0 0 1 1-1z", edge = 1.2f), line("M15.5 9a4 4 0 0 1 0 6M18 6.5a7.5 7.5 0 0 1 0 11", 2.0f)) }
        val VolDown by lazy { icon("voldown", fill("M4 9.5h3l4.5-4v13L7 14.5H4a1 1 0 0 1-1-1v-3a1 1 0 0 1 1-1z", edge = 1.2f), line("M15.5 9a4 4 0 0 1 0 6", 2.0f)) }
        val Album by lazy { icon("album", fill("M12 3a9 9 0 1 1 0 18a9 9 0 1 1 0-18zM12 10a2 2 0 1 0 0 4a2 2 0 1 0 0-4z", evenOdd = true)) }
        val Note by lazy { icon("note", fill("M7 14a3 3 0 1 1 0 6a3 3 0 1 1 0-6z"), fill("M16 12.5a3 3 0 1 1 0 6a3 3 0 1 1 0-6z"), line("M10 17V5l9-1.5v12", 2.2f)) }
        val Bluetooth by lazy { icon("bluetooth", line("M7 7.5l10 9L12 21V3l5 4.5-10 9", 2.2f)) }
        val Cast by lazy { icon("cast", line("M3 17a4 4 0 0 1 4 4M3 13a8 8 0 0 1 8 8M3 9V6a2 2 0 0 1 2-2h14a2 2 0 0 1 2 2v12a2 2 0 0 1-2 2h-5", 2.0f)) }
        val Speaker by lazy { icon("speaker", fill("M7 2.5h10a2 2 0 0 1 2 2v15a2 2 0 0 1-2 2H7a2 2 0 0 1-2-2v-15a2 2 0 0 1 2-2zM12 11a3.5 3.5 0 1 0 0 7a3.5 3.5 0 1 0 0-7zM12 5a1.4 1.4 0 1 0 0 2.8a1.4 1.4 0 1 0 0-2.8z", evenOdd = true)) }
        val Phone by lazy { icon("phone", fill("M8 2.5h8a2 2 0 0 1 2 2v15a2 2 0 0 1-2 2H8a2 2 0 0 1-2-2v-15a2 2 0 0 1 2-2zM10 18h4v1.4h-4z", evenOdd = true)) }
        val Folder by lazy { icon("folder", fill("M3.5 7a2 2 0 0 1 2-2h4l2 2.2h7a2 2 0 0 1 2 2V17a2 2 0 0 1-2 2h-13a2 2 0 0 1-2-2z")) }
        val Info by lazy { icon("info", fill("M12 3a9 9 0 1 1 0 18a9 9 0 1 1 0-18zM11 10.5h2V17h-2zM12 6.8a1.3 1.3 0 1 0 0 2.6a1.3 1.3 0 1 0 0-2.6z", evenOdd = true)) }
        val Share by lazy { icon("share", line("M12 3.5v11M8 7l4-3.5L16 7", 2.2f), line("M7 10.5H6a1.5 1.5 0 0 0-1.5 1.5v7A1.5 1.5 0 0 0 6 20.5h12a1.5 1.5 0 0 0 1.5-1.5v-7a1.5 1.5 0 0 0-1.5-1.5h-1", 2.2f)) }
        val Timer by lazy { icon("timer", line("M12 6a7.5 7.5 0 1 1 0 15a7.5 7.5 0 1 1 0-15z", 2.2f), line("M12 10v4l2.5 1.5M9.5 2.5h5", 2.2f)) }
        val Lock by lazy { icon("lock", fill("M6.5 10.5h11a1.5 1.5 0 0 1 1.5 1.5v7a1.5 1.5 0 0 1-1.5 1.5h-11A1.5 1.5 0 0 1 5 19v-7a1.5 1.5 0 0 1 1.5-1.5z"), line("M8 10.5V8a4 4 0 0 1 8 0v2.5", 2.2f)) }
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
