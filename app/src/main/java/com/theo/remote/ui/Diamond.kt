package com.theo.remote.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.toArgb
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import com.theo.remote.Ratings
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin

// ---------------------------------------------------------------- diamant (6e étoile)
//
// Un son MASTERCLASS (en diamant) brille partout où il apparaît : cadre de cristal taillé rose et violet
// (facettes qui s'allument quand la lumière passe), double liseré néon, halo, étincelles, titre qui scintille.

val DiaA = Color(0xFFEE7BEA)   // rose cristal
val DiaB = Color(0xFF9B74FF)   // violet cristal
private val CrysPink = Color(0xFFE45FD8)
private val CrysViolet = Color(0xFF7D55E6)
private val CrysDeep = Color(0xFF1A0826)
private val Neon = Color(0xFFFF8CF2)

/** Les reflets du cristal : roses, lilas, violets, blanc. */
private val Fire = listOf(
    Color(0xFFFFC4F5), Color.White, Color(0xFFE77BF0), Color(0xFFB98CFF),
    Color(0xFF8E5BEA), Color(0xFFFFE3FA), Color(0xFFC45FE0), Color(0xFFFFC4F5),
)

/** Le son est-il en diamant ? */
@Composable
fun isDiamond(title: String?, artist: String?): Boolean {
    if (title.isNullOrBlank()) return false
    val items by Ratings.items.collectAsState()
    return remember(items, title, artist) { Ratings.track(title, artist.orEmpty())?.diamond == true }
}

/** Horloge en secondes, lue seulement au dessin (pas de recomposition à chaque image). */
@Composable
private fun rememberDiaClock(): State<Float> {
    val s = remember { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) {
        val t0 = withFrameNanos { it }
        while (true) withFrameNanos { s.floatValue = (it - t0) / 1_000_000_000f }
    }
    return s
}

/** Petite étoile à 4 branches (l'éclat d'un diamant), avec un halo. */
private fun DrawScope.sparkle(c: Offset, len: Float, a: Float, rot: Float = 0f) {
    if (a <= 0.01f || len <= 0f) return
    val q = len * 0.16f
    val p = Path()
    for (i in 0 until 8) {
        val ang = rot + i * (PI.toFloat() / 4f)
        val r = if (i % 2 == 0) len else q
        val x = c.x + cos(ang) * r; val y = c.y + sin(ang) * r
        if (i == 0) p.moveTo(x, y) else p.lineTo(x, y)
    }
    p.close()
    drawCircle(DiaA.copy(alpha = a * 0.22f), len * 0.55f, c)
    drawCircle(Color.White.copy(alpha = a * 0.35f), len * 0.22f, c)
    drawPath(p, Color.White.copy(alpha = a))
}

/** Pseudo-hasard stable (même graine = même valeur). */
private fun hash(n: Int): Float {
    var x = n * 374761393 + 668265263
    x = (x xor (x ushr 13)) * 1274126177
    return ((x xor (x ushr 16)) and 0xFFFF) / 65535f
}

/** Le point du bord d'un rectangle (w × h, coins arrondis ignorés) pour une distance le long du tour. */
private fun perimeterPoint(w: Float, h: Float, d: Float): Offset {
    val per = 2 * (w + h)
    var x = ((d % per) + per) % per
    if (x < w) return Offset(x, 0f); x -= w
    if (x < h) return Offset(w, x); x -= h
    if (x < w) return Offset(w - x, h); x -= w
    return Offset(0f, h - x)
}

// ---------------------------------------------------------------- diamant réaliste

/** Diamant réaliste (option) : blanc, argent et feux arc-en-ciel au lieu du cristal rose. */
private val realOn: Boolean get() = com.theo.remote.Features.flags.value.diamondReal

/**
 * L'inclinaison du téléphone : les reflets du diamant bougent quand on le tourne dans la main,
 * comme une vraie pierre. Le capteur ne tourne que tant qu'un diamant est à l'écran.
 */
internal object DiaTilt : android.hardware.SensorEventListener {
    val x = mutableFloatStateOf(0f)
    val y = mutableFloatStateOf(0.75f)
    private var users = 0
    private var sm: android.hardware.SensorManager? = null
    fun acquire(ctx: android.content.Context) {
        if (users++ > 0) return
        sm = ctx.getSystemService(android.hardware.SensorManager::class.java)
        val s = sm?.getDefaultSensor(android.hardware.Sensor.TYPE_GRAVITY) ?: sm?.getDefaultSensor(android.hardware.Sensor.TYPE_ACCELEROMETER)
        if (s != null) runCatching { sm?.registerListener(this, s, android.hardware.SensorManager.SENSOR_DELAY_GAME) }
    }
    fun release() {
        if (--users > 0) return
        users = 0
        runCatching { sm?.unregisterListener(this) }
    }
    override fun onSensorChanged(e: android.hardware.SensorEvent) {
        // lissé, pour que les reflets glissent au lieu de trembler
        val nx = (e.values[0] / 9.81f).coerceIn(-1f, 1f)
        val ny = (e.values[1] / 9.81f).coerceIn(-1f, 1f)
        x.floatValue += (nx - x.floatValue) * 0.12f
        y.floatValue += (ny - y.floatValue) * 0.12f
    }
    override fun onAccuracyChanged(s: android.hardware.Sensor?, a: Int) {}
}

@Composable
private fun rememberTilt(): DiaTilt {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    androidx.compose.runtime.DisposableEffect(Unit) {
        DiaTilt.acquire(ctx)
        onDispose { DiaTilt.release() }
    }
    return DiaTilt
}

/** D'où vient la lumière (en radians) : l'inclinaison du téléphone, plus une très lente dérive. */
private fun lightAngle(t: Float): Float =
    -2.2f + DiaTilt.x.floatValue * 2.6f + (DiaTilt.y.floatValue - 0.75f) * 1.8f + t * 0.12f

/** Une couleur de l'arc-en-ciel (les « feux » d'un diamant), douce. */
private fun spectral(h: Float, sat: Float = 0.5f): Color = Color.hsv((((h % 1f) + 1f) % 1f) * 360f, sat, 1f)

/** L'éclat d'un vrai diamant : quatre rayons fins et longs, quatre plus courts en biais, un cœur blanc, un halo irisé. */
private fun DrawScope.flare(c: Offset, len: Float, a: Float, rot: Float, hue: Float) {
    if (a <= 0.01f || len <= 0f) return
    drawCircle(
        Brush.radialGradient(listOf(spectral(hue, 0.35f).copy(alpha = a * 0.35f), Color.Transparent), center = c, radius = len * 0.42f),
        radius = len * 0.42f, center = c,
    )
    for (k in 0 until 4) {
        val ang = rot + k * (PI.toFloat() / 2f)
        val e = Offset(c.x + cos(ang) * len, c.y + sin(ang) * len)
        drawLine(Brush.linearGradient(listOf(Color.White.copy(alpha = a), Color.Transparent), start = c, end = e), c, e, strokeWidth = max(1f, len * 0.055f), cap = StrokeCap.Round)
    }
    for (k in 0 until 4) {
        val ang = rot + PI.toFloat() / 4f + k * (PI.toFloat() / 2f)
        val e = Offset(c.x + cos(ang) * len * 0.42f, c.y + sin(ang) * len * 0.42f)
        drawLine(Brush.linearGradient(listOf(Color.White.copy(alpha = a * 0.7f), Color.Transparent), start = c, end = e), c, e, strokeWidth = max(0.8f, len * 0.035f), cap = StrokeCap.Round)
    }
    drawCircle(Color.White.copy(alpha = a), len * 0.075f, c)
}

