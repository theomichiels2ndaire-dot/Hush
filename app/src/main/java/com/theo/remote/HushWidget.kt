package com.theo.remote

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.runtime.Composable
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
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.updateAll
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.ContentScale
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/** Widget d'écran d'accueil : pochette floutée en fond, verre, et commandes. */
class HushWidget : GlanceAppWidget() {

    override val sizeMode = SizeMode.Responsive(setOf(DpSize(180.dp, 90.dp), DpSize(260.dp, 110.dp)))

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        History.init(context)
        Player.start(context)
        val s = Player.state.value
        val art = s.track?.art
        val cover = art?.let { scaled(it, 260) }
        // 3.0 : Noir ou Clair (uni), ou Pochette (les lumières de la pochette, comme avant)
        val style = Features.flags.value.widgetStyle
        // refonte : « verre dépoli » = la pochette floutée, assombrie, avec un voile clair
        val blurred = if (style == "pochette") glowBitmap(art, 560, 260) else if (style == "givre") frostBitmap(art) else null
        val liked = s.track?.let { s.appLiked ?: History.isLiked(it.title, it.artist) } ?: false
        provideContent { Content(s.track?.title, s.track?.artist, s.isPlaying, liked, cover, blurred, style == "clair") }
    }

    @Composable
    private fun Content(title: String?, artist: String?, playing: Boolean, liked: Boolean, cover: Bitmap?, blurred: Bitmap?, light: Boolean) {
        val wide = LocalSize.current.width >= 250.dp
        val ink = if (light) Color(0xFF0B0C10) else Color(0xFFF5F6F8)
        val sub = if (light) Color(0xFF0B0C10).copy(alpha = 0.6f) else Color.White.copy(alpha = 0.7f)
        val bg = if (light) Color(0xFFF2F3F5) else Color(0xFF0B0C10)
        val btn = if (light) Color.Black.copy(alpha = 0.07f) else Color.White.copy(alpha = if (blurred != null) 0.14f else 0.10f)
        Box(GlanceModifier.fillMaxSize().cornerRadius(26.dp).background(bg)) {
            if (blurred != null) Image(ImageProvider(blurred), null, GlanceModifier.fillMaxSize(), contentScale = ContentScale.Crop)
            Row(
                GlanceModifier.fillMaxSize().padding(12.dp).clickable(actionStartActivity<MainActivity>()),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val coverSize = if (wide) 96.dp else 70.dp
                if (cover != null) {
                    Image(ImageProvider(cover), null, GlanceModifier.size(coverSize).cornerRadius(18.dp), contentScale = ContentScale.Crop)
                } else {
                    Box(GlanceModifier.size(coverSize).cornerRadius(18.dp).background(btn), contentAlignment = Alignment.Center) {
                        Image(ImageProvider(R.drawable.ic_launcher_fg), null, GlanceModifier.size(coverSize))
                    }
                }
                Spacer(GlanceModifier.width(12.dp))
                Column(GlanceModifier.defaultWeight()) {
                    Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(GlanceModifier.defaultWeight()) {
                            Text(title ?: "Hush", maxLines = 1, style = TextStyle(color = ColorProvider(ink), fontSize = if (wide) 18.sp else 15.sp, fontWeight = FontWeight.Bold))
                            Text(artist ?: "Lance un son dans Spotify", maxLines = 1, style = TextStyle(color = ColorProvider(sub), fontSize = if (wide) 14.sp else 12.sp))
                        }
                        if (wide && title != null) Box(
                            GlanceModifier.size(36.dp).cornerRadius(18.dp).clickable(actionRunCallback<LikeAction>()),
                            contentAlignment = Alignment.Center,
                        ) {
                            Image(
                                ImageProvider(R.drawable.ic_w_heart), "J'aime", GlanceModifier.size(22.dp),
                                colorFilter = ColorFilter.tint(ColorProvider(if (liked) Color(Accent.current()) else sub)),
                            )
                        }
                    }
                    Spacer(GlanceModifier.height(10.dp))
                    // les boutons : des rectangles aux bords adoucis, lecture au milieu en grand
                    Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Control(R.drawable.ic_w_prev, actionRunCallback<PrevAction>(), btn, ink, GlanceModifier.defaultWeight())
                        Spacer(GlanceModifier.width(8.dp))
                        Box(
                            GlanceModifier.defaultWeight().height(44.dp).cornerRadius(14.dp).background(ink)
                                .clickable(actionRunCallback<PlayPauseAction>()),
                            contentAlignment = Alignment.Center,
                        ) {
                            Image(
                                ImageProvider(if (playing) R.drawable.ic_w_pause else R.drawable.ic_w_play), if (playing) "Pause" else "Lecture",
                                GlanceModifier.size(24.dp), colorFilter = ColorFilter.tint(ColorProvider(bg)),
                            )
                        }
                        Spacer(GlanceModifier.width(8.dp))
                        Control(R.drawable.ic_w_next, actionRunCallback<NextAction>(), btn, ink, GlanceModifier.defaultWeight())
                    }
                }
            }
        }
    }

    @Composable
    private fun Control(icon: Int, action: androidx.glance.action.Action, bg: Color, tint: Color, modifier: GlanceModifier) {
        Box(
            modifier.height(44.dp).cornerRadius(14.dp).background(bg).clickable(action),
            contentAlignment = Alignment.Center,
        ) {
            Image(ImageProvider(icon), null, GlanceModifier.size(22.dp), colorFilter = ColorFilter.tint(ColorProvider(tint)))
        }
    }

    companion object {
        private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        private var watching = false

        private fun scaled(b: Bitmap, max: Int): Bitmap {
            val r = max.toFloat() / maxOf(b.width, b.height)
            return if (r >= 1f) b else Bitmap.createScaledBitmap(b, (b.width * r).toInt().coerceAtLeast(1), (b.height * r).toInt().coerceAtLeast(1), true)
        }

        /** Verre dépoli pour le widget : pochette très floutée, assombrie, puis un voile clair. */
        private fun frostBitmap(art: Bitmap?): Bitmap? {
            art ?: return null
            return runCatching {
                val tiny = Bitmap.createScaledBitmap(art, 10, 10, true)
                val out = Bitmap.createScaledBitmap(tiny, 280, 140, true).copy(Bitmap.Config.ARGB_8888, true)
                val c = android.graphics.Canvas(out)
                c.drawColor(android.graphics.Color.argb(105, 0, 0, 0))
                c.drawColor(android.graphics.Color.argb(26, 255, 255, 255))
                out
            }.getOrNull()
        }

        /** Flou bon marché : on réduit à quelques pixels puis on agrandit en lissant. */
        private fun blur(b: Bitmap): Bitmap {
            val tiny = Bitmap.createScaledBitmap(b, 12, 12, true)
            return Bitmap.createScaledBitmap(tiny, 120, 120, true)
        }

        /** Met le widget à jour quand le son ou l'état lecture/pause change. */
        @OptIn(FlowPreview::class)
        fun watch(context: Context) {
            if (watching) return
            watching = true
            val ctx = context.applicationContext
            scope.launch {
                Player.state
                    .map { Triple(it.track?.title to it.track?.artist, it.isPlaying, it.track?.art?.let { a -> System.identityHashCode(a) }) }
                    .distinctUntilChanged()
                    .debounce(150) // le nouveau son s'affiche plus vite sur les widgets (avant : 400 ms d'attente)
                    .collect {
                        runCatching { HushWidget().updateAll(ctx) }
                        runCatching { HushSquareWidget().updateAll(ctx) }
                        runCatching { HushDiscWidget().updateAll(ctx) }
                        runCatching { HushLockWidget().updateAll(ctx) }
                    }
            }
            // widget stats : mis à jour quand ton historique bouge
            scope.launch {
                History.entries
                    .map { it.size to (it.firstOrNull()?.lastPlayed ?: 0L) }
                    .distinctUntilChanged()
                    .debounce(3000)
                    .collect { runCatching { HushStatsWidget().updateAll(ctx) } }
            }
        }
    }
}

