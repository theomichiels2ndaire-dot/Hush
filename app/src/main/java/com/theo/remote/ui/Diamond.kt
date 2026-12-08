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
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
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
// Un son en diamant brille partout où il apparaît : cadre irisé qui tourne,
// facettes qui s'allument sous la lumière, étincelles, titre qui scintille.

val DiaA = Color(0xFF8FE9FF)
val DiaB = Color(0xFFC9B8FF)

/** Les feux du diamant : blanc glacé, avec un peu d'arc-en-ciel (la dispersion). */
private val Fire = listOf(
    Color(0xFFBDF3FF), Color.White, Color(0xFFFFD3F2), Color(0xFFD7C8FF),
    Color.White, Color(0xFFFFF1C4), Color(0xFF9FE9FF), Color(0xFFBDF3FF),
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

/** Dégradé « en éventail » qui tourne autour d'un centre (shader réutilisé, seule la rotation change). */
private class Sweep(cx: Float, cy: Float, colors: List<Color>, stops: FloatArray? = null) {
    private val cx0 = cx; private val cy0 = cy
    private val shader = android.graphics.SweepGradient(cx, cy, colors.map { it.toArgb() }.toIntArray(), stops)
    private val m = android.graphics.Matrix()
    val brush = ShaderBrush(shader)
    fun rotate(deg: Float) { m.setRotate(deg, cx0, cy0); shader.setLocalMatrix(m) }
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

// ---------------------------------------------------------------- l'icône

/** Le diamant : éteint (contour) ou allumé (facettes qui captent la lumière, feux, éclat). */
@Composable
fun DiamondIcon(size: Dp, lit: Boolean) {
    val clock = rememberDiaClock()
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
        val sx = -w + ((t / 2.4f) % 1f) * w * 3f
        val fire = Brush.linearGradient(Fire, start = Offset(sx, 0f), end = Offset(sx + w, h), tileMode = TileMode.Mirror)
        drawPath(outline, fire)
        facets.forEachIndexed { i, (p, base) ->
            val wave = (sin(t * 3.2f - i * 0.8f) * 0.5f + 0.5f).pow(3)
            drawPath(p, Color(0xFF3A6C8C).copy(alpha = (1f - base) * 0.55f))
            drawPath(p, Color.White.copy(alpha = wave * 0.55f))
        }
        // arêtes fines
        val edge = Color.White.copy(alpha = 0.7f); val sw = w * 0.03f
        drawLine(edge, g0, g3, sw)
        listOf(tl to g1, g1 to tm, tm to g2, g2 to tr, g1 to bot, g2 to bot).forEach { (a, b) -> drawLine(edge.copy(alpha = 0.45f), a, b, sw * 0.8f) }
        drawPath(outline, Color.White.copy(alpha = 0.9f), style = Stroke(sw, join = StrokeJoin.Round))
        // un éclat sur l'arête haute, de temps en temps
        val a = ((sin(t * 2.1f) - 0.55f) / 0.45f).coerceIn(0f, 1f)
        sparkle(o(0.72f, 0.2f), w * 0.26f * (0.6f + a * 0.4f), a, rot = t * 0.6f)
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

/** L'effet diamant lui-même (cadre, feux, facettes, étincelles), sans condition. */
fun Modifier.gem(radius: Dp, row: Boolean = false, glint: Boolean = false): Modifier = composed {
    val clock = rememberDiaClock()
    this.drawWithCache {
        val w = size.width; val h = size.height; val m = min(w, h)
        val cx = w / 2f; val cy = h / 2f
        val r = CornerRadius(min(radius.toPx(), m / 2f))
        val sw = max((if (row) 1.5 else 2.2).dp.toPx(), m * 0.011f)
        val fire = Sweep(cx, cy, Fire)
        // deux reflets blancs opposés qui font le tour du cadre
        val clear = Color.White.copy(alpha = 0f)
        val shine = Sweep(cx, cy, listOf(clear, Color.White, clear, clear, Color.White.copy(alpha = 0.8f), clear, clear),
            floatArrayOf(0f, 0.04f, 0.1f, 0.5f, 0.54f, 0.6f, 1f))
        val wash = Sweep(cx, cy, listOf(DiaA.copy(alpha = 0.16f), DiaB.copy(alpha = 0.07f), Color(0xFFFFD3F2).copy(alpha = 0.10f), DiaA.copy(alpha = 0.05f), DiaA.copy(alpha = 0.16f)))
        val clip = Path().apply { addRoundRect(androidx.compose.ui.geometry.RoundRect(0f, 0f, w, h, r)) }
        val bevel = Brush.linearGradient(listOf(Color.White.copy(alpha = 0.55f), Color.White.copy(alpha = 0.05f), Color.White.copy(alpha = 0.3f)), start = Offset.Zero, end = Offset(w, h))

        // ---- taille brillant vue de dessus : table octogonale + facettes jusqu'au bord
        val cut = glint && m > 110.dp.toPx()
        class Facet(val path: Path, val angle: Float, val tint: Color)
        val facets = if (!cut) emptyList() else buildList {
            val rt = m * 0.25f
            val v = List(8) { i -> val a = (22.5f + 45f * i) * (PI.toFloat() / 180f); Offset(cx + cos(a) * rt, cy + sin(a) * rt) }
            // rayon depuis le centre jusqu'au bord du carré
            fun edgeAt(deg: Float): Offset {
                val a = deg * (PI.toFloat() / 180f); val dx = cos(a); val dy = sin(a)
                val k = min(if (abs(dx) > 1e-4f) (w / 2f) / abs(dx) else Float.MAX_VALUE, if (abs(dy) > 1e-4f) (h / 2f) / abs(dy) else Float.MAX_VALUE)
                return Offset(cx + dx * k, cy + dy * k)
            }
            val p = List(16) { j -> edgeAt(22.5f * j) }
            fun tri(a: Offset, b: Offset, c: Offset) = Path().apply { moveTo(a.x, a.y); lineTo(b.x, b.y); lineTo(c.x, c.y); close() }
            val tints = listOf(Color.White, DiaA, Color.White, Color(0xFFFFD3F2), Color.White, DiaB, Color.White, Color(0xFFFFF1C4))
            for (i in 0 until 8) {
                val a = 22.5f + 45f * i
                add(Facet(tri(v[i], p[2 * i], p[2 * i + 1]), a - 11f, tints[i]))
                add(Facet(tri(v[i], p[2 * i + 1], p[(2 * i + 2) % 16]), a + 11f, tints[(i + 3) % 8]))
                add(Facet(tri(v[i], v[(i + 1) % 8], p[(2 * i + 2) % 16]), a + 22.5f, tints[(i + 5) % 8]))
            }
            add(Facet(Path().apply { moveTo(v[0].x, v[0].y); for (i in 1 until 8) lineTo(v[i].x, v[i].y); close() }, -999f, Color.White))
        }
        val facetLines = if (!cut) null else Path().apply { facets.forEach { addPath(it.path) } }

        onDrawWithContent {
            val t = clock.value
            if (row) {
                wash.rotate(t * 40f)
                drawRoundRect(wash.brush, cornerRadius = r)
            }
            drawContent()

            if (glint) clipPath(clip) {
                // facettes : la lumière tourne lentement, chaque facette s'allume quand elle passe
                if (cut) {
                    val light = t * 38f
                    facets.forEach { f ->
                        val k = if (f.angle < -900f) 0.35f + 0.25f * sin(t * 1.3f)
                                else { val d = ((f.angle - light) % 360f + 540f) % 360f - 180f; cos(d * PI.toFloat() / 180f).coerceAtLeast(0f).pow(6) }
                        if (k > 0.02f) drawPath(f.path, f.tint.copy(alpha = 0.13f * k))
                    }
                    drawPath(facetLines!!, Color.White.copy(alpha = 0.07f), style = Stroke(max(1f, m * 0.0025f)))
                }
                // éclat qui balaie la pochette (bords un peu irisés), puis une pause
                val ph = (t / 4.2f) % 1f
                val p = ph * 1.7f - 0.35f
                if (p in -0.35f..1.35f) {
                    val x = p * (w + h)
                    drawRect(
                        Brush.linearGradient(
                            0f to Color.Transparent, 0.40f to Color.Transparent,
                            0.455f to DiaA.copy(alpha = 0.16f), 0.5f to Color.White.copy(alpha = 0.42f), 0.545f to Color(0xFFFFD3F2).copy(alpha = 0.16f),
                            0.60f to Color.Transparent, 1f to Color.Transparent,
                            start = Offset(x - h, 0f), end = Offset(x, h),
                        ),
                    )
                }
                // voile irisé très léger
                drawRect(Brush.linearGradient(listOf(DiaA.copy(alpha = 0.09f), Color.Transparent, DiaB.copy(alpha = 0.09f)), start = Offset.Zero, end = Offset(w, h)))
            }

            // ---- le cadre : halo, feux qui tournent, deux reflets, biseau intérieur
            fire.rotate(t * 30f)
            shine.rotate(-t * 110f)
            val half = sw / 2f
            val tlp = Offset(half, half); val inner = Size(w - sw, h - sw)
            drawRoundRect(fire.brush, cornerRadius = r, style = Stroke(sw * 6f), alpha = 0.07f)
            drawRoundRect(fire.brush, cornerRadius = r, style = Stroke(sw * 3.4f), alpha = 0.14f)
            drawRoundRect(fire.brush, topLeft = tlp, size = inner, cornerRadius = r, style = Stroke(sw))
            drawRoundRect(shine.brush, topLeft = tlp, size = inner, cornerRadius = r, style = Stroke(sw * 1.3f))
            val ins = sw * 1.9f
            drawRoundRect(bevel, topLeft = Offset(ins, ins), size = Size(w - 2 * ins, h - 2 * ins),
                cornerRadius = CornerRadius(max(0f, r.x - ins)), style = Stroke(max(1f, sw * 0.45f)))

            // ---- étincelles : chacune naît, brille, s'éteint, puis réapparaît ailleurs
            val n = when { glint && cut -> 6; glint -> 3; row -> 3; else -> 1 }
            val life = 1.7f
            for (i in 0 until n) {
                val tt = t / life + i * (1f / n) * 1.37f
                val cycle = tt.toInt(); val f = tt - cycle
                val a = sin(f * PI.toFloat()).pow(2)
                val seed = cycle * 31 + i * 7
                val c = when {
                    row -> perimeterPoint(w - sw, h - sw, hash(seed) * 2 * (w + h)).let { Offset(it.x + half, it.y + half) }
                    glint -> {
                        // plutôt près des bords et des coins, là où la pierre accroche la lumière
                        val edge = hash(seed + 3) < 0.6f
                        if (edge) perimeterPoint(w * 0.86f, h * 0.86f, hash(seed) * 2 * (w + h)).let { Offset(it.x + w * 0.07f, it.y + h * 0.07f) }
                        else Offset(w * (0.15f + hash(seed) * 0.7f), h * (0.15f + hash(seed + 1) * 0.7f))
                    }
                    else -> Offset(w - sw * 2.4f, sw * 2.4f)
                }
                val base = when { row -> max(4.dp.toPx(), h * 0.09f); glint -> max(5.dp.toPx(), m * 0.05f); else -> sw * 2.4f }
                val len = base * (0.75f + hash(seed + 2) * 0.5f) * (0.5f + 0.5f * a)
                sparkle(c, len, a, rot = (hash(seed + 5) - 0.5f) * 0.5f + f * 0.4f)
            }
        }
    }
}

/** Titre d'un son en diamant : le texte prend les feux du diamant, avec un reflet qui passe. */
fun Modifier.diamondText(title: String?, artist: String?): Modifier = composed {
    if (!isDiamond(title, artist)) return@composed this
    val clock = rememberDiaClock()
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
                        listOf(Color(0xFFD8F7FF), Color.White, Color(0xFFFFE0F5), Color(0xFFE2D8FF), Color.White, Color(0xFFBFF0FF)),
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
            .background(Brush.linearGradient(listOf(Color(0xFF0B1C2E), Color(0xFF173A57), Color(0xFF2E2A5E))))
            .gem(radius, glint = true),
        contentAlignment = Alignment.Center,
    ) {
        DiamondIcon(maxWidth * 0.46f, lit = true)
    }
}