// ---------------------------------------------------------------- l'icône

/** Le diamant : éteint (contour) ou allumé (facettes qui captent la lumière, feux, éclat). */
@Composable
fun DiamondIcon(size: Dp, lit: Boolean) {
    val clock = rememberDiaClock()
    val real = com.theo.remote.Features.flags.collectAsState().value.diamondReal
    if (real && lit) rememberTilt()
    Canvas(Modifier.size(size)) {
        val w = this.size.width; val h = this.size.height
        fun o(x: Float, y: Float) = Offset(w * x, h * y)
        // taille brillant vu de profil : table, couronne, rondiste, pavillon
        val tl = o(0.26f, 0.16f); val tm = o(0.5f, 0.16f); val tr = o(0.74f, 0.16f)
        val g0 = o(0.03f, 0.40f); val g1 = o(0.33f, 0.40f); val g2 = o(0.67f, 0.40f); val g3 = o(0.97f, 0.40f)
        val bot = o(0.5f, 0.93f)
        val outline = Path().apply { moveTo(tl.x, tl.y); lineTo(tr.x, tr.y); lineTo(g3.x, g3.y); lineTo(bot.x, bot.y); lineTo(g0.x, g0.y); close() }
        if (!lit) {
            drawPath(outline, Color.White.copy(alpha = 0.35f), style = Stroke(w * 0.06f, join = StrokeJoin.Round))
            return@Canvas
        }
        val t = clock.value
        fun tri(a: Offset, b: Offset, c: Offset) = Path().apply { moveTo(a.x, a.y); lineTo(b.x, b.y); lineTo(c.x, c.y); close() }
        // chaque facette a sa teinte de base, puis la lumière passe dessus l'une après l'autre
        val facets = listOf(
            tri(tl, g0, g1) to 0.78f, tri(tl, g1, tm) to 0.95f, tri(tm, g1, g2) to 1f, tri(tm, g2, tr) to 0.9f, tri(tr, g2, g3) to 0.72f,
            tri(g0, g1, bot) to 0.62f, tri(g1, g2, bot) to 0.85f, tri(g2, g3, bot) to 0.55f,
        )
        if (real) {
            // vrai diamant : du blanc, de l'argent et du presque noir, et des feux arc-en-ciel qui bougent avec la lumière
            val la = lightAngle(t)
            drawPath(outline, Brush.linearGradient(listOf(Color(0xFFF2F6FB), Color(0xFFB9C3D0), Color(0xFFFFFFFF), Color(0xFF8D98A8)), start = o(0f, 0f), end = o(1f, 1f)))
            facets.forEachIndexed { i, (p, base) ->
                val d = sin(la * 1.3f + i * 1.7f) * 0.5f + 0.5f
                val shade = (1f - base) * 0.85f * (1f - d)
                drawPath(p, Color(0xFF141A24).copy(alpha = shade.coerceIn(0f, 0.8f)))
                val flash = d.pow(8)
                drawPath(p, Color.White.copy(alpha = flash * 0.85f))
                val fire = (d.pow(3) - flash).coerceAtLeast(0f)
                drawPath(p, spectral(i * 0.13f + la * 0.2f, 0.55f).copy(alpha = fire * 0.6f))
            }
        } else {
        val sx = -w + ((t / 2.4f) % 1f) * w * 3f
        val fire = Brush.linearGradient(Fire, start = Offset(sx, 0f), end = Offset(sx + w, h), tileMode = TileMode.Mirror)
        drawPath(outline, fire)
        facets.forEachIndexed { i, (p, base) ->
            val wave = (sin(t * 3.2f - i * 0.8f) * 0.5f + 0.5f).pow(3)
            drawPath(p, Color(0xFF3B1450).copy(alpha = (1f - base) * 0.55f))
            drawPath(p, Color.White.copy(alpha = wave * 0.55f))
        }
        }
        // arêtes fines
        val edge = Color.White.copy(alpha = 0.7f); val sw = w * 0.03f
        drawLine(edge, g0, g3, sw)
        listOf(tl to g1, g1 to tm, tm to g2, g2 to tr, g1 to bot, g2 to bot).forEach { (a, b) -> drawLine(edge.copy(alpha = 0.45f), a, b, sw * 0.8f) }
        drawPath(outline, Color.White.copy(alpha = 0.9f), style = Stroke(sw, join = StrokeJoin.Round))
        // un éclat sur l'arête haute, de temps en temps
        val a = ((sin(t * 2.1f) - 0.55f) / 0.45f).coerceIn(0f, 1f)
        if (real) flare(o(0.72f, 0.2f), w * 0.34f * (0.6f + a * 0.4f), a, rot = 0.2f, hue = t * 0.1f)
        else sparkle(o(0.72f, 0.2f), w * 0.26f * (0.6f + a * 0.4f), a, rot = t * 0.6f)
    }
}

// ---------------------------------------------------------------- cadre / pochette / ligne

/**
 * Son en diamant : rien si le son n'est pas en diamant.
 * [row] : cadre autour de toute la ligne, fond glacé, étincelles qui courent sur le bord.
 * [glint] : pochette taillée comme une pierre (facettes, éclat qui balaie, étincelles).
 */
fun Modifier.diamondFrame(
    title: String?, artist: String?, radius: Dp,
    row: Boolean = false, glint: Boolean = false,
): Modifier = composed {
    if (!isDiamond(title, artist)) this else this.gem(radius, row, glint)
}

/**
 * L'effet MASTERCLASS lui-même, sans condition : un cadre de cristal taillé (facettes triangulaires roses
 * et violettes qui s'allument quand la lumière fait le tour), un liseré clair dehors, un double liseré néon
 * dedans, un halo rose, et des étincelles. [row] = autour d'une ligne de liste (fond teinté) ;
 * [glint] = sur une pochette (un éclat la balaie) ; [band] = épaisseur du cristal imposée.
 */