/** Widget carré : juste la pochette, avec lecture / pause par-dessus. */
class HushSquareWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        History.init(context)
        Player.start(context)
        val s = Player.state.value
        val art = s.track?.art?.let { b ->
            val r = 360f / maxOf(b.width, b.height)
            if (r >= 1f) b else Bitmap.createScaledBitmap(b, (b.width * r).toInt().coerceAtLeast(1), (b.height * r).toInt().coerceAtLeast(1), true)
        }
        val playing = s.isPlaying
        provideContent {
            Box(
                GlanceModifier.fillMaxSize().cornerRadius(26.dp).background(Color(0xFF0B0B10)).clickable(actionStartActivity<MainActivity>()),
                contentAlignment = Alignment.Center,
            ) {
                if (art != null) {
                    Image(ImageProvider(art), null, GlanceModifier.fillMaxSize(), contentScale = ContentScale.Crop)
                } else {
                    Image(ImageProvider(glowBitmap(null, 360, 360)), null, GlanceModifier.fillMaxSize(), contentScale = ContentScale.Crop)
                    Image(ImageProvider(R.drawable.ic_launcher_fg), null, GlanceModifier.fillMaxSize())
                }
                if (!Features.flags.value.flatStyle) Box(GlanceModifier.fillMaxSize().background(ImageProvider(R.drawable.widget_square_glass))) {}
                // sans son : la lumière de Hush plutôt qu'un fond noir
                Box(
                    GlanceModifier.size(54.dp).cornerRadius(27.dp).background(ImageProvider(R.drawable.widget_button))
                        .clickable(actionRunCallback<PlayPauseAction>()),
                    contentAlignment = Alignment.Center,
                ) {
                    Image(
                        ImageProvider(if (playing) R.drawable.ic_w_pause else R.drawable.ic_w_play), "Lecture",
                        GlanceModifier.size(28.dp), colorFilter = ColorFilter.tint(ColorProvider(Color.White)),
                    )
                }
            }
        }
    }
}

