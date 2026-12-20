package com.theo.remote.ui

import androidx.compose.runtime.collectAsState
import android.graphics.Bitmap
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.animateFloat
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.size
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.shadow
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.palette.graphics.Palette
import coil.compose.AsyncImage

// ---------------------------------------------------------------- couleurs

/** Fond de l'appli (noir pur en mode AMOLED). */
val Ink: Color get() {
    val f = com.theo.remote.Features.flags.value
    // fonds débloqués avec les récompenses : en style Pochette, ce sont des aplats sombres
    if (f.rewards) when (com.theo.remote.Rewards.equippedIn("bg")) {
        "bg:ink" -> return Color(0xFF0F1626)
        "bg:season" -> return SeasonInk.current()
        "bg:aurora" -> if (f.flatStyle) return Color(0xFF0B1F1C)
        "bg:stars" -> if (f.flatStyle) return Color(0xFF0E0F24)
        "bg:sunset" -> if (f.flatStyle) return Color(0xFF231218)
    }
    // refonte : la couleur de fond choisie dans Personnaliser
    // look Studio : noir pur par défaut, comme Apple Music
    if (f.refonte && f.studio && f.bgColor == "noir") return Color.Black
    if (f.refonte && !f.amoled && f.look != "noir") return BgColors.of(f.bgColor)
    return if (f.amoled || f.look == "noir") Color.Black else Color(0xFF07080C)
}

/** Teinte du fond selon la saison (récompense « Saisons »). */
object SeasonInk {
    fun current(): Color = when (java.util.Calendar.getInstance().get(java.util.Calendar.MONTH)) {
        8, 9, 10 -> Color(0xFF1E130C)   // automne : roux très sombre
        11, 0, 1 -> Color(0xFF10151C)   // hiver : gris bleuté
        2, 3, 4 -> Color(0xFF0F1A12)    // printemps : vert sombre
        else -> Color(0xFF1C170C)       // été : sable sombre
    }
}
val Txt = Color(0xFFF4F6FA)
/** Look Studio (Hush 8) : sobre, inspiré d'Apple Music. Seulement avec le nouveau design. */
val studioOn: Boolean get() = com.theo.remote.Features.flags.value.let { it.studio && it.refonte }
// Studio : gris neutres (sans teinte bleue), comme les textes secondaires d'Apple
val Txt2: Color get() = if (studioOn) Color(0xFF9A9AA1) else Color(0xFFB0B6C3)
val Txt3: Color get() = if (studioOn) Color(0xFF6C6C72) else Color(0xFF7D8494)
/** Look « Dock » : fond noir, cartes gris foncé avec un fin liseré, boutons en pilule, accent vert. */
val dockOn: Boolean get() = com.theo.remote.Features.flags.value.look == "dock"
/** Surfaces du look Dock. */
val DockCard = Color(0xFF1A1A1C)
val DockCard2 = Color(0xFF242427)
val DockLine = Color(0xFF34343A)

/** Couleur d'accent (réglable : vert, violet, bleu, rose, orange ou celle de la pochette). */
val Ok: Color get() = Color(com.theo.remote.Accent.current())
val Warn = Color(0xFFFFC46B)
val Ko = Color(0xFFFF6B7A)

/** Verre dépoli : voile clair translucide + liseré, posé sur le fond flou. */
/**
 * « Formes nettes » (option) : les grands arrondis sont réduits, et les pilules larges
 * deviennent des rectangles aux coins doux. Les boutons ronds restent ronds.
 */
fun Rounded(r: Int): RoundedCornerShape =
    RoundedCornerShape(
        when {
            com.theo.remote.Features.flags.value.crispShapes && r >= 14 -> (r * 0.6f).dp
            // Studio : des coins plus nets, pas de grosses bulles
            studioOn && r >= 14 -> (10 + (r - 14) / 3).dp
            else -> r.dp
        }
    )