fun Modifier.gem(radius: Dp, row: Boolean = false, glint: Boolean = false, band: Dp? = null): Modifier = composed {
    if (com.theo.remote.Features.flags.collectAsState().value.diamondReal) {
        // réaliste : la pochette taillée dans le cristal ; une ligne de liste ou la plaque : un fin liseré de cristal
        return@composed when {
            row || band != null -> this.gemLine(radius)
            android.os.Build.VERSION.SDK_INT >= 33 -> this.gemCrystal(radius)
            else -> this.gemReal(radius, row, glint, band)
        }
    }
    val clock = rememberDiaClock()
    this.drawWithCache {
        val w = size.width; val h = size.height; val m = min(w, h)
        val r = min(radius.toPx(), m / 2f)
        val bw = band?.toPx() ?: when {
            row -> 4.dp.toPx()
            glint -> max(4.dp.toPx(), m * 0.048f)
            else -> max(3.dp.toPx(), m * 0.04f)
        }
        val flen = if (row || band != null) max(8.dp.toPx(), bw * 2.2f) else max(7.dp.toPx(), bw * 1.3f)
        val ir = max(2f, r - bw)
        val cr = CornerRadius(r)
        val cx = w / 2f; val cy = h / 2f

        // ---- les facettes : points le long du bord extérieur, et du bord intérieur décalés d'un demi-pas
        val outerP = android.graphics.Path().apply { addRoundRect(0f, 0f, w, h, r, r, android.graphics.Path.Direction.CW) }
        val innerP = android.graphics.Path().apply { addRoundRect(bw, bw, w - bw, h - bw, ir, ir, android.graphics.Path.Direction.CW) }
        val mo = android.graphics.PathMeasure(outerP, true)
        val mi = android.graphics.PathMeasure(innerP, true)
        val n = max(12, (mo.length / flen).toInt())
        val tmp = FloatArray(2)
        val o = Array(n + 1) { i -> mo.getPosTan(mo.length * (i % n) / n, tmp, null); Offset(tmp[0], tmp[1]) }
        val inn = Array(n + 1) { i -> mi.getPosTan(mi.length * (((i % n) + 0.5f) / n % 1f), tmp, null); Offset(tmp[0], tmp[1]) }
        class Facet(val path: Path, val angle: Float, val base: Color, val hi: Boolean, val seed: Float)
        fun lerpC(a: Color, b: Color, k: Float) = androidx.compose.ui.graphics.lerp(a, b, k.coerceIn(0f, 1f))
        val facets = ArrayList<Facet>(n * 2)
        for (i in 0 until n) {
            val tris = listOf(Triple(o[i], o[i + 1], inn[i]), Triple(inn[i], o[i + 1], inn[(i + 1) % n]))
            tris.forEachIndexed { j, (p1, p2, p3) ->
                val fx = (p1.x + p2.x + p3.x) / 3f; val fy = (p1.y + p2.y + p3.y) / 3f
                // rose à gauche, violet à droite (comme la lumière d'une pierre)
                val tone = lerpC(CrysPink, CrysViolet, (fx / w) * 0.85f + (fy / h) * 0.15f)
                val hv = hash(i * 2 + j + 11)
                val hi = hv >= 0.84f
                val base = when {
                    hv < 0.24f -> lerpC(CrysDeep, tone, 0.45f)
                    hv < 0.58f -> lerpC(CrysDeep, tone, 0.78f)
                    !hi -> tone
                    else -> lerpC(tone, Color.White, 0.62f)
                }
                facets += Facet(
                    Path().apply { moveTo(p1.x, p1.y); lineTo(p2.x, p2.y); lineTo(p3.x, p3.y); close() },
                    kotlin.math.atan2(fy - cy, fx - cx), base, hi, hash(i * 7 + j * 3 + 5),
                )
            }
        }
        // les arêtes entre les facettes : une ligne en zigzag
        val zig = Path().apply {
            moveTo(o[0].x, o[0].y)
            for (i in 0 until n) { lineTo(inn[i].x, inn[i].y); lineTo(o[i + 1].x, o[i + 1].y) }
        }
        val gap = bw * 0.45f + 2.5.dp.toPx()
        val neonR = CornerRadius(max(2f, ir - gap))
        val clip = Path().apply { addRoundRect(androidx.compose.ui.geometry.RoundRect(0f, 0f, w, h, cr)) }
        val wash = Brush.linearGradient(listOf(CrysPink.copy(alpha = 0.13f), CrysViolet.copy(alpha = 0.06f), CrysPink.copy(alpha = 0.09f)), start = Offset.Zero, end = Offset(w, h))
        val unit = 1.dp.toPx()

        onDrawWithContent {
            val t = clock.value
            if (row) drawRoundRect(wash, cornerRadius = cr)
            drawContent()

            // éclat qui balaie la pochette en diagonale (bords rosés), puis une pause
            if (glint) clipPath(clip) {
                val p = ((t / 4.2f) % 1f) * 1.7f - 0.35f
                if (p in -0.35f..1.35f) {
                    val x = p * (w + h)
                    drawRect(
                        Brush.linearGradient(
                            0f to Color.Transparent, 0.42f to Color.Transparent,
                            0.465f to DiaA.copy(alpha = 0.14f), 0.5f to Color.White.copy(alpha = 0.34f), 0.535f to DiaB.copy(alpha = 0.14f),
                            0.58f to Color.Transparent, 1f to Color.Transparent,
                            start = Offset(x - h, 0f), end = Offset(x, h),
                        ),
                    )
                }
            }

            // halo rose autour du cadre
            drawRoundRect(CrysPink.copy(alpha = 0.10f), cornerRadius = cr, style = Stroke(bw * 2.6f))
            drawRoundRect(CrysPink.copy(alpha = 0.20f), cornerRadius = cr, style = Stroke(bw * 1.3f))

            // le cristal : chaque facette s'éclaire quand la lumière qui tourne passe dessus ; les plus claires scintillent
            val light = t * 0.7f
            facets.forEach { f ->
                var d = (f.angle - light) % (2f * PI.toFloat())
                if (d > PI) d -= 2f * PI.toFloat()
                if (d < -PI) d += 2f * PI.toFloat()
                val l = cos(d).coerceAtLeast(0f).pow(10)
                val tw = if (f.hi) (sin(t * 3.1f + f.seed * 12f) * 0.5f + 0.5f) * 0.35f else 0f
                drawPath(f.path, lerpC(f.base, Color.White, l * 0.55f + tw))
            }
            drawPath(zig, Color(0xFFFFE6FF).copy(alpha = 0.33f), style = Stroke(max(0.6f, unit * 0.7f)))
            // liseré clair dehors, liseré rose dedans
            drawRoundRect(Color(0xFFFFD7FF).copy(alpha = 0.95f), topLeft = Offset(unit * 0.6f, unit * 0.6f), size = Size(w - unit * 1.2f, h - unit * 1.2f), cornerRadius = cr, style = Stroke(unit * 1.1f))
            drawRoundRect(Color(0xFFFFAAFA).copy(alpha = 0.9f), topLeft = Offset(bw, bw), size = Size(w - 2 * bw, h - 2 * bw), cornerRadius = CornerRadius(ir), style = Stroke(unit * 0.9f))
            // double liseré néon à l'intérieur, qui respire un peu
            val breathe = 0.75f + 0.25f * sin(t * 2.2f)
            if (w - 2 * (bw + gap) > 4f && h - 2 * (bw + gap) > 4f) {
                val tl = Offset(bw + gap, bw + gap); val sz = Size(w - 2 * (bw + gap), h - 2 * (bw + gap))
                drawRoundRect(Neon.copy(alpha = 0.22f * breathe), topLeft = tl, size = sz, cornerRadius = neonR, style = Stroke(unit * 4f))
                drawRoundRect(Neon.copy(alpha = 0.95f), topLeft = tl, size = sz, cornerRadius = neonR, style = Stroke(unit * 1.2f))
            }

            // étincelles sur le cristal (et sur la pochette)
            val count = when { glint && m > 110.dp.toPx() -> 5; glint -> 2; row -> 3; else -> 2 }
            val life = 1.6f
            for (i in 0 until count) {
                val tt = t / life + i * (1f / count) * 1.37f
                val cyc = tt.toInt(); val f = tt - cyc
                val a = sin(f * PI.toFloat()).pow(2)
                val seed = cyc * 31 + i * 7
                val c = if (glint && hash(seed + 3) < 0.35f && m > 110.dp.toPx())
                    Offset(w * (0.15f + hash(seed) * 0.7f), h * (0.15f + hash(seed + 1) * 0.7f))
                else perimeterPoint(w - bw, h - bw, hash(seed) * 2 * (w + h)).let { Offset(it.x + bw / 2f, it.y + bw / 2f) }
                val len = max(4.dp.toPx(), bw * 1.4f) * (0.7f + hash(seed + 2) * 0.6f) * (0.5f + 0.5f * a)
                sparkle(c, len, a, rot = f * 0.5f)
            }
        }
    }
}

