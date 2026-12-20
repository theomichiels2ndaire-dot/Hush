package com.theo.remote

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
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

/**
 * Widget d'écran d'accueil : pochette floutée en fond (verre), la pochette nette, le son, et les commandes.
 * Le son est lu en direct (pas une seule fois à la création du widget) : la pochette suit chaque changement.
 */
class HushWidget : GlanceAppWidget() {

    // taille exacte : le fond « Studio » est dessiné pile à la taille du widget
    override val sizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        History.init(context)
        Player.start(context)
        provideContent {
            // en direct : chaque changement de son ou de lecture redessine le widget
            val s by Player.state.collectAsState()
            val flags by Features.flags.collectAsState()
            val likes by History.likes.collectAsState()
            val art = s.track?.art
            val style = flags.widgetStyle
            val light = style == "clair"
            val cover = remember(art) { art?.let { scaled(it, 300) } }
            val accent = remember(art) { accentOf(art) }
            val backdrop = remember(art, style) { backdrop(art, style, accent) }
            val liked = s.track?.let { t -> s.appLiked ?: likes.let { History.isLiked(t.title, t.artist) } } ?: false
            if (style == "studio") {
                val size = LocalSize.current
                val density = androidx.glance.LocalContext.current.resources.displayMetrics.density
                val bg = remember(art, size) { StudioWidgetArt.render(art, size.width.value, size.height.value, density) }
                Studio(s.track?.title, s.track?.artist, s.isPlaying, liked, bg, accent)
            } else if (style == "liquide") {
                val bg = remember(art) { LiquidWidgetArt.background(art) }
                Liquid(s.track?.title, s.track?.artist, s.isPlaying, liked, cover, bg, accent)
            } else Content(s.track?.title, s.track?.artist, s.isPlaying, liked, cover, backdrop, light, accent)
        }
    }

    @Composable
    private fun Content(title: String?, artist: String?, playing: Boolean, liked: Boolean, cover: Bitmap?, backdrop: Bitmap, light: Boolean, accent: Int) {
        val size = LocalSize.current
        val wide = size.width >= 250.dp
        val tall = size.height >= 160.dp
        val ink = if (light) Color(0xFF0B0C10) else Color(0xFFF7F7F9)
        val sub = if (light) Color(0xFF0B0C10).copy(alpha = 0.58f) else Color.White.copy(alpha = 0.66f)
        val faint = if (light) Color.Black.copy(alpha = 0.06f) else Color.White.copy(alpha = 0.12f)
        val acc = Color(accent)
        Box(GlanceModifier.fillMaxSize().cornerRadius(28.dp).clickable(actionStartActivity<MainActivity>())) {
            Image(ImageProvider(backdrop), null, GlanceModifier.fillMaxSize(), contentScale = ContentScale.FillBounds)
            if (tall) {
                // grand widget : grande pochette en haut à gauche, le son à côté, les commandes en bas sur toute la largeur
                Column(GlanceModifier.fillMaxSize().padding(16.dp)) {
                    Row(GlanceModifier.fillMaxWidth().defaultWeight(), verticalAlignment = Alignment.CenterVertically) {
                        CoverTile(cover, 92.dp, faint)
                        Spacer(GlanceModifier.width(14.dp))
                        Column(GlanceModifier.defaultWeight()) {
                            NowLabel(playing, acc, sub)
                            Spacer(GlanceModifier.height(4.dp))
                            Text(title ?: "Hush", maxLines = 2, style = TextStyle(color = ColorProvider(ink), fontSize = 19.sp, fontWeight = FontWeight.Bold))
                            Text(artist ?: "Lance un son", maxLines = 1, style = TextStyle(color = ColorProvider(sub), fontSize = 14.sp))
                        }
                    }
                    Spacer(GlanceModifier.height(12.dp))
                    Controls(title != null, playing, liked, ink, sub, faint, acc, light, big = true)
                }
            } else {
                Row(GlanceModifier.fillMaxSize().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    CoverTile(cover, if (wide) 92.dp else 66.dp, faint)
                    Spacer(GlanceModifier.width(12.dp))
                    Column(GlanceModifier.defaultWeight()) {
                        if (wide) { NowLabel(playing, acc, sub); Spacer(GlanceModifier.height(2.dp)) }
                        Text(title ?: "Hush", maxLines = 1, style = TextStyle(color = ColorProvider(ink), fontSize = if (wide) 17.sp else 15.sp, fontWeight = FontWeight.Bold))
                        Text(artist ?: "Lance un son", maxLines = 1, style = TextStyle(color = ColorProvider(sub), fontSize = if (wide) 13.sp else 12.sp))
                        Spacer(GlanceModifier.height(if (wide) 8.dp else 6.dp))
                        Controls(wide && title != null, playing, liked, ink, sub, faint, acc, light, big = false)
                    }
                }
            }
        }
    }

    /**
     * Style « Liquide » (façon Orbite) : la pochette très floutée remplit tout le widget,
     * et les boutons sont des gouttes de verre liquide posées dessus.
     */
    @Composable
    private fun Liquid(title: String?, artist: String?, playing: Boolean, liked: Boolean, cover: Bitmap?, bg: Bitmap, accent: Int) {
        val size = LocalSize.current
        val wide = size.width >= 250.dp
        val tall = size.height >= 160.dp
        val ink = Color(0xFFFFFFFF)
        val sub = Color.White.copy(alpha = 0.72f)
        Box(GlanceModifier.fillMaxSize().cornerRadius(30.dp).clickable(actionStartActivity<MainActivity>())) {
            Image(ImageProvider(bg), null, GlanceModifier.fillMaxSize(), contentScale = ContentScale.Crop)
            Image(ImageProvider(LiquidWidgetArt.rim()), null, GlanceModifier.fillMaxSize(), contentScale = ContentScale.FillBounds)
            Column(GlanceModifier.fillMaxSize().padding(if (tall) 16.dp else 12.dp)) {
                Row(GlanceModifier.fillMaxWidth().defaultWeight(), verticalAlignment = Alignment.CenterVertically) {
                    val c = if (tall) 84.dp else if (wide) 64.dp else 52.dp
                    Box(GlanceModifier.size(c).cornerRadius(16.dp).background(Color.White.copy(alpha = 0.18f)).padding(1.dp)) {
                        if (cover != null) Image(ImageProvider(cover), null, GlanceModifier.fillMaxSize().cornerRadius(15.dp), contentScale = ContentScale.Crop)
                        else Image(ImageProvider(R.drawable.ic_launcher_fg), null, GlanceModifier.fillMaxSize())
                    }
                    Spacer(GlanceModifier.width(12.dp))
                    Column(GlanceModifier.defaultWeight()) {
                        Text(title ?: "Hush", maxLines = if (tall) 2 else 1, style = TextStyle(color = ColorProvider(ink), fontSize = if (tall) 18.sp else 15.sp, fontWeight = FontWeight.Bold))
                        Text(artist ?: "Lance un son", maxLines = 1, style = TextStyle(color = ColorProvider(sub), fontSize = if (tall) 14.sp else 12.sp))
                    }
                }
                Spacer(GlanceModifier.height(if (tall) 12.dp else 8.dp))
                val b = if (tall) 50.dp else 40.dp
                Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    if (wide && title != null) {
                        GlassTap(R.drawable.ic_w_heart, actionRunCallback<LikeAction>(), if (liked) Color(accent) else ink, b, false)
                        Spacer(GlanceModifier.defaultWeight())
                    }
                    GlassTap(R.drawable.ic_w_prev, actionRunCallback<PrevAction>(), ink, b, false)
                    Spacer(GlanceModifier.defaultWeight())
                    GlassTap(if (playing) R.drawable.ic_w_pause else R.drawable.ic_w_play, actionRunCallback<PlayPauseAction>(), Color(0xFF0B0B0F), b * 1.18f, true)
                    Spacer(GlanceModifier.defaultWeight())
                    GlassTap(R.drawable.ic_w_next, actionRunCallback<NextAction>(), ink, b, false)
                }
            }
        }
    }

    /**
     * Style « Studio » (façon Apple Music) : fond aux couleurs de la pochette, pochette nette avec son ombre
     * (tout ça dessiné dans le fond), titre en gras, et des commandes simples avec un bouton lecture blanc.
     */
    @Composable
    private fun Studio(title: String?, artist: String?, playing: Boolean, liked: Boolean, bg: Bitmap, accent: Int) {
        val size = LocalSize.current
        val hDp = size.height.value
        val tall = StudioWidgetArt.tall(hDp)
        val wide = size.width >= 250.dp
        val cs = StudioWidgetArt.cover(hDp).dp
        val pad = StudioWidgetArt.PAD.dp
        val white = Color.White
        val sub = Color.White.copy(alpha = 0.68f)
        Box(GlanceModifier.fillMaxSize().cornerRadius(StudioWidgetArt.RADIUS.dp).clickable(actionStartActivity<MainActivity>())) {
            Image(ImageProvider(bg), null, GlanceModifier.fillMaxSize(), contentScale = ContentScale.FillBounds)
            if (tall) {
                Column(GlanceModifier.fillMaxSize().padding(pad)) {
                    Row(GlanceModifier.fillMaxWidth().height(cs), verticalAlignment = Alignment.CenterVertically) {
                        Spacer(GlanceModifier.width(cs + StudioWidgetArt.GAP.dp))
                        StudioText(title, artist, white, sub, 17.sp, GlanceModifier.defaultWeight())
                    }
                    Spacer(GlanceModifier.defaultWeight())
                    StudioControls(wide, playing, liked, accent, 50.dp, spread = true)
                }
            } else {
                Row(GlanceModifier.fillMaxSize().padding(pad)) {
                    Spacer(GlanceModifier.width(cs + StudioWidgetArt.GAP.dp))
                    Column(GlanceModifier.defaultWeight().fillMaxSize()) {
                        StudioText(title, artist, white, sub, if (wide) 16.sp else 14.sp, GlanceModifier.fillMaxWidth())
                        Spacer(GlanceModifier.defaultWeight())
                        StudioControls(wide, playing, liked, accent, if (wide) 42.dp else 36.dp, spread = false)
                    }
                }
            }
        }
    }

    @Composable
    private fun StudioText(title: String?, artist: String?, white: Color, sub: Color, size: androidx.compose.ui.unit.TextUnit, modifier: GlanceModifier) {
        Column(modifier) {
            Text(title ?: "Hush", maxLines = 1, style = TextStyle(color = ColorProvider(white), fontSize = size, fontWeight = FontWeight.Bold))
            Spacer(GlanceModifier.height(2.dp))
            Text(artist ?: "Rien en lecture", maxLines = 1, style = TextStyle(color = ColorProvider(sub), fontSize = (size.value - 3f).sp, fontWeight = FontWeight.Medium))
        }
    }

    /** Précédent, lecture (rond blanc), suivant ; le cœur à droite quand il y a la place. */
    @Composable
    private fun StudioControls(heart: Boolean, playing: Boolean, liked: Boolean, accent: Int, h: androidx.compose.ui.unit.Dp, spread: Boolean) {
        val icon = h * 0.5f
        Row(GlanceModifier.fillMaxWidth().height(h), verticalAlignment = Alignment.CenterVertically) {
            val prev = @Composable { m: GlanceModifier -> IconTap(R.drawable.ic_w_prev, actionRunCallback<PrevAction>(), Color.White, h, m, icon) }
            val next = @Composable { m: GlanceModifier -> IconTap(R.drawable.ic_w_next, actionRunCallback<NextAction>(), Color.White, h, m, icon) }
            val play = @Composable {
                Box(
                    GlanceModifier.size(h).cornerRadius(h / 2).background(Color.White).clickable(actionRunCallback<PlayPauseAction>()),
                    contentAlignment = Alignment.Center,
                ) {
                    Image(
                        ImageProvider(if (playing) R.drawable.ic_w_pause else R.drawable.ic_w_play), if (playing) "Pause" else "Lecture",
                        GlanceModifier.size(h * 0.48f), colorFilter = ColorFilter.tint(ColorProvider(Color(0xFF111114))),
                    )
                }
            }
            if (spread) {
                // grand widget : les commandes réparties sur toute la largeur
                if (heart) IconTap(R.drawable.ic_w_heart, actionRunCallback<LikeAction>(), if (liked) Color(accent) else Color.White.copy(alpha = 0.6f), h, GlanceModifier.defaultWeight(), icon * 0.9f)
                prev(GlanceModifier.defaultWeight())
                Box(GlanceModifier.defaultWeight(), contentAlignment = Alignment.Center) { play() }
                next(GlanceModifier.defaultWeight())
                if (heart) Spacer(GlanceModifier.defaultWeight())
            } else {
                prev(GlanceModifier.width(h))
                Spacer(GlanceModifier.width(6.dp))
                play()
                Spacer(GlanceModifier.width(6.dp))
                next(GlanceModifier.width(h))
                Spacer(GlanceModifier.defaultWeight())
                if (heart) IconTap(R.drawable.ic_w_heart, actionRunCallback<LikeAction>(), if (liked) Color(accent) else Color.White.copy(alpha = 0.6f), h, GlanceModifier.width(h), icon * 0.9f)
            }
        }
    }

    /** Une goutte de verre liquide (lecture : verre « lait » blanc), avec son icône. */
    @Composable
    private fun GlassTap(icon: Int, action: androidx.glance.action.Action, tint: Color, d: androidx.compose.ui.unit.Dp, milky: Boolean) {
        Box(GlanceModifier.size(d).clickable(action), contentAlignment = Alignment.Center) {
            Image(ImageProvider(LiquidWidgetArt.drop(milky)), null, GlanceModifier.fillMaxSize(), contentScale = ContentScale.Fit)
            Image(ImageProvider(icon), null, GlanceModifier.size(d * 0.46f), colorFilter = ColorFilter.tint(ColorProvider(tint)))
        }
    }

    /** La pochette nette, avec un fin liseré clair (comme une carte posée sur le verre). */
    @Composable
    private fun CoverTile(cover: Bitmap?, size: androidx.compose.ui.unit.Dp, faint: Color) {
        Box(GlanceModifier.size(size).cornerRadius(20.dp).background(faint).padding(1.dp), contentAlignment = Alignment.Center) {
            if (cover != null) {
                Image(ImageProvider(cover), null, GlanceModifier.fillMaxSize().cornerRadius(19.dp), contentScale = ContentScale.Crop)
            } else {
                Image(ImageProvider(R.drawable.ic_launcher_fg), null, GlanceModifier.fillMaxSize())
            }
        }
    }

    /** « En lecture » avec un point de la couleur de la pochette (ou « En pause »). */
    @Composable
    private fun NowLabel(playing: Boolean, acc: Color, sub: Color) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(GlanceModifier.size(7.dp).cornerRadius(4.dp).background(if (playing) acc else sub)) {}
            Spacer(GlanceModifier.width(6.dp))
            Text(if (playing) "EN LECTURE" else "EN PAUSE", style = TextStyle(color = ColorProvider(sub), fontSize = 10.sp, fontWeight = FontWeight.Bold))
        }
    }

    /** Cœur, précédent, lecture (rond, couleur de la pochette), suivant. */
    @Composable
    private fun Controls(heart: Boolean, playing: Boolean, liked: Boolean, ink: Color, sub: Color, faint: Color, acc: Color, light: Boolean, big: Boolean) {
        val h = if (big) 52.dp else 42.dp
        Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            if (heart) {
                IconTap(R.drawable.ic_w_heart, actionRunCallback<LikeAction>(), if (liked) acc else sub, h, GlanceModifier.defaultWeight(), 22.dp)
            }
            IconTap(R.drawable.ic_w_prev, actionRunCallback<PrevAction>(), ink, h, GlanceModifier.defaultWeight(), 24.dp)
            Box(GlanceModifier.defaultWeight(), contentAlignment = Alignment.Center) {
                Box(
                    GlanceModifier.size(h).cornerRadius(h / 2).background(if (light) Color(0xFF0B0C10) else acc)
                        .clickable(actionRunCallback<PlayPauseAction>()),
                    contentAlignment = Alignment.Center,
                ) {
                    Image(
                        ImageProvider(if (playing) R.drawable.ic_w_pause else R.drawable.ic_w_play), if (playing) "Pause" else "Lecture",
                        GlanceModifier.size(if (big) 26.dp else 22.dp), colorFilter = ColorFilter.tint(ColorProvider(if (light) Color.White else Color(0xFF0B0C10))),
                    )
                }
            }
            IconTap(R.drawable.ic_w_next, actionRunCallback<NextAction>(), ink, h, GlanceModifier.defaultWeight(), 24.dp)
        }
    }

    @Composable
    private fun IconTap(icon: Int, action: androidx.glance.action.Action, tint: Color, h: androidx.compose.ui.unit.Dp, modifier: GlanceModifier, iconSize: androidx.compose.ui.unit.Dp) {
        Box(modifier.height(h).cornerRadius(h / 2).clickable(action), contentAlignment = Alignment.Center) {
            Image(ImageProvider(icon), null, GlanceModifier.size(iconSize), colorFilter = ColorFilter.tint(ColorProvider(tint)))
        }
    }

    companion object {
        private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        private var watching = false

        private fun scaled(b: Bitmap, max: Int): Bitmap {
            val r = max.toFloat() / maxOf(b.width, b.height)
            return if (r >= 1f) b else Bitmap.createScaledBitmap(b, (b.width * r).toInt().coerceAtLeast(1), (b.height * r).toInt().coerceAtLeast(1), true)
        }

        /** La couleur de la pochette (la plus vive, éclaircie pour bien ressortir sur le verre sombre). */
        internal fun accentOf(art: Bitmap?): Int {
            art ?: return 0xFFF2F2F5.toInt()
            return runCatching {
                val tiny = Bitmap.createScaledBitmap(art, 6, 6, true)
                var best = 0; var bestScore = -1f
                val hsv = FloatArray(3)
                for (x in 0 until 6) for (y in 0 until 6) {
                    val c = tiny.getPixel(x, y)
                    android.graphics.Color.colorToHSV(c, hsv)
                    val score = hsv[1] * (0.4f + hsv[2])
                    if (score > bestScore) { bestScore = score; best = c }
                }
                android.graphics.Color.colorToHSV(best, hsv)
                if (hsv[1] < 0.18f) return@runCatching 0xFFF2F2F5.toInt()
                hsv[1] = hsv[1].coerceIn(0.35f, 0.7f)
                hsv[2] = hsv[2].coerceAtLeast(0.92f)
                android.graphics.Color.HSVToColor(hsv)
            }.getOrDefault(0xFFF2F2F5.toInt())
        }

        /**
         * Le fond du widget, dessiné en image : la pochette très floutée (verre), assombrie de gauche à droite,
         * une lueur de la couleur de la pochette, et un reflet clair en haut. Noir / Clair : uni avec une lueur discrète.
         */
        internal fun backdrop(art: Bitmap?, style: String, accent: Int): Bitmap {
            val w = 520; val h = 260
            val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            val c = android.graphics.Canvas(out)
            val p = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG or android.graphics.Paint.FILTER_BITMAP_FLAG)
            val light = style == "clair"
            if (art != null && (style == "givre" || style == "pochette")) {
                // flou en deux passes (petit puis moyen) : plus doux qu'un simple agrandissement
                val t1 = Bitmap.createScaledBitmap(art, 8, 8, true)
                val t2 = Bitmap.createScaledBitmap(t1, 40, 20, true)
                c.drawBitmap(t2, null, android.graphics.RectF(-30f, -30f, w + 30f, h + 30f), p)
                p.shader = android.graphics.LinearGradient(0f, 0f, w.toFloat(), 0f,
                    intArrayOf(0x8C000000.toInt(), 0xB0000000.toInt()), null, android.graphics.Shader.TileMode.CLAMP)
                c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), p)
            } else {
                c.drawColor(if (light) 0xFFF3F4F6.toInt() else 0xFF0C0D11.toInt())
            }
            // lueur de la couleur de la pochette, en bas à gauche
            if (art != null) {
                val a = if (light) 0x30 else 0x55
                val glow = (accent and 0x00FFFFFF) or (a shl 24)
                p.shader = android.graphics.RadialGradient(w * 0.12f, h * 1.0f, h * 1.3f, intArrayOf(glow, accent and 0x00FFFFFF), null, android.graphics.Shader.TileMode.CLAMP)
                c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), p)
            }
            // reflet du verre : un voile clair qui descend du haut, et un fin liseré
            p.shader = android.graphics.LinearGradient(0f, 0f, 0f, h * 0.55f,
                intArrayOf(if (light) 0x40FFFFFF else 0x1FFFFFFF, 0x00FFFFFF), null, android.graphics.Shader.TileMode.CLAMP)
            c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), p)
            p.shader = null
            p.style = android.graphics.Paint.Style.STROKE
            p.strokeWidth = 2.5f
            p.color = if (light) 0x14000000 else 0x26FFFFFF
            c.drawRoundRect(android.graphics.RectF(1.5f, 1.5f, w - 1.5f, h - 1.5f), 56f, 56f, p)
            return out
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
        provideContent {
            val s by Player.state.collectAsState()
            val art = remember(s.track?.art) { s.track?.art?.let { b ->
                val r = 360f / maxOf(b.width, b.height)
                if (r >= 1f) b else Bitmap.createScaledBitmap(b, (b.width * r).toInt().coerceAtLeast(1), (b.height * r).toInt().coerceAtLeast(1), true)
            } }
            val playing = s.isPlaying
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
        provideContent {
            val s by Player.state.collectAsState()
            val disc = remember(s.track?.art) { discBitmap(s.track?.art) }
            val playing = s.isPlaying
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