object PillShape : Shape {
    override fun createOutline(size: androidx.compose.ui.geometry.Size, layoutDirection: androidx.compose.ui.unit.LayoutDirection, density: androidx.compose.ui.unit.Density): androidx.compose.ui.graphics.Outline {
        val w = size.width; val h = size.height
        val round = minOf(w, h) / 2f
        val square = kotlin.math.abs(w - h) <= 0.2f * maxOf(w, h)
        val f = com.theo.remote.Features.flags.value
        val minD = minOf(w, h)
        val r = when {
            // 3.0 : les boutons larges deviennent des rectangles aux bords adoucis ;
            // les boutons ronds, les fines barres et les petits points restent comme avant
            f.softButtons && !square && minD >= with(density) { 14.dp.toPx() } ->
                minOf(round, maxOf(with(density) { 10.dp.toPx() }, minD * 0.27f))
            !f.crispShapes || square -> round
            else -> minOf(round, with(density) { 12.dp.toPx() })
        }
        return androidx.compose.ui.graphics.Outline.Rounded(androidx.compose.ui.geometry.RoundRect(0f, 0f, w, h, androidx.compose.ui.geometry.CornerRadius(r, r)))
    }
}

/** Pilule comme avant la 3.0, quoi qu'il arrive (barre d'onglets, boutons du lecteur). */
object RoundPill : Shape {
    override fun createOutline(size: androidx.compose.ui.geometry.Size, layoutDirection: androidx.compose.ui.unit.LayoutDirection, density: androidx.compose.ui.unit.Density): androidx.compose.ui.graphics.Outline {
        val w = size.width; val h = size.height
        val round = minOf(w, h) / 2f
        val square = kotlin.math.abs(w - h) <= 0.2f * maxOf(w, h)
        val r = if (!com.theo.remote.Features.flags.value.crispShapes || square) round else minOf(round, with(density) { 12.dp.toPx() })
        return androidx.compose.ui.graphics.Outline.Rounded(androidx.compose.ui.geometry.RoundRect(0f, 0f, w, h, androidx.compose.ui.geometry.CornerRadius(r, r)))
    }
}

fun Modifier.glass(shape: Shape, fill: Float = 0.08f, edge: Float = 0.12f): Modifier =
    // look Dock : gris foncé uni et fin liseré, comme des cartes posées sur le noir
    if (dockOn)
        this.clip(shape).background(if (fill >= 0.5f) Color.White.copy(alpha = fill) else if (fill > 0.1f) DockCard2 else DockCard)
            .border(1.dp, DockLine, shape)
    else
    // refonte : surfaces grises unies (comme des listes groupées), un peu plus claires quand c'est actif
    if (com.theo.remote.Features.flags.value.refonte && com.theo.remote.Features.flags.value.look != "neon")
        this.clip(shape).background(
            if (fill >= 0.5f) Color.White.copy(alpha = fill)
            else if (studioOn) (if (fill > 0.1f) Color(0xFF2C2C2E) else Color(0xFF1C1C1E))
            else if (fill > 0.1f) Color(0xFF222228) else Color(0xFF17171B)
        )
    else if (com.theo.remote.Features.flags.value.look == "neon")
        // look Néon : fond presque noir, liseré lumineux de la couleur d'accent
        this.clip(shape).background(Ok.copy(alpha = 0.06f)).border(1.2.dp, Ok.copy(alpha = 0.75f), shape)
    else if (com.theo.remote.Features.flags.value.flatStyle)
        // style Pochette : surfaces grises unies, sans liseré de verre
        this.clip(shape).background(Color.White.copy(alpha = if (fill <= 0.08f) 0.055f else 0.09f))
    else this
        .clip(shape)
        .background(Color.White.copy(alpha = fill))
        // plus de liseré blanc autour des surfaces en verre (demandé par Theo)

// ---------------------------------------------------------------- couleurs de la pochette

data class CoverColors(val a: Color, val b: Color, val c: Color)

val DefaultCover = CoverColors(Color(0xFF243B63), Color(0xFF3B2A6B), Color(0xFF0F4C5C))