/**
 * Le diamant réaliste : une monture en platine sertie d'une rangée de petits brillants (pavé).
 * Chaque pierre a ses facettes, qui s'éclairent selon l'endroit d'où vient la lumière ; la lumière
 * suit l'inclinaison du téléphone, et la pierre la mieux placée lance un éclat. Les feux arc-en-ciel
 * restent discrets, comme sur une vraie pierre.
 */
private fun Modifier.gemReal(radius: Dp, row: Boolean, glint: Boolean, band: Dp?): Modifier = composed {
    val clock = rememberDiaClock()
    rememberTilt()
    this.drawWithCache {
        val w = size.width; val h = size.height; val m = min(w, h)
        val r = min(radius.toPx(), m / 2f)
        val bw = band?.toPx() ?: when {
            row -> 3.dp.toPx()
            glint -> max(6.dp.toPx(), m * 0.046f)
            else -> max(3.5.dp.toPx(), m * 0.04f)
        }
        val ir = max(2f, r - bw)
        val cr = CornerRadius(r)
        val unit = 1.dp.toPx()
        // la monture : l'anneau entre le bord et la pochette
        val ring = Path().apply {
            fillType = androidx.compose.ui.graphics.PathFillType.EvenOdd
            addRoundRect(androidx.compose.ui.geometry.RoundRect(0f, 0f, w, h, cr))
            addRoundRect(androidx.compose.ui.geometry.RoundRect(bw, bw, w - bw, h - bw, CornerRadius(ir)))
        }
        val metal = Brush.linearGradient(
            listOf(Color(0xFFEEF1F5), Color(0xFF8C95A1), Color(0xFFF7F8FA), Color(0xFF6F7884), Color(0xFFE3E8EE)),
            start = Offset.Zero, end = Offset(w, h),
        )
        // les pierres, le long du milieu de la monture
        val mid = android.graphics.Path().apply { addRoundRect(bw / 2f, bw / 2f, w - bw / 2f, h - bw / 2f, max(1f, r - bw / 2f), max(1f, r - bw / 2f), android.graphics.Path.Direction.CW) }
        val pm = android.graphics.PathMeasure(mid, true)
        val sr = bw * 0.40f
        val count = max(8, (pm.length / (sr * 2.25f)).toInt())
        val tmp = FloatArray(2)
        val detailed = sr >= 2.2.dp.toPx()
        class Stone(val c: Offset, val seed: Float, val rot: Float, val facets: List<Path>, val table: Path?)
        val stones = List(count) { i ->
            pm.getPosTan(pm.length * i / count, tmp, null)
            val c = Offset(tmp[0], tmp[1])
            val seed = hash(i * 13 + 7)
            val rot = seed * (PI.toFloat() / 4f)
            val facets = if (!detailed) emptyList() else List(8) { k ->
                val a0 = rot + k * (PI.toFloat() / 4f); val a1 = a0 + PI.toFloat() / 4f
                Path().apply {
                    moveTo(c.x, c.y)
                    lineTo(c.x + cos(a0) * sr, c.y + sin(a0) * sr)
                    lineTo(c.x + cos(a1) * sr, c.y + sin(a1) * sr)
                    close()
                }
            }
            val table = if (!detailed) null else Path().apply {
                for (k in 0 until 8) {
                    val a = rot + PI.toFloat() / 8f + k * (PI.toFloat() / 4f)
                    val x = c.x + cos(a) * sr * 0.46f; val y = c.y + sin(a) * sr * 0.46f
                    if (k == 0) moveTo(x, y) else lineTo(x, y)
                }
                close()
            }
            Stone(c, seed, rot, facets, table)
        }
        val clip = Path().apply { addRoundRect(androidx.compose.ui.geometry.RoundRect(0f, 0f, w, h, cr)) }
        val wash = Brush.linearGradient(listOf(Color(0xFFDDE8F5).copy(alpha = 0.06f), Color.White.copy(alpha = 0.02f), Color(0xFFDDE8F5).copy(alpha = 0.05f)), start = Offset.Zero, end = Offset(w, h))
        val dark = Color(0xFF151A22)
        val big = m > 110.dp.toPx()
        val cx = w / 2f; val cy = h / 2f

        onDrawWithContent {
            val t = clock.value
            val la = lightAngle(t)
            if (row) drawRoundRect(wash, cornerRadius = cr)
            drawContent()

            // le reflet de la vitre sur la pochette : il suit l'inclinaison
            if (glint) clipPath(clip) {
                val p = 0.5f + DiaTilt.x.floatValue * 0.9f + (DiaTilt.y.floatValue - 0.75f) * 0.7f + sin(t * 0.35f) * 0.08f
                val x = p * (w + h)
                drawRect(
                    Brush.linearGradient(
                        0f to Color.Transparent, 0.42f to Color.Transparent,
                        0.49f to Color.White.copy(alpha = 0.13f), 0.51f to Color.White.copy(alpha = 0.13f),
                        0.58f to Color.Transparent, 1f to Color.Transparent,
                        start = Offset(x - h, 0f), end = Offset(x, h),
                    ),
                )
            }

            // la monture en platine, avec une ombre fine contre la pochette
            drawPath(ring, metal)
            drawRoundRect(Color.Black.copy(alpha = 0.5f), topLeft = Offset(bw, bw), size = Size(w - 2 * bw, h - 2 * bw), cornerRadius = CornerRadius(ir), style = Stroke(unit * 1.4f))

            // les brillants
            var best = 0f; var bestC = Offset.Zero
            stones.forEach { st ->
                // une pierre flashe quand la lumière arrive pile dans son axe (chacune un peu différemment)
                val face = kotlin.math.atan2(st.c.y - cy, st.c.x - cx) + (st.seed - 0.5f) * 1.6f
                val k = cos(face - la).coerceAtLeast(0f)
                val flash = k.pow(16)
                val twinkle = (sin(t * 3.7f + st.seed * 50f) * 0.5f + 0.5f).pow(14) * 0.6f
                val glow = (flash + twinkle).coerceAtMost(1f)
                // fond de la pierre : sombre au fond, clair sur le bord (c'est ce qui donne la profondeur)
                drawCircle(Brush.radialGradient(listOf(Color(0xFF3A414C), Color(0xFF9AA2AD), Color(0xFFF1F4F7)), center = st.c, radius = sr), sr, st.c)
                if (st.facets.isNotEmpty()) {
                    st.facets.forEachIndexed { i, f ->
                        val fa = st.rot + (i + 0.5f) * (PI.toFloat() / 4f)
                        val lit = (cos(fa - la * 1.7f - st.seed * 6f) * 0.5f + 0.5f)
                        val b = (if (i % 2 == 0) 0.32f else 0.62f) + (if (i % 2 == 0) 0.25f else 0.3f) * lit + glow * 0.9f
                        drawPath(f, androidx.compose.ui.graphics.lerp(dark, Color.White, b.coerceIn(0f, 1f)))
                        // un feu de couleur, rare et discret, sur les facettes à moitié éclairées
                        val fire = ((lit - 0.55f) * 2.2f).coerceIn(0f, 1f) * (1f - glow) * k.pow(3)
                        if (fire > 0.05f) drawPath(f, spectral(st.seed * 3f + i * 0.125f, 0.9f).copy(alpha = fire * 0.4f))
                    }
                    st.table?.let { drawPath(it, androidx.compose.ui.graphics.lerp(Color(0xFF4A525E), Color.White, (0.5f + glow * 0.5f).coerceIn(0f, 1f))) }
                    drawCircle(Color.Black.copy(alpha = 0.35f), sr, st.c, style = Stroke(max(0.6f, unit * 0.5f)))
                } else {
                    // pierres minuscules (lignes de liste) : juste l'éclat
                    drawCircle(Color.White.copy(alpha = (0.25f + glow * 0.75f).coerceIn(0f, 1f)), sr * 0.55f, st.c)
                }
                if (flash > best) { best = flash; bestC = st.c }
            }

            // arête polie dehors
            drawRoundRect(
                Brush.linearGradient(listOf(Color.White.copy(alpha = 0.9f), Color(0xFF9AA3B0).copy(alpha = 0.6f), Color.White.copy(alpha = 0.85f)), start = Offset.Zero, end = Offset(w, h)),
                topLeft = Offset(unit * 0.5f, unit * 0.5f), size = Size(w - unit, h - unit), cornerRadius = cr, style = Stroke(unit),
            )

            // l'éclat de la pierre la mieux placée, et parfois d'une autre
            if (best > 0.3f) flare(bestC, max(7.dp.toPx(), bw * (if (big) 3.2f else 2.4f)) * (0.55f + 0.45f * best), best, rot = 0.15f, hue = t * 0.05f)
            val tt = t / 2.6f
            val cyc = tt.toInt(); val f = tt - cyc
            val a = sin(f * PI.toFloat()).pow(3)
            val pick = stones[(hash(cyc * 31 + 3) * stones.size).toInt().coerceIn(0, stones.size - 1)]
            flare(pick.c, max(5.dp.toPx(), bw * 2f) * (0.5f + 0.5f * a), a * 0.85f, rot = 0.15f, hue = pick.seed)
        }
    }
}