/** Widget « Disque » (récompense) : un vinyle rond avec ta pochette en étiquette, lecture / pause au centre. */
class HushDiscWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        History.init(context)
        Player.start(context)
        val s = Player.state.value
        val disc = discBitmap(s.track?.art)
        val playing = s.isPlaying
        provideContent {
            Box(GlanceModifier.fillMaxSize().clickable(actionStartActivity<MainActivity>()), contentAlignment = Alignment.Center) {
                Image(ImageProvider(disc), null, GlanceModifier.fillMaxSize(), contentScale = ContentScale.Fit)
                Box(
                    GlanceModifier.size(46.dp).cornerRadius(23.dp).background(Color(0xCC0E0E0E))
                        .clickable(actionRunCallback<PlayPauseAction>()),
                    contentAlignment = Alignment.Center,
                ) {
                    Image(
                        ImageProvider(if (playing) R.drawable.ic_w_pause else R.drawable.ic_w_play), "Lecture",
                        GlanceModifier.size(24.dp), colorFilter = ColorFilter.tint(ColorProvider(Color(0xFFF2F0EA))),
                    )
                }
            }
        }
    }

    /** Le disque dessiné en image : noir, quelques sillons, la pochette ronde au centre. */
    private fun discBitmap(art: Bitmap?): Bitmap {
        val n = 480
        val out = Bitmap.createBitmap(n, n, Bitmap.Config.ARGB_8888)
        val c = android.graphics.Canvas(out)
        val p = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG or android.graphics.Paint.FILTER_BITMAP_FLAG)
        val r = n / 2f
        p.color = 0xFF111111.toInt()
        c.drawCircle(r, r, r, p)
        p.style = android.graphics.Paint.Style.STROKE
        p.strokeWidth = 2f
        p.color = 0xFF262626.toInt()
        for (k in 0..5) c.drawCircle(r, r, r * (0.52f + k * 0.075f), p)
        p.style = android.graphics.Paint.Style.FILL
        val label = r * 0.44f
        if (art != null) {
            c.save()
            c.clipPath(android.graphics.Path().apply { addCircle(r, r, label, android.graphics.Path.Direction.CW) })
            c.drawBitmap(art, null, android.graphics.RectF(r - label, r - label, r + label, r + label), p)
            c.restore()
        } else {
            p.color = 0xFFC8432B.toInt()
            c.drawCircle(r, r, label, p)
        }
        return out
    }
}

class HushDiscReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = HushDiscWidget()
}

class HushSquareReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = HushSquareWidget()
}

class HushWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = HushWidget()
}

class PrevAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        kotlinx.coroutines.withContext(Dispatchers.Main) { if (Player.controller == null) { History.init(context); Player.start(context) }; Player.previous() }
    }
}

class NextAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        kotlinx.coroutines.withContext(Dispatchers.Main) { if (Player.controller == null) { History.init(context); Player.start(context) }; Player.next("widget") }
    }
}

class LikeAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        kotlinx.coroutines.withContext(Dispatchers.Main) {
            History.init(context); Player.start(context)
            val s = Player.state.value
            s.track?.let { com.theo.remote.ui.toggleHeart(s, it) }
            runCatching { HushWidget().updateAll(context) }
        }
    }
}

class PlayPauseAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        kotlinx.coroutines.withContext(Dispatchers.Main) { if (Player.controller == null) { History.init(context); Player.start(context) }; Player.playPause() }
    }
}