/** Couleurs des pochettes déjà analysées (par image), pour ne jamais refaire le calcul. */
private val bmpColorCache = android.util.LruCache<Int, CoverColors>(60)

/**
 * Couleurs d'une pochette. L'analyse se fait en arrière-plan : pendant ce temps on garde les couleurs
 * d'avant (le fond fait ensuite un fondu), au lieu de bloquer l'écran au moment où le son change.
 */
@Composable
fun rememberCoverColors(art: Bitmap?): CoverColors {
    val key = art?.let { System.identityHashCode(it) }
    val cached = key?.let { bmpColorCache.get(it) }
    var last by remember { mutableStateOf(cached ?: DefaultCover) }
    androidx.compose.runtime.LaunchedEffect(key) {
        if (art == null || key == null) { last = DefaultCover; return@LaunchedEffect }
        val c = bmpColorCache.get(key) ?: kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) { paletteOf(art) }
        bmpColorCache.put(key, c)
        last = c
    }
    return cached ?: last
}

/** Couleurs déjà calculées, par lien : en revenant sur une page, rien n'est recalculé. */
private val urlColorCache = android.util.LruCache<String, CoverColors>(300)

private fun paletteOf(art: Bitmap): CoverColors = try {
    val p = Palette.from(art).maximumColorCount(16).generate()
    fun sw(vararg list: Palette.Swatch?) = list.firstOrNull { it != null }?.let { Color(it.rgb) }
    CoverColors(
        a = sw(p.vibrantSwatch, p.dominantSwatch, p.mutedSwatch) ?: DefaultCover.a,
        b = sw(p.darkVibrantSwatch, p.darkMutedSwatch, p.dominantSwatch) ?: DefaultCover.b,
        c = sw(p.mutedSwatch, p.lightMutedSwatch, p.darkMutedSwatch) ?: DefaultCover.c,
    )
} catch (e: Exception) { DefaultCover }

/**
 * Couleurs d'une pochette distante (playlist…), téléchargée en petit juste pour l'analyse.
 * Le calcul se fait hors de l'écran (fil d'arrière-plan) et reste en mémoire : plus de saccade en défilant.
 */
@Composable
fun rememberUrlCoverColors(url: String?): CoverColors {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    var colors by remember(url) { mutableStateOf(url?.let { urlColorCache.get(it) } ?: DefaultCover) }
    androidx.compose.runtime.LaunchedEffect(url) {
        if (url == null || urlColorCache.get(url) != null) return@LaunchedEffect
        val req = coil.request.ImageRequest.Builder(ctx).data(url).size(160).allowHardware(false).build()
        val result = coil.Coil.imageLoader(ctx).execute(req)
        val bmp = (result.drawable as? android.graphics.drawable.BitmapDrawable)?.bitmap ?: return@LaunchedEffect
        val c = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) { paletteOf(bmp) }
        urlColorCache.put(url, c)
        colors = c
    }
    return colors
}

/**
 * Fond « dégradé maillé » : grosses taches de lumière aux couleurs de la pochette.
 * Dessiné avec des dégradés radiaux, donc pas besoin du flou d'Android 12.
 */