/**
 * La pochette taillée dans un cristal : un biseau épais et transparent tout autour, en trois facettes,
 * qui réfracte l'image (on voit la pochette déformée et décomposée en couleurs à travers), des arêtes
 * qui accrochent la lumière, et un éclat là où la lumière frappe. La lumière suit l'inclinaison du téléphone.
 */
private const val CRYSTAL_SHADER = """
uniform shader content;
uniform shader tex;
uniform float2 size;
uniform float radius;
uniform float bevel;
uniform float2 light;
uniform float aberr;
uniform float2 par;
uniform float texk;

float sdBox(float2 p, float2 b, float r) {
    float2 q = abs(p) - b + r;
    return length(max(q, 0.0)) + min(max(q.x, q.y), 0.0) - r;
}

float3 hue(float h) {
    return clamp(abs(fract(h + float3(0.0, 0.6667, 0.3333)) * 6.0 - 3.0) - 1.0, 0.0, 1.0);
}

half4 main(float2 xy) {
    float4 src = float4(content.eval(xy));
    float2 c = size * 0.5;
    float2 p = xy - c;
    float d = -sdBox(p, c, radius);
    if (d >= bevel) {
        return half4(src);
    }
    float e = 1.0;
    float gx = sdBox(p + float2(e, 0.0), c, radius) - sdBox(p - float2(e, 0.0), c, radius);
    float gy = sdBox(p + float2(0.0, e), c, radius) - sdBox(p - float2(0.0, e), c, radius);
    float2 n = normalize(float2(gx, gy) + float2(0.0001, 0.0001));
    float t = clamp(d / bevel, 0.0, 0.999);
    float slope = 1.0 - t * 0.7;
    // la texture du diamant : des facettes triangulaires, chacune avec sa propre inclinaison
    float4 nm = float4(tex.eval(xy * texk + par));
    float2 tn = nm.rg * 2.0 - 1.0;
    float edgeT = nm.a;
    float3 N = normalize(float3(n * slope * 0.9 + tn * 1.1, 0.75));
    float3 L = normalize(float3(light, 0.8));
    float diff = max(dot(N, L), 0.0);
    float3 R = reflect(-L, N);
    float rz = max(R.z, 0.0);
    // ce qu'on voit à travers la facette : la pochette déplacée et décomposée en couleurs
    float2 base = xy - n * bevel * (0.6 + 1.2 * slope) + tn * bevel * 0.35;
    float2 off = (n + tn) * aberr;
    float4 cg = float4(content.eval(base));
    float4 cr = float4(content.eval(base - off));
    float4 cb = float4(content.eval(base + off));
    float3 refr = float3(cr.r, cg.g, cb.b);
    // un diamant est surtout sombre et contrasté, avec des éclats blancs et des feux de couleur
    float3 col = refr * (0.42 + 0.6 * diff);
    col += float3(pow(rz, 60.0) * 1.8);
    col += hue(nm.b + rz * 0.4) * pow(rz, 9.0) * 0.55;
    col += float3((1.0 - edgeT) * (0.12 + 0.55 * diff));
    // le fil tout au bord, et la limite avec la pochette
    col += float3((1.0 - smoothstep(0.0, 1.6, d)) * 0.6);
    float inner = bevel - d;
    col = mix(col, col * 0.55, 1.0 - smoothstep(0.0, 1.5, inner));
    return half4(half3(clamp(col, 0.0, 1.0)) * half(src.a), half(src.a));
}
"""

