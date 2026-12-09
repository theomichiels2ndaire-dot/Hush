package com.theo.remote

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.ColorFilter
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalSize
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.ContentScale
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxHeight
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider

/**
 * Widget pour l'écran de verrouillage (4.0) : petit, lisible sur n'importe quel fond d'écran.
 * Précédent, lecture/pause, suivant, sans déverrouiller. Marche aussi sur l'écran d'accueil.
 */
class HushLockWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Responsive(setOf(DpSize(150.dp, 48.dp), DpSize(250.dp, 64.dp)))

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        History.init(context)
        Player.start(context)
        provideContent {
            // en direct : la pochette suit chaque changement de son
            val s by Player.state.collectAsState()
            val cover = androidx.compose.runtime.remember(s.track?.art) { s.track?.art?.let { Bitmap.createScaledBitmap(it, 120, 120, true) } }
            Content(s.track?.title, s.track?.artist, s.isPlaying, cover)
        }
    }

    @Composable
    private fun Content(title: String?, artist: String?, playing: Boolean, cover: Bitmap?) {
        val wide = LocalSize.current.width >= 230.dp
        Row(
            GlanceModifier.fillMaxSize().cornerRadius(22.dp).background(Color.Black.copy(alpha = 0.55f)).padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (wide) {
                Box(GlanceModifier.clickable(actionStartActivity<MainActivity>())) {
                    if (cover != null) Image(ImageProvider(cover), null, GlanceModifier.size(40.dp).cornerRadius(10.dp), contentScale = ContentScale.Crop)
                    else Image(ImageProvider(R.drawable.ic_launcher_fg), null, GlanceModifier.size(40.dp))
                }
                Spacer(GlanceModifier.width(8.dp))
                Column(GlanceModifier.defaultWeight().clickable(actionStartActivity<MainActivity>())) {
                    Text(title ?: "Hush", maxLines = 1, style = TextStyle(color = ColorProvider(Color.White), fontSize = 14.sp, fontWeight = FontWeight.Bold))
                    if (artist != null) Text(artist, maxLines = 1, style = TextStyle(color = ColorProvider(Color.White.copy(alpha = 0.7f)), fontSize = 12.sp))
                }
            }
            Btn(R.drawable.ic_w_prev, "Précédent", actionRunCallback<PrevAction>(), if (wide) GlanceModifier else GlanceModifier.defaultWeight())
            Box(
                (if (wide) GlanceModifier.width(52.dp) else GlanceModifier.defaultWeight()).fillMaxHeight().padding(vertical = 6.dp, horizontal = 3.dp),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    GlanceModifier.fillMaxSize().cornerRadius(14.dp).background(Color.White).clickable(actionRunCallback<PlayPauseAction>()),
                    contentAlignment = Alignment.Center,
                ) {
                    Image(
                        ImageProvider(if (playing) R.drawable.ic_w_pause else R.drawable.ic_w_play), if (playing) "Pause" else "Lecture",
                        GlanceModifier.size(22.dp), colorFilter = ColorFilter.tint(ColorProvider(Color.Black)),
                    )
                }
            }
            Btn(R.drawable.ic_w_next, "Suivant", actionRunCallback<NextAction>(), if (wide) GlanceModifier else GlanceModifier.defaultWeight())
        }
    }

    @Composable
    private fun Btn(icon: Int, label: String, action: androidx.glance.action.Action, modifier: GlanceModifier) {
        Box(modifier.width(44.dp).fillMaxHeight().padding(vertical = 6.dp, horizontal = 3.dp), contentAlignment = Alignment.Center) {
            Box(
                GlanceModifier.fillMaxSize().cornerRadius(14.dp).background(Color.White.copy(alpha = 0.14f)).clickable(action),
                contentAlignment = Alignment.Center,
            ) { Image(ImageProvider(icon), label, GlanceModifier.size(22.dp), colorFilter = ColorFilter.tint(ColorProvider(Color.White))) }
        }
    }
}

class HushLockWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = HushLockWidget()
}