@Composable
fun Ambient(colors: CoverColors, strength: Float, modifier: Modifier = Modifier, animated: Boolean = false, themeable: Boolean = false, header: Boolean = false) {
    // mode économie : fond figé
    val flagsNow = com.theo.remote.Features.flags.collectAsState().value
    // look Noir : juste un fond noir, sans lueurs
    if (flagsNow.look == "noir") { Box(modifier.fillMaxSize().background(Color.Black)); return }
    // style Pochette : fond noir uni ; en tête de page, la couleur de la pochette qui se fond dans le noir
    if (flagsNow.flatStyle && (themeable || header)) {
        val top by animateColorAsState(androidx.compose.ui.graphics.lerp(colors.a, Color.Black, 0.38f), SongChange.spec(), label = "top")
        Box(modifier.fillMaxSize().background(Ink)) {
            if (header) Box(
                Modifier.fillMaxWidth().height(460.dp)
                    .background(Brush.verticalGradient(listOf(top, top.copy(alpha = 0.55f), Ink))),
            )
        }
        return
    }
    val eco = flagsNow.eco
    // noir pur : les lueurs restent, mais plus discrètes
    val amoledK = if (flagsNow.amoled) 0.45f else 1f
    // les taches de lumière dérivent lentement (comme le fond animé d'Apple Music)
    val drift = if (animated && !eco) {
        val t = androidx.compose.animation.core.rememberInfiniteTransition(label = "drift")
        t.animateFloat(
            initialValue = 0f,
            targetValue = (2 * Math.PI).toFloat(),
            animationSpec = androidx.compose.animation.core.infiniteRepeatable(
                tween(26_000, easing = androidx.compose.animation.core.LinearEasing),
            ),
            label = "driftT",
        )
    } else null
    // fond débloqué avec les récompenses (écran principal et panneaux)
    val eqBg = com.theo.remote.Rewards.equipped.collectAsState().value["bg"]
    com.theo.remote.Rewards.xp.collectAsState().value
    val bgTheme = if (themeable && flagsNow.rewards && eqBg != null && com.theo.remote.Rewards.unlocked(eqBg)) eqBg else null
    val themed = when (bgTheme) {
        "bg:aurora" -> CoverColors(Color(0xFF1FD1A0), Color(0xFF7B4DFF), Color(0xFF0F6E8C))
        "bg:stars" -> CoverColors(Color(0xFF1B2450), Color(0xFF2C1F5E), Color(0xFF0B1630))
        "bg:sunset" -> CoverColors(Color(0xFFFF7A45), Color(0xFFE2457A), Color(0xFF5B2A8C))
        else -> colors
    }
    // changement de son en douceur (option) : les couleurs du fond glissent lentement de l'une à l'autre
    val a by animateColorAsState(themed.a, SongChange.spec(), label = "a")
    val b by animateColorAsState(themed.b, SongChange.spec(), label = "b")
    val c by animateColorAsState(themed.c, SongChange.spec(), label = "c")
    val stars = remember(bgTheme) {
        if (bgTheme != "bg:stars") emptyList() else {
            val r = kotlin.random.Random(42)
            List(70) { floatArrayOf(r.nextFloat(), r.nextFloat(), 0.6f + r.nextFloat() * 1.6f, 0.25f + r.nextFloat() * 0.6f) }
        }
    }
    val s by animateFloatAsState(strength * amoledK, tween(500), label = "s")
    // les dégradés ne sont recréés que quand les couleurs changent ; à chaque image on ne fait que
    // déplacer et agrandir des formes déjà prêtes (bien moins de travail pour le téléphone)
    Box(
        modifier.fillMaxSize().background(Ink).drawWithCache {
            val w = size.width
            val h = size.height
            val k = s
            fun mk(color: Color, r: Float, alpha: Float) = Brush.radialGradient(
                colors = listOf(color.copy(alpha = alpha * k), color.copy(alpha = alpha * k * 0.4f), Color.Transparent),
                center = Offset.Zero,
                radius = r,
            )
            val rA = w * 1.0f; val rB1 = w * 0.95f; val rB2 = w * 1.05f; val rC = w * 0.85f
            val bA = mk(a, rA, 0.95f)
            val bB1 = mk(b, rB1, 0.9f)
            val bB2 = mk(b, rB2, 0.7f)
            val bC = mk(c, rC, 0.85f)
            val fade = if (themeable || header) Brush.verticalGradient(
                0f to Color.Transparent, 0.35f to Ink.copy(alpha = 0.35f), 0.7f to Ink.copy(alpha = 0.82f), 1f to Ink,
            ) else null
            onDrawBehind {
                val p = drift?.value ?: 0f
                val m = if (drift != null) 1f else 0f
                fun dx(q: Float, ph: Float) = m * w * 0.16f * kotlin.math.sin(p * q + ph)
                fun dy(q: Float, ph: Float) = m * h * 0.10f * kotlin.math.cos(p * q + ph)
                fun pulse(q: Float, ph: Float) = 1f + m * 0.12f * kotlin.math.sin(p * q + ph)
                fun blob(brush: Brush, r: Float, cx: Float, cy: Float, sc: Float) {
                    translate(cx, cy) {
                        scale(sc, sc, pivot = Offset.Zero) { drawCircle(brush, radius = r, center = Offset.Zero) }
                    }
                }
                blob(bA, rA, w * 0.05f + dx(1f, 0f), h * 0.08f + dy(1f, 0f), pulse(2f, 0.5f))
                blob(bB1, rB1, w * 1.05f + dx(1f, 2f), h * 0.38f + dy(2f, 1f), pulse(1f, 2f))
                blob(bB2, rB2, w * 0.15f + dx(2f, 4f), h * 1.0f + dy(1f, 3f), pulse(1f, 4f))
                blob(bC, rC, w * 0.95f + dx(1f, 5f), h * 0.95f + dy(2f, 5f), pulse(2f, 1f))
                drawRect(Color.Black.copy(alpha = 0.22f))
                // écrans principaux : la lumière de la pochette vient d'en haut et se fond dans le noir plus bas
                if (fade != null) drawRect(fade)
                stars.forEach { st -> drawCircle(Color.White.copy(alpha = st[3]), radius = st[2], center = Offset(st[0] * w, st[1] * h)) }
            }
        },
    )
}