/** Widget stats : tes minutes du jour, ta série et le son de la semaine. */
class HushStatsWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        History.init(context); LastFm.init(context); StatsExclude.init(context)
        val ev = com.theo.remote.ui.buildEvents(History.entries.value, LastFm.scrobbles.value)
        val cal = java.util.Calendar.getInstance()
        fun dayStart(t: Long) = cal.apply {
            timeInMillis = t; set(java.util.Calendar.HOUR_OF_DAY, 0); set(java.util.Calendar.MINUTE, 0); set(java.util.Calendar.SECOND, 0); set(java.util.Calendar.MILLISECOND, 0)
        }.timeInMillis
        val day = 24L * 3600_000
        val today = dayStart(System.currentTimeMillis())
        val minutes = ev.filter { it.ts >= today }.sumOf { it.durMs } / 60_000
        val days = ev.map { dayStart(it.ts) }.toHashSet()
        var streak = 0
        var d = if (today in days) today else today - day
        while (d in days) { streak++; d -= day }
        val week = ev.filter { it.ts >= System.currentTimeMillis() - 7 * day }
        val topKey = week.groupingBy { it.key }.eachCount().maxByOrNull { it.value }?.key
        val top = week.lastOrNull { it.key == topKey }
        val goal = Features.flags.value.goalMin
        // fond aux couleurs du son de la semaine (sinon la lumière de Hush)
        val topArt = (top?.cover as? String)?.let { url -> runCatching {
            val req = coil.request.ImageRequest.Builder(context).data(url).size(160).allowHardware(false).build()
            (coil.Coil.imageLoader(context).execute(req).drawable as? android.graphics.drawable.BitmapDrawable)?.bitmap
        }.getOrNull() }
        val glow = glowBitmap(topArt, 420, 420)
        provideContent {
            Box(GlanceModifier.fillMaxSize().cornerRadius(26.dp)) {
            if (!Features.flags.value.flatStyle) Image(ImageProvider(glow), null, GlanceModifier.fillMaxSize(), contentScale = ContentScale.Crop)
            Column(
                GlanceModifier.fillMaxSize().then(if (Features.flags.value.flatStyle) GlanceModifier.background(Color(0xFF161616)) else GlanceModifier).padding(14.dp)
                    .clickable(actionStartActivity<MainActivity>()),
            ) {
                Text("AUJOURD'HUI", style = TextStyle(color = ColorProvider(Color(0x99FFFFFF)), fontSize = 10.sp, fontWeight = FontWeight.Bold))
                Text(
                    if (minutes >= 60) "${minutes / 60} h ${"%02d".format(minutes % 60)}" else "$minutes min",
                    style = TextStyle(color = ColorProvider(Color.White), fontSize = 32.sp, fontWeight = FontWeight.Bold),
                )
                if (goal > 0) Text(
                    if (minutes >= goal) "Objectif atteint ✓" else "Objectif : ${goal} min",
                    style = TextStyle(color = ColorProvider(Color(0xFFB9A6FF)), fontSize = 11.sp),
                )
                Spacer(GlanceModifier.height(6.dp))
                Text(
                    if (streak >= 1) "$streak jour${if (streak > 1) "s" else ""} d'affilée" else "Pas encore de musique aujourd'hui",
                    style = TextStyle(color = ColorProvider(Color.White), fontSize = 12.sp),
                )
                top?.let {
                    Spacer(GlanceModifier.height(4.dp))
                    Text("Son de la semaine : ${it.title}", style = TextStyle(color = ColorProvider(Color(0xBBFFFFFF)), fontSize = 11.sp), maxLines = 1)
                }
            }
            }
        }
    }
}

class HushStatsReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = HushStatsWidget()
}

/**
 * Fond des widgets (nouveau design) : une nuit profonde éclairée par deux grosses lumières floues
 * aux couleurs de la pochette, comme le fond du lecteur. Sans pochette : rouge et violet, comme l'icône.
 */
internal fun glowBitmap(art: Bitmap?, w: Int, h: Int): Bitmap {
    var a = 0xFFE0533D.toInt()
    var b = 0xFF6A2E9A.toInt()
    if (art != null) runCatching {
        val p = androidx.palette.graphics.Palette.from(art).maximumColorCount(16).generate()
        a = p.vibrantSwatch?.rgb ?: p.dominantSwatch?.rgb ?: a
        b = p.darkVibrantSwatch?.rgb ?: p.darkMutedSwatch?.rgb ?: p.mutedSwatch?.rgb ?: b
    }
    val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val c = android.graphics.Canvas(out)
    c.drawColor(0xFF0B0710.toInt())
    val p = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)
    fun blob(cx: Float, cy: Float, r: Float, color: Int, alpha: Int) {
        val solid = androidx.core.graphics.ColorUtils.setAlphaComponent(color, alpha)
        val clear = androidx.core.graphics.ColorUtils.setAlphaComponent(color, 0)
        p.shader = android.graphics.RadialGradient(cx, cy, r, intArrayOf(solid, androidx.core.graphics.ColorUtils.setAlphaComponent(color, alpha / 3), clear), floatArrayOf(0f, 0.55f, 1f), android.graphics.Shader.TileMode.CLAMP)
        c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), p)
    }
    val m = maxOf(w, h).toFloat()
    blob(w * 0.18f, h * 0.10f, m * 0.85f, a, 235)
    blob(w * 0.92f, h * 0.95f, m * 0.80f, b, 220)
    p.shader = null
    p.color = 0x38000000 // léger voile pour que le texte blanc reste lisible
    c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), p)
    return out
}