private fun Modifier.gemCrystal(radius: Dp): Modifier = composed {
    val clock = rememberDiaClock()
    rememberTilt()
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val shader = remember {
        runCatching {
            // la texture des facettes (une image de normales, qui se répète)
            val o = android.graphics.BitmapFactory.Options().apply { inScaled = false }
            val bmp = android.graphics.BitmapFactory.decodeResource(ctx.resources, com.theo.remote.R.drawable.diamond_facets, o)
            android.graphics.RuntimeShader(CRYSTAL_SHADER).apply {
                setInputShader(
                    "tex",
                    android.graphics.BitmapShader(bmp, android.graphics.Shader.TileMode.REPEAT, android.graphics.Shader.TileMode.REPEAT)
                        .apply { filterMode = android.graphics.BitmapShader.FILTER_MODE_LINEAR },
                )
            }
        }.getOrNull()
    }
    if (shader == null) return@composed this.gemReal(radius, row = false, glint = true, band = null)
    this
        // par-dessus le cristal : l'éclat là où la lumière frappe le biseau, et parfois une étincelle
        .drawWithContent {
            drawContent()
            val t = clock.value
            val w = size.width; val h = size.height; val m = min(w, h)
            val bevel = max(5.dp.toPx(), m * 0.075f)
            val lx = -0.55f + DiaTilt.x.floatValue * 1.4f
            val ly = -0.8f + (DiaTilt.y.floatValue - 0.75f) * 1.4f
            val len = kotlin.math.sqrt(lx * lx + ly * ly).coerceAtLeast(0.01f)
            // le point du biseau face à la lumière
            val px = (w / 2f + lx / len * (w / 2f - bevel * 0.5f)).coerceIn(bevel * 0.5f, w - bevel * 0.5f)
            val py = (h / 2f + ly / len * (h / 2f - bevel * 0.5f)).coerceIn(bevel * 0.5f, h - bevel * 0.5f)
            val pulse = 0.75f + 0.25f * sin(t * 2.3f)
            flare(Offset(px, py), max(9.dp.toPx(), bevel * 2.2f) * pulse, 0.95f, rot = 0.15f, hue = t * 0.05f)
            val tt = t / 2.8f
            val cyc = tt.toInt(); val fr = tt - cyc
            val a = sin(fr * PI.toFloat()).pow(3)
            val q = perimeterPoint(w - bevel, h - bevel, hash(cyc * 17 + 5) * 2 * (w + h))
            flare(Offset(q.x + bevel / 2f, q.y + bevel / 2f), max(6.dp.toPx(), bevel * 1.4f) * (0.5f + 0.5f * a), a * 0.85f, rot = 0.15f, hue = hash(cyc))
        }
        .graphicsLayer {
            val w = size.width; val h = size.height; val m = min(w, h)
            if (w <= 0f || h <= 0f) return@graphicsLayer
            val bevel = max(5.dp.toPx(), m * 0.075f)
            val lx = -0.55f + DiaTilt.x.floatValue * 1.4f
            val ly = -0.8f + (DiaTilt.y.floatValue - 0.75f) * 1.4f
            shader.setFloatUniform("size", w, h)
            shader.setFloatUniform("radius", min(radius.toPx(), m / 2f))
            shader.setFloatUniform("bevel", bevel)
            shader.setFloatUniform("light", lx, ly)
            shader.setFloatUniform("aberr", max(1.5f, bevel * 0.10f))
            // les facettes glissent un peu quand on incline (profondeur)
            shader.setFloatUniform("par", DiaTilt.x.floatValue * 60f, (DiaTilt.y.floatValue - 0.75f) * 60f)
            shader.setFloatUniform("texk", (900f / max(m, 1f)).coerceIn(0.6f, 2.5f) * 0.75f)
            renderEffect = android.graphics.RenderEffect.createRuntimeShaderEffect(shader, "content").asComposeRenderEffect()
        }
}

/** Une ligne de liste (ou la plaque) en diamant : un fin liseré de cristal irisé, et un éclat de temps en temps. */
private fun Modifier.gemLine(radius: Dp): Modifier = composed {
    val clock = rememberDiaClock()
    rememberTilt()
    this.drawWithCache {
        val w = size.width; val h = size.height
        val cr = CornerRadius(min(radius.toPx(), min(w, h) / 2f))
        val unit = 1.dp.toPx()
        val wash = Brush.linearGradient(listOf(Color(0xFFDDE8F5).copy(alpha = 0.07f), Color.White.copy(alpha = 0.02f), Color(0xFFDDE8F5).copy(alpha = 0.05f)), start = Offset.Zero, end = Offset(w, h))
        onDrawWithContent {
            val t = clock.value
            drawRoundRect(wash, cornerRadius = cr)
            drawContent()
            // liseré : blanc, avec des feux qui glissent quand on incline
            val sx = (DiaTilt.x.floatValue * 1.2f + t * 0.04f) * w
            drawRoundRect(
                Brush.linearGradient(
                    listOf(Color.White.copy(alpha = 0.85f), spectral(0.55f, 0.5f).copy(alpha = 0.7f), Color.White.copy(alpha = 0.35f), spectral(0.92f, 0.5f).copy(alpha = 0.7f), Color.White.copy(alpha = 0.85f)),
                    start = Offset(sx, 0f), end = Offset(sx + w * 0.8f, h), tileMode = TileMode.Mirror,
                ),
                topLeft = Offset(unit * 0.6f, unit * 0.6f), size = Size(w - unit * 1.2f, h - unit * 1.2f), cornerRadius = cr, style = Stroke(unit * 1.2f),
            )
            val tt = t / 3.1f
            val cyc = tt.toInt(); val fr = tt - cyc
            val a = sin(fr * PI.toFloat()).pow(3)
            val q = perimeterPoint(w, h, hash(cyc * 23 + 1) * 2 * (w + h))
            flare(q, 7.dp.toPx() * (0.5f + 0.5f * a), a * 0.8f, rot = 0.15f, hue = hash(cyc))
        }
    }
}