// ---------------------------------------------------------------- images

@Composable
fun Cover(
    bitmap: Bitmap? = null,
    model: Any? = null,
    radius: Dp,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier
            .clip(RoundedCornerShape(radius))
            .background(Color.White.copy(alpha = 0.07f)),
    ) {
        when {
            bitmap != null -> Image(
                // conversion faite une seule fois par image (pas à chaque image de l'animation ou du défilement)
                bitmap = remember(bitmap) { bitmap.asImageBitmap() },
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
            model != null -> AsyncImage(
                model = model,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

// ---------------------------------------------------------------- barre épaisse (progression / volume)

@Composable
fun ThickBar(
    value: Float,
    onChange: (Float) -> Unit,
    onFinished: (Float) -> Unit,
    modifier: Modifier = Modifier,
    height: Dp = 7.dp,
    enabled: Boolean = true,
) {
    var drag by remember { mutableStateOf<Float?>(null) }
    val change by rememberUpdatedState(onChange)
    val finished by rememberUpdatedState(onFinished)
    val shown = (drag ?: value).coerceIn(0f, 1f)
    val grow by animateFloatAsState(if (drag != null) 1.6f else 1f, label = "grow")

    BoxWithConstraints(
        modifier
            .fillMaxWidth()
            .height(28.dp)
            .then(
                if (!enabled) Modifier else Modifier
                    .pointerInput(Unit) {
                        detectTapGestures { o ->
                            val v = (o.x / size.width).coerceIn(0f, 1f)
                            finished(v)
                        }
                    }
                    .pointerInput(Unit) {
                        detectHorizontalDragGestures(
                            onDragStart = { o -> drag = (o.x / size.width).coerceIn(0f, 1f) },
                            onDragEnd = { drag?.let { finished(it) }; drag = null },
                            onDragCancel = { drag = null },
                        ) { change2, _ ->
                            val v = (change2.position.x / size.width).coerceIn(0f, 1f)
                            drag = v
                            change(v)
                        }
                    }
            ),
        contentAlignment = Alignment.Center,
    ) {
        val shape = PillShape
        val local = rememberBackdrop()
        Box(
            Modifier
                .fillMaxWidth()
                .height(height * grow)
                .backdropSource(local)
                .clip(shape)
                .background(Color.White.copy(alpha = 0.22f)),
        ) {
            Box(
                Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(shown)
                    .background(Color.White.copy(alpha = if (drag != null) 0.95f else 0.75f)),
            )
        }
        // verre liquide : pendant qu'on fait glisser, une goutte de verre suit le doigt, grossit la barre
        // dessous et s'étire quand on va vite
        if (liquidOn()) {
            val show by animateFloatAsState(if (drag != null) 1f else 0f, spring(dampingRatio = 0.6f, stiffness = 500f), label = "drop")
            if (show > 0.01f) {
                val follow by animateFloatAsState(shown, spring(dampingRatio = 0.7f, stiffness = 900f), label = "dropX")
                val stretch = (kotlin.math.abs(shown - follow) * 6f).coerceIn(0f, 0.8f)
                val w = 34.dp * (1f + stretch)
                val h = 22.dp * (1f - 0.25f * stretch)
                Box(
                    Modifier
                        .align(Alignment.CenterStart)
                        .offset(x = maxWidth * follow - w / 2)
                        .size(w, h)
                        .graphicsLayer { scaleX = 0.4f + 0.6f * show; scaleY = 0.4f + 0.6f * show; alpha = show.coerceIn(0f, 1f) }
                        .shadow(8.dp, shape)
                        .clip(shape),
                ) {
                    LiquidGlass(local, shape, cornerRadius = 11.dp, modifier = Modifier.matchParentSize(), blur = 0.dp, depth = 8.dp, refraction = 5.dp, chroma = 0.3f, zoom = 1.35f, spec = 1.3f)
                    Box(Modifier.matchParentSize().background(Color.White.copy(alpha = 0.06f)))
                }
            }
        }
    }
}

fun fmt(ms: Long): String {
    val total = (ms / 1000).coerceAtLeast(0)
    return "%d:%02d".format(total / 60, total % 60)
}

/**
 * Fond du lecteur : la pochette du son en plein écran, très floutée et assombrie pour que le texte reste lisible.
 * Le flou marche sur tous les téléphones (pochette réduite puis agrandie), plus doux encore sur Android 12+.
 */
@Composable
fun BlurredCover(art: android.graphics.Bitmap?, modifier: Modifier = Modifier, animated: Boolean = false) {
    // look Noir : pas de pochette floutée, juste du noir
    if (com.theo.remote.Features.flags.collectAsState().value.look == "noir") { Box(modifier.fillMaxSize().background(Color.Black)); return }
    // refonte : la pochette floutée dérive très lentement (le flou n'est pas recalculé, seule l'image bouge)
    val drift = if (animated) {
        val tr = androidx.compose.animation.core.rememberInfiniteTransition(label = "drift")
        tr.animateFloat(0f, 1f, androidx.compose.animation.core.infiniteRepeatable(androidx.compose.animation.core.tween(24_000, easing = androidx.compose.animation.core.LinearEasing), androidx.compose.animation.core.RepeatMode.Reverse), label = "driftT")
    } else null
    Box(modifier.fillMaxSize().background(Color.Black).clipToBounds()) {
        androidx.compose.animation.Crossfade(
            targetState = art, animationSpec = SongChange.spec(), label = "blurCover",
            modifier = Modifier.fillMaxSize().graphicsLayer {
                val d = drift?.value ?: return@graphicsLayer
                val k = (d - 0.5f) * 2f
                scaleX = 1.12f + 0.10f * d; scaleY = scaleX
                translationX = size.width * 0.06f * k
                translationY = -size.height * 0.04f * k
                rotationZ = 4f * k
            },
        ) { a ->
            if (a != null) {
                // une toute petite version de la pochette, agrandie : déjà floue, et légère à dessiner
                val tiny = remember(a) { runCatching { preBlurred(a).asImageBitmap() }.getOrNull() }
                if (tiny != null) androidx.compose.foundation.Image(
                    bitmap = tiny,
                    contentDescription = null,
                    contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                    filterQuality = androidx.compose.ui.graphics.FilterQuality.Low,
                    modifier = Modifier.fillMaxSize().graphicsLayer { scaleX = 1.25f; scaleY = 1.25f },
                )
            }
        }
        // voile sombre, plus marqué en bas (là où sont les boutons)
        Box(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.30f), Color.Black.copy(alpha = 0.42f), Color.Black.copy(alpha = 0.62f))),
            ),
        )
    }
}


/**
 * La pochette floutée une seule fois, en petit (réduite, puis flou en boîte sur trois passes) :
 * agrandie à l'écran elle reste douce, et rien n'est recalculé pendant les animations.
 */
private val preBlurCache = android.util.LruCache<android.graphics.Bitmap, android.graphics.Bitmap>(6)

internal fun preBlurred(src: android.graphics.Bitmap): android.graphics.Bitmap {
    preBlurCache.get(src)?.let { return it }
    val n = 72
    val small = android.graphics.Bitmap.createScaledBitmap(
        android.graphics.Bitmap.createScaledBitmap(src, 24, 24, true), n, n, true,
    )
    val px = IntArray(n * n)
    small.getPixels(px, 0, n, 0, 0, n, n)
    val tmp = IntArray(n * n)
    val r = 4
    repeat(3) {
        // horizontal puis vertical
        for (pass in 0..1) {
            val from = if (pass == 0) px else tmp
            val to = if (pass == 0) tmp else px
            for (line in 0 until n) {
                var ra = 0; var rr = 0; var rg = 0; var rb = 0
                fun at(i: Int): Int { val j = i.coerceIn(0, n - 1); return if (pass == 0) from[line * n + j] else from[j * n + line] }
                for (i in -r..r) { val c = at(i); ra += c ushr 24; rr += (c shr 16) and 255; rg += (c shr 8) and 255; rb += c and 255 }
                val d = 2 * r + 1
                for (i in 0 until n) {
                    val idx = if (pass == 0) line * n + i else i * n + line
                    to[idx] = ((ra / d) shl 24) or ((rr / d) shl 16) or ((rg / d) shl 8) or (rb / d)
                    val out = at(i - r); val inn = at(i + r + 1)
                    ra += (inn ushr 24) - (out ushr 24)
                    rr += ((inn shr 16) and 255) - ((out shr 16) and 255)
                    rg += ((inn shr 8) and 255) - ((out shr 8) and 255)
                    rb += (inn and 255) - (out and 255)
                }
            }
        }
    }
    val out = android.graphics.Bitmap.createBitmap(px, n, n, android.graphics.Bitmap.Config.ARGB_8888)
    preBlurCache.put(src, out)
    return out
}