/** La plaque « MASTERCLASS » (comme sur une carte rare), à poser sous le titre d'un son en diamant. */
@Composable
fun MasterclassPlate(title: String?, artist: String?, modifier: Modifier = Modifier) {
    if (!isDiamond(title, artist)) return
    if (com.theo.remote.Features.flags.collectAsState().value.diamondReal) {
        // réaliste : une petite plaque sobre, sertie d'une fine ligne de pierres
        androidx.compose.foundation.layout.Row(
            modifier.clip(RoundedCornerShape(10.dp))
                .background(Color(0xFF0F1116).copy(alpha = 0.85f))
                .gem(10.dp, row = true, band = 1.8.dp)
                .padding(horizontal = 12.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            DiamondIcon(13.dp, lit = true)
            androidx.compose.foundation.layout.Spacer(Modifier.size(7.dp))
            androidx.compose.material3.Text(
                "MASTERCLASS", color = Color.White, fontSize = 11.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                letterSpacing = 3.sp, modifier = Modifier.gemText(),
            )
        }
        return
    }
    androidx.compose.foundation.layout.Row(
        modifier.clip(RoundedCornerShape(14.dp))
            .background(Brush.horizontalGradient(listOf(Color(0xFF2A0F3A), Color(0xFF1A0A2A), Color(0xFF241046))))
            .gem(14.dp, row = true, band = 2.5.dp)
            .padding(horizontal = 16.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        androidx.compose.material3.Text(
            "MASTERCLASS", color = Color.White, fontSize = 13.sp, fontWeight = Wt.Black,
            letterSpacing = 5.sp, modifier = Modifier.gemText(),
        )
        androidx.compose.foundation.layout.Spacer(Modifier.size(8.dp))
        DiamondIcon(14.dp, lit = true)
    }
}

/** Titre d'un son en diamant : le texte prend les feux du diamant, avec un reflet qui passe. */
fun Modifier.diamondText(title: String?, artist: String?): Modifier = composed {
    if (!isDiamond(title, artist)) this else this.gemText()
}

/** Le texte prend les feux du diamant (sans condition). */
fun Modifier.gemText(): Modifier = composed {
    val clock = rememberDiaClock()
    if (com.theo.remote.Features.flags.collectAsState().value.diamondReal) {
        rememberTilt()
        return@composed this
            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
            .drawWithCache {
                val w = size.width; val h = size.height
                onDrawWithContent {
                    drawContent()
                    val t = clock.value
                    // argent poli : du blanc, du gris clair, une pointe de bleu glacier
                    val sx = (DiaTilt.x.floatValue * 0.8f + t * 0.05f) * w
                    drawRect(
                        Brush.linearGradient(
                            listOf(Color.White, Color(0xFFDCE3EC), Color(0xFFF7F9FC), Color(0xFFC5D0DD), Color.White),
                            start = Offset(sx, 0f), end = Offset(sx + max(w, 1f) * 0.7f, h), tileMode = TileMode.Mirror,
                        ),
                        blendMode = BlendMode.SrcIn,
                    )
                    // un reflet fin avec ses feux, qui suit l'inclinaison
                    val p = 0.5f + DiaTilt.x.floatValue * 1.1f + (DiaTilt.y.floatValue - 0.75f) * 0.6f + sin(t * 0.4f) * 0.1f
                    val x = p * (w + h * 2f) - h
                    drawRect(
                        Brush.linearGradient(
                            0f to Color.Transparent, 0.38f to Color.Transparent,
                            0.44f to spectral(0.55f, 0.45f).copy(alpha = 0.7f), 0.5f to Color.White,
                            0.56f to spectral(0.92f, 0.45f).copy(alpha = 0.7f), 0.62f to Color.Transparent, 1f to Color.Transparent,
                            start = Offset(x - h, 0f), end = Offset(x + h, h),
                        ),
                        blendMode = BlendMode.SrcAtop,
                    )
                }
            }
    }
    this
        .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
        .drawWithCache {
            val w = size.width; val h = size.height
            onDrawWithContent {
                drawContent()
                val t = clock.value
                val sx = -w + ((t / 3.2f) % 1f) * w * 2f
                drawRect(
                    Brush.linearGradient(
                        listOf(Color(0xFFFFD6F7), Color.White, Color(0xFFF3A6F4), Color(0xFFD4BDFF), Color.White, Color(0xFFFFC4F5)),
                        start = Offset(sx, 0f), end = Offset(sx + max(w, 1f) * 0.6f, h), tileMode = TileMode.Mirror,
                    ),
                    blendMode = BlendMode.SrcIn,
                )
                // reflet blanc franc qui traverse le mot
                val x = ((t / 2.6f) % 1f) * (w + h * 4f) - h * 2f
                drawRect(
                    Brush.linearGradient(0f to Color.Transparent, 0.5f to Color.White, 1f to Color.Transparent, start = Offset(x - h, 0f), end = Offset(x + h, h)),
                    blendMode = BlendMode.SrcAtop,
                )
            }
        }
}

// ---------------------------------------------------------------- pochette de la playlist « Diamants »

/** Pochette « Diamants » : un bleu nuit glacé, un grand diamant au centre, la pierre qui brille. */
@Composable
fun DiamondArt(radius: Dp, modifier: Modifier) {
    BoxWithConstraints(
        modifier.clip(RoundedCornerShape(radius))
            .background(
                if (com.theo.remote.Features.flags.collectAsState().value.diamondReal) Brush.linearGradient(listOf(Color(0xFF0B0D12), Color(0xFF1C222D), Color(0xFF0E1118)))
                else Brush.linearGradient(listOf(Color(0xFF1B0A2A), Color(0xFF3A1458), Color(0xFF241046))),
            )
            .gem(radius, glint = true),
        contentAlignment = Alignment.Center,
    ) {
        DiamondIcon(maxWidth * 0.46f, lit = true)
    }
}

// ---------------------------------------------------------------- le moment diamant

/** Par-dessus tout : un son vient de passer en diamant, l'écran explose en éclats. */
@Composable
fun DiamondMomentHost() {
    val shot by com.theo.remote.DiamondMoment.shot.collectAsState()
    val sh = shot ?: return
    androidx.compose.runtime.key(sh.at) { DiamondMomentView(sh) }
}

private class Shard(
    val angle: Float, val speed: Float, val size: Float, val spin: Float, val rot0: Float,
    val color: Color, val delay: Float, val stretch: Float,
)

@Composable
private fun DiamondMomentView(sh: com.theo.remote.DiamondMoment.Shot) {
    val view = androidx.compose.ui.platform.LocalView.current
    val clock = rememberDiaClock()
    val fade = remember { androidx.compose.animation.core.Animatable(0f) }
    val pop = remember { androidx.compose.animation.core.Animatable(0.25f) }
    val badge = remember { androidx.compose.animation.core.Animatable(0f) }
    val words = remember { androidx.compose.animation.core.Animatable(0f) }
    var leaving by remember { mutableStateOf(false) }
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    fun leave() {
        if (leaving) return
        leaving = true
        scope.launch {
            fade.animateTo(0f, androidx.compose.animation.core.tween(360))
            com.theo.remote.DiamondMoment.done()
        }
    }
    LaunchedEffect(Unit) {
        // vibration : un coup franc, puis de petites tapes qui pétillent comme les éclats
        if (com.theo.remote.Features.flags.value.haptics) {
            Haptics.confirm(view)
            launch {
                kotlinx.coroutines.delay(130)
                repeat(5) { i ->
                    view.performHapticFeedback(android.view.HapticFeedbackConstants.CLOCK_TICK)
                    kotlinx.coroutines.delay(60L + i * 22L)
                }
            }
        }
        launch { fade.animateTo(1f, androidx.compose.animation.core.tween(160)) }
        launch { pop.animateTo(1f, androidx.compose.animation.core.spring(dampingRatio = 0.48f, stiffness = 320f)) }
        launch { kotlinx.coroutines.delay(170); badge.animateTo(1f, androidx.compose.animation.core.spring(dampingRatio = 0.42f, stiffness = 420f)) }
        launch { kotlinx.coroutines.delay(320); words.animateTo(1f, androidx.compose.animation.core.tween(420)) }
        kotlinx.coroutines.delay(2600)
        leave()
    }
    val shards = remember {
        val rnd = kotlin.random.Random(sh.at)
        List(42) {
            Shard(
                angle = rnd.nextFloat() * 2f * PI.toFloat(),
                speed = 0.55f + rnd.nextFloat() * 0.75f,
                size = 5f + rnd.nextFloat() * 9f,
                spin = (rnd.nextFloat() - 0.5f) * 9f,
                rot0 = rnd.nextFloat() * 6.28f,
                color = Fire[rnd.nextInt(Fire.size)],
                delay = rnd.nextFloat() * 0.12f,
                stretch = 1.1f + rnd.nextFloat() * 0.9f,
            )
        }
    }
    // la pochette : celle du son en cours si c'est lui, sinon celle de la note
    val st by com.theo.remote.Player.state.collectAsState()
    val bmp = st.track?.takeIf { it.title == sh.title }?.art

    androidx.compose.foundation.layout.Box(
        Modifier.fillMaxSize()
            .graphicsLayer { alpha = fade.value }
            .pointerTapToDismiss { leave() },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val t = clock.value
            val w = size.width; val h = size.height
            val c = Offset(w / 2f, h / 2f - 107.dp.toPx())
            val maxR = max(w, h) * 0.75f
            // fond : noir profond et une lueur glacée au centre
            drawRect(Color.Black.copy(alpha = 0.72f))
            drawCircle(Brush.radialGradient(listOf(DiaA.copy(alpha = 0.30f), DiaB.copy(alpha = 0.10f), Color.Transparent), center = c, radius = maxR * 0.6f), maxR * 0.6f, c)
            // rayons de lumière qui tournent lentement
            val rays = 14
            for (i in 0 until rays) {
                val a = i * (2f * PI.toFloat() / rays) + t * 0.25f
                val len = maxR * (0.55f + 0.15f * sin(t * 2f + i))
                val end = Offset(c.x + cos(a) * len, c.y + sin(a) * len)
                drawLine(
                    Brush.linearGradient(listOf(Color.White.copy(alpha = 0.16f), Color.Transparent), start = c, end = end),
                    c, end, strokeWidth = 10.dp.toPx() * (0.6f + 0.4f * sin(t * 3f + i * 1.7f).coerceAtLeast(0f)), cap = StrokeCap.Round,
                )
            }
            // deux ondes de choc
            for ((k, d) in listOf(0f to DiaA, 0.14f to DiaB)) {
                val q = ((t - k) / 0.8f).coerceIn(0f, 1f)
                if (q in 0.001f..0.999f) {
                    val e = 1f - (1f - q).pow(3)
                    drawCircle(d.copy(alpha = (1f - q) * 0.75f), maxR * 0.7f * e, c, style = Stroke((7.dp.toPx() * (1f - q)).coerceAtLeast(1f)))
                }
            }
            // les éclats : ils partent du centre, ralentissent, retombent un peu et s'éteignent
            val unit = 1.dp.toPx()
            shards.forEach { s ->
                val tt = (t - s.delay).coerceAtLeast(0f)
                if (tt <= 0f) return@forEach
                val travel = (1f - kotlin.math.exp(-tt * 2.6f)) * maxR * 0.62f * s.speed
                val p = Offset(c.x + cos(s.angle) * travel, c.y + sin(s.angle) * travel + 38f * unit * tt * tt)
                val a = when { tt < 1.5f -> 1f; tt < 2.4f -> 1f - (tt - 1.5f) / 0.9f; else -> 0f }
                if (a <= 0f) return@forEach
                val r = s.size * unit
                val rot = s.rot0 + s.spin * tt
                fun pt(x: Float, y: Float) = Offset(p.x + x * cos(rot) - y * sin(rot), p.y + x * sin(rot) + y * cos(rot))
                val path = Path().apply {
                    val a1 = pt(0f, -r); val a2 = pt(r * 0.62f, 0f); val a3 = pt(0f, r * s.stretch); val a4 = pt(-r * 0.62f, 0f)
                    moveTo(a1.x, a1.y); lineTo(a2.x, a2.y); lineTo(a3.x, a3.y); lineTo(a4.x, a4.y); close()
                }
                // chaque éclat accroche la lumière en tournant
                val glint = (sin(rot * 2f) * 0.5f + 0.5f).pow(4)
                drawPath(path, s.color.copy(alpha = a))
                drawPath(path, Color.White.copy(alpha = a * glint * 0.8f))
                drawPath(path, Color.White.copy(alpha = a * 0.7f), style = Stroke(unit * 0.8f))
            }
            // étincelles autour de la pochette
            for (i in 0 until 9) {
                val life = 0.9f
                val tt = t / life + i * 0.37f
                val cyc = tt.toInt(); val f = tt - cyc
                val seed = cyc * 13 + i * 5
                val ang = hash(seed) * 2f * PI.toFloat()
                val rr = (110f + hash(seed + 1) * 90f) * unit
                val pos = Offset(c.x + cos(ang) * rr, c.y + sin(ang) * rr)
                sparkle(pos, (7f + hash(seed + 2) * 9f) * unit, sin(f * PI.toFloat()).pow(2), rot = f * 0.6f)
            }
        }
        androidx.compose.foundation.layout.Column(
            Modifier.padding(bottom = 120.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            androidx.compose.foundation.layout.Box(contentAlignment = Alignment.TopCenter) {
                Cover(
                    bitmap = bmp, model = if (bmp == null) sh.cover else null, radius = 22.dp,
                    modifier = Modifier.padding(top = 34.dp).size(200.dp)
                        .graphicsLayer { scaleX = pop.value; scaleY = pop.value; rotationZ = (1f - pop.value) * -12f }
                        .gem(22.dp, glint = true),
                )
                androidx.compose.foundation.layout.Box(
                    Modifier.graphicsLayer {
                        scaleX = badge.value; scaleY = badge.value
                        rotationZ = (1f - badge.value) * 30f
                        translationY = (1f - badge.value) * 40.dp.toPx()
                    },
                ) { DiamondIcon(68.dp, lit = true) }
            }
            androidx.compose.foundation.layout.Spacer(Modifier.size(22.dp))
            androidx.compose.material3.Text(
                "MASTERCLASS", color = Color.White, fontSize = 32.sp, fontWeight = Wt.Black,
                letterSpacing = 5.sp,
                modifier = Modifier.graphicsLayer { alpha = words.value; translationY = (1f - words.value) * 14.dp.toPx() }.gemText(),
            )
            androidx.compose.foundation.layout.Spacer(Modifier.size(6.dp))
            androidx.compose.material3.Text(
                sh.title + if (sh.artist.isNotBlank()) " · " + sh.artist else "",
                color = Color.White.copy(alpha = 0.72f), fontSize = 16.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold,
                maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 32.dp).graphicsLayer { alpha = words.value },
            )
        }
    }
}

private fun Modifier.pointerTapToDismiss(onTap: () -> Unit) = this.pointerInput(Unit) {
    detectTapGestures { onTap() }
}

/** Pour les captures d'écran des tests. */
internal object DiamondTestHooks {
    fun Modifier.gemFrame(r: Dp): Modifier = this.gem(r, glint = true)
    fun text(): Modifier = Modifier.gemText()
}