// ---------------------------------------------------------------- look Studio

/** Graisses : en Studio, plus de Black ni d'ExtraBold, le gras suffit (comme Apple Music). */
object Wt {
    val Black: androidx.compose.ui.text.font.FontWeight get() = if (studioOn) androidx.compose.ui.text.font.FontWeight.Bold else androidx.compose.ui.text.font.FontWeight.Black
    val ExtraBold: androidx.compose.ui.text.font.FontWeight get() = if (studioOn) androidx.compose.ui.text.font.FontWeight.Bold else androidx.compose.ui.text.font.FontWeight.ExtraBold
}

/** Ombre : en Studio, toujours noire et plus légère (pas de lueur colorée). */
fun Modifier.studioShadow(
    elevation: androidx.compose.ui.unit.Dp,
    shape: Shape = androidx.compose.ui.graphics.RectangleShape,
    clip: Boolean = elevation > 0.dp,
    ambientColor: Color = androidx.compose.ui.graphics.DefaultShadowColor,
    spotColor: Color = androidx.compose.ui.graphics.DefaultShadowColor,
): Modifier =
    if (studioOn) this.shadow(elevation * 0.6f, shape, clip, Color.Black, Color.Black)
    else this.shadow(elevation, shape, clip, ambientColor, spotColor)
