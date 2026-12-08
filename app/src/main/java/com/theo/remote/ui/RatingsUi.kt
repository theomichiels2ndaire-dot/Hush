package com.theo.remote.ui

import com.theo.remote.playTitle

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material.icons.rounded.Close
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.composed
import androidx.compose.animation.core.animateFloat
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.theo.remote.Ratings
import com.theo.remote.Player
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

// ---------------------------------------------------------------- étoiles

/** Une étoile remplie à [fill] (0, 0.5 ou 1). */
@Composable
private fun StarIcon(fill: Float, size: Dp, color: Color) {
    Box(Modifier.size(size)) {
        Icon(HI.Star, contentDescription = null, tint = Color.White.copy(alpha = 0.16f), modifier = Modifier.size(size))
        if (fill > 0f) Icon(
            HI.Star, contentDescription = null, tint = color,
            modifier = Modifier.size(size).drawWithContent { clipRect(right = this.size.width * fill) { this@drawWithContent.drawContent() } },
        )
    }
}

/** Note en lecture seule. */
@Composable
fun Stars(stars: Float, size: Dp = 14.dp, color: Color = Txt) {
    Row(horizontalArrangement = Arrangement.spacedBy(1.dp)) {
        for (i in 1..5) StarIcon((stars - (i - 1)).coerceIn(0f, 1f).let { if (it in 0.01f..0.99f) 0.5f else it }, size, color)
    }
}

/** Étoiles à toucher : moitié gauche = demi-étoile, moitié droite = étoile pleine. */
@Composable
private fun StarPicker(stars: Float, color: Color, onChange: (Float) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        for (i in 1..5) {
            val fill = (stars - (i - 1)).coerceIn(0f, 1f)
            // les étoiles s'allument une par une, avec un petit rebond
            val af by androidx.compose.animation.core.animateFloatAsState(fill, androidx.compose.animation.core.tween(170, delayMillis = (i - 1) * 45), label = "starFill$i")
            val sc by androidx.compose.animation.core.animateFloatAsState(if (fill > 0f) 1f else 0.88f, androidx.compose.animation.core.spring(dampingRatio = 0.5f, stiffness = 420f), label = "starScale$i")
            Box(
                Modifier.size(44.dp).pointerInput(i) {
                    detectTapGestures { o -> onChange(if (o.x < size.width / 2f) i - 0.5f else i.toFloat()) }
                }.graphicsLayer { scaleX = sc; scaleY = sc },
                contentAlignment = Alignment.Center,
            ) { StarIcon(af, 38.dp, color) }
        }
    }
}

// ---------------------------------------------------------------- diamant (6e étoile)

val DiaA = Color(0xFF8FE9FF)
private val DiaB = Color(0xFFC9B8FF)

/** Le diamant : éteint (contour) ou allumé, avec un reflet qui passe en boucle. */
@Composable
fun DiamondIcon(size: androidx.compose.ui.unit.Dp, lit: Boolean) {
    val t = androidx.compose.animation.core.rememberInfiniteTransition(label = "diaShine")
    val k by t.animateFloat(0f, 1f, androidx.compose.animation.core.infiniteRepeatable(androidx.compose.animation.core.tween(2200, easing = androidx.compose.animation.core.LinearEasing)), label = "diaK")
    androidx.compose.foundation.Canvas(Modifier.size(size)) {
        val w = this.size.width; val h = this.size.height
        val path = androidx.compose.ui.graphics.Path().apply {
            moveTo(w * 0.22f, h * 0.18f); lineTo(w * 0.78f, h * 0.18f); lineTo(w * 0.96f, h * 0.40f)
            lineTo(w * 0.5f, h * 0.92f); lineTo(w * 0.04f, h * 0.40f); close()
        }
        if (!lit) {
            drawPath(path, Color.White.copy(alpha = 0.35f), style = androidx.compose.ui.graphics.drawscope.Stroke(w * 0.06f, join = androidx.compose.ui.graphics.StrokeJoin.Round))
            return@Canvas
        }
        val sx = -w + k * w * 3f
        drawPath(path, androidx.compose.ui.graphics.Brush.linearGradient(listOf(DiaA, Color.White, DiaB, DiaA), start = androidx.compose.ui.geometry.Offset(sx, 0f), end = androidx.compose.ui.geometry.Offset(sx + w, h), tileMode = androidx.compose.ui.graphics.TileMode.Mirror))
        // facettes
        val facet = Color.White.copy(alpha = 0.55f)
        val sw = w * 0.035f
        drawLine(facet, androidx.compose.ui.geometry.Offset(w * 0.04f, h * 0.40f), androidx.compose.ui.geometry.Offset(w * 0.96f, h * 0.40f), sw)
        drawLine(facet, androidx.compose.ui.geometry.Offset(w * 0.36f, h * 0.18f), androidx.compose.ui.geometry.Offset(w * 0.5f, h * 0.92f), sw)
        drawLine(facet, androidx.compose.ui.geometry.Offset(w * 0.64f, h * 0.18f), androidx.compose.ui.geometry.Offset(w * 0.5f, h * 0.92f), sw)
    }
}

/** Le son est-il en diamant ? */
@Composable
fun isDiamond(title: String?, artist: String?): Boolean {
    if (title.isNullOrBlank()) return false
    val items by Ratings.items.collectAsState()
    return remember(items, title, artist) { Ratings.track(title, artist.orEmpty())?.diamond == true }
}

/**
 * Son en diamant : un cadre qui brille (rien sinon).
 * [row] : autour de toute la ligne, avec un léger reflet de couleur dans le fond.
 * [glint] : en plus, un éclat qui balaie la pochette et des étincelles (lecteur, mini-lecteur).
 */
fun Modifier.diamondFrame(
    title: String?, artist: String?, radius: androidx.compose.ui.unit.Dp,
    row: Boolean = false, glint: Boolean = false,
): Modifier = composed {
    if (!isDiamond(title, artist)) return@composed this
    val t = androidx.compose.animation.core.rememberInfiniteTransition(label = "diaFrame")
    val k by t.animateFloat(0f, 1f, androidx.compose.animation.core.infiniteRepeatable(androidx.compose.animation.core.tween(2600, easing = androidx.compose.animation.core.LinearEasing)), label = "diaFrameK")
    val g by t.animateFloat(0f, 1f, androidx.compose.animation.core.infiniteRepeatable(androidx.compose.animation.core.tween(3400, easing = androidx.compose.animation.core.LinearEasing)), label = "diaGlint")
    this.drawWithContent {
        val w = size.width; val h = size.height
        val r = androidx.compose.ui.geometry.CornerRadius(radius.toPx())
        val sx = -w + k * w * 3f
        val brush = androidx.compose.ui.graphics.Brush.linearGradient(listOf(DiaA, Color.White, DiaB, DiaA), start = androidx.compose.ui.geometry.Offset(sx, 0f), end = androidx.compose.ui.geometry.Offset(sx + w, h), tileMode = androidx.compose.ui.graphics.TileMode.Mirror)
        if (row) {
            // reflet glacé dans le fond de la ligne
            drawRoundRect(
                androidx.compose.ui.graphics.Brush.linearGradient(
                    listOf(DiaA.copy(alpha = 0.13f), DiaB.copy(alpha = 0.06f), DiaA.copy(alpha = 0.11f)),
                    start = androidx.compose.ui.geometry.Offset(sx, 0f), end = androidx.compose.ui.geometry.Offset(sx + w, h),
                    tileMode = androidx.compose.ui.graphics.TileMode.Mirror,
                ),
                cornerRadius = r,
            )
        }
        drawContent()
        val sw = maxOf((if (row) 1.6 else 2.5).dp.toPx(), minOf(w, h) * 0.012f)
        if (glint) {
            // éclat qui balaie la pochette en diagonale, puis une pause
            val p = (g * 1.6f - 0.3f)
            if (p in -0.3f..1.3f) {
                val cx = p * (w + h)
                drawRoundRect(
                    androidx.compose.ui.graphics.Brush.linearGradient(
                        0f to Color.Transparent, 0.42f to Color.Transparent,
                        0.5f to Color.White.copy(alpha = 0.32f),
                        0.58f to Color.Transparent, 1f to Color.Transparent,
                        start = androidx.compose.ui.geometry.Offset(cx - h, 0f), end = androidx.compose.ui.geometry.Offset(cx, h),
                    ),
                    cornerRadius = r,
                )
            }
            // voile irisé très léger
            drawRoundRect(androidx.compose.ui.graphics.Brush.linearGradient(listOf(DiaA.copy(alpha = 0.10f), Color.Transparent, DiaB.copy(alpha = 0.10f)), start = androidx.compose.ui.geometry.Offset.Zero, end = androidx.compose.ui.geometry.Offset(w, h)), cornerRadius = r)
        }
        drawRoundRect(DiaA.copy(alpha = 0.25f + 0.15f * kotlin.math.sin(k * 6.283f)), cornerRadius = r, style = androidx.compose.ui.graphics.drawscope.Stroke(sw * 3f))
        drawRoundRect(brush, topLeft = androidx.compose.ui.geometry.Offset(sw / 2, sw / 2), size = androidx.compose.ui.geometry.Size(w - sw, h - sw), cornerRadius = r, style = androidx.compose.ui.graphics.drawscope.Stroke(sw))
        // étincelles qui scintillent
        val spots = if (glint) listOf(0.86f to 0.12f, 0.14f to 0.80f, 0.70f to 0.88f, 0.30f to 0.18f) else listOf(1f to 0f)
        spots.forEachIndexed { i, (fx, fy) ->
            val a = (kotlin.math.sin((k * 2f + i * 0.37f) * 6.283f) * 0.5f + 0.5f)
            val c = if (glint) androidx.compose.ui.geometry.Offset(w * fx, h * fy)
                    else androidx.compose.ui.geometry.Offset(w - sw * 2.4f - (if (row) h * 0.15f else 0f), sw * 2.4f + (if (row) h * 0.12f else 0f))
            val base = if (glint) minOf(w, h) * 0.035f else sw * 2.4f
            val len = base * (0.5f + a * 0.7f)
            val col = Color.White.copy(alpha = a)
            drawLine(col, c.copy(x = c.x - len), c.copy(x = c.x + len), sw * 0.7f, cap = androidx.compose.ui.graphics.StrokeCap.Round)
            drawLine(col, c.copy(y = c.y - len), c.copy(y = c.y + len), sw * 0.7f, cap = androidx.compose.ui.graphics.StrokeCap.Round)
            if (glint) drawCircle(col.copy(alpha = a * 0.35f), len * 0.45f, c)
        }
    }
}

fun starsLabel(s: Float): String = (if (s % 1f == 0f) s.toInt().toString() else s.toString().replace('.', ',')) + "/5"

/** Petite note à côté d'un son dans les listes (rien si pas noté ou option coupée). */
@Composable
fun RatingBadge(title: String, artist: String, color: Color = Txt2) {
    // le rang de la carte du son (losange), puis la note
    CardRankBadge(title, artist)
    RatingStars(title, artist, color)
}

@Composable
private fun RatingStars(title: String, artist: String, color: Color) {
    val flags by com.theo.remote.Features.flags.collectAsState()
    if (!flags.ratings || !flags.ratingsEverywhere) return
    val items by Ratings.items.collectAsState()
    val e = remember(items, title, artist) { Ratings.track(title, artist) } ?: return
    if (e.diamond) { Box(Modifier.padding(horizontal = 6.dp)) { DiamondIcon(16.dp, lit = true) }; return }
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 6.dp)) {
        Icon(HI.Star, contentDescription = "Ta note", tint = color, modifier = Modifier.size(13.dp))
        Spacer(Modifier.width(2.dp))
        Text(starsLabel(e.stars).removeSuffix("/5"), color = color, fontSize = 12.sp, fontWeight = FontWeight.Bold)
    }
}

// ---------------------------------------------------------------- noter

@Composable
fun RateDialog() {
    val t by Ratings.editing.collectAsState()
    val target = t ?: return
    val old = remember(target) { Ratings.get(target.kind, target.title, target.artist) }
    var stars by remember(target) { mutableFloatStateOf(old?.stars ?: 0f) }
    var text by remember(target) { mutableStateOf(old?.review.orEmpty()) }
    var diamond by remember(target) { mutableStateOf(old?.diamond == true) }
    fun close() { Ratings.editing.value = null }
    androidx.activity.compose.BackHandler { close() }
    // fenêtre dans l'appli (plus une fenêtre Android à part) : une plaque de verre qui flotte en bas
    Box(Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.35f)).bounceClick(pressedScale = 1f) { close() })
        GlassPlate(
            Rounded(30), 30.dp,
            Modifier.align(Alignment.BottomCenter).navigationBarsPadding().imePadding().padding(10.dp).fillMaxWidth(),
        ) {
        Column(
            Modifier.fillMaxWidth().padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Cover(model = target.cover, radius = 8.dp, modifier = Modifier.size(56.dp))
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(if (target.kind == Ratings.Kind.Album) "Noter l'album" else "Noter le son", color = Txt2, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    Text(target.title, color = Txt, fontSize = 17.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(target.artist, color = Txt2, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    StarPicker(stars, Txt) { stars = it; diamond = false }
                    // 6e étoile : le diamant (masterclass), seulement pour un son
                    if (target.kind == Ratings.Kind.Track) {
                        val dsc by androidx.compose.animation.core.animateFloatAsState(if (diamond) 1.15f else 0.9f, androidx.compose.animation.core.spring(dampingRatio = 0.45f, stiffness = 380f), label = "dia")
                        Box(
                            Modifier.size(48.dp).pointerInput(Unit) { detectTapGestures { diamond = !diamond; if (diamond) stars = 5f } }
                                .graphicsLayer { scaleX = dsc; scaleY = dsc },
                            contentAlignment = Alignment.Center,
                        ) { DiamondIcon(40.dp, lit = diamond) }
                    }
                }
                Text(
                    if (diamond) "Masterclass" else if (stars == 0f) "Touche une étoile" else starsLabel(stars),
                    color = if (diamond) DiaA else if (stars == 0f) Txt3 else Txt, fontSize = 15.sp, fontWeight = FontWeight.Bold,
                )
            }
            Box(
                Modifier.fillMaxWidth().heightIn(min = 80.dp).clip(RoundedCornerShape(12.dp)).background(Color.White.copy(alpha = 0.06f)).padding(12.dp),
            ) {
                if (text.isEmpty()) Text("Ton avis en une phrase (facultatif)", color = Txt3, fontSize = 15.sp)
                BasicTextField(
                    value = text, onValueChange = { text = it.replace("\n", " ").take(280) },
                    textStyle = TextStyle(color = Txt, fontSize = 15.sp, lineHeight = 21.sp),
                    cursorBrush = SolidColor(Txt),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PillButton("Garder") {
                    if (stars > 0f) {
                        Ratings.set(target, stars, text, diamond); close()
                        Player.showToast(if (diamond) "Diamant : masterclass" else "Noté ${starsLabel(stars)}")
                    } else Player.showToast("Choisis d'abord une note")
                }
                if (old != null) PillButton("Effacer", filled = false) { Ratings.remove(target); close() }
                else PillButton("Annuler", filled = false) { close() }
            }
        }
        }
    }
}

// ---------------------------------------------------------------- sur la page album

@Composable
fun AlbumRatingCard(title: String, artist: String, cover: String?, accent: Color, modifier: Modifier = Modifier) {
    if (!com.theo.remote.Features.flags.collectAsState().value.ratings || title.isBlank()) return
    val items by Ratings.items.collectAsState()
    val e = items[Ratings.keyOf(Ratings.Kind.Album, title, artist)]
    Column(
        modifier.fillMaxWidth().clip(Rounded(14)).background(Surface2)
            .bounceClick(pressedScale = 0.98f) { Ratings.edit(Ratings.Kind.Album, title, artist, cover) }.padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (e == null) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Noter l'album", color = Txt, fontSize = 17.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.weight(1f))
                Stars(0f, 18.dp, accent)
            }
        } else {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Ta note", color = Txt, fontSize = 17.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.weight(1f))
                Stars(e.stars, 18.dp, accent)
            }
            if (e.review.isNotBlank()) Text(e.review, color = Txt2, fontSize = 13.sp, lineHeight = 20.sp)
        }
    }
}

// ---------------------------------------------------------------- dans la biblio

@Composable
fun RatingsLibRow() {
    if (!com.theo.remote.Features.flags.collectAsState().value.ratings) return
    val items by Ratings.items.collectAsState()
    val albums = items.values.count { it.kind == Ratings.Kind.Album }
    val tracks = items.size - albums
    Row(
        Modifier.fillMaxWidth().clip(Rounded(14)).background(Surface2)
            .bounceClick(pressedScale = 0.97f) { Panels.show(Panels.Kind.Ratings) }.padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(HI.Star, contentDescription = null, tint = Txt, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text("Mes notes", color = Txt, fontSize = 17.sp, fontWeight = FontWeight.ExtraBold)
            Text(
                if (items.isEmpty()) "Note tes albums et tes sons sur 5"
                else "$albums album${if (albums > 1) "s" else ""} · $tracks son${if (tracks > 1) "s" else ""}",
                color = Txt2, fontSize = 13.sp,
            )
        }
    }
}

// ---------------------------------------------------------------- page « Mes notes »

@Composable
fun RatingsPanel() {
    val items by Ratings.items.collectAsState()
    val open = LocalOpenDetail.current
    var tab by remember { mutableIntStateOf(0) }      // 0 albums, 1 sons
    var sort by remember { mutableIntStateOf(0) }     // 0 note, 1 date
    val kind = if (tab == 0) Ratings.Kind.Album else Ratings.Kind.Track
    val list = remember(items, tab, sort) {
        val l = items.values.filter { it.kind == kind }
        if (sort == 0) l.sortedWith(compareByDescending<Ratings.Entry> { it.stars }.thenByDescending { it.at })
        else l.sortedByDescending { it.at }
    }
    val state = rememberLazyListState()
    DismissWhenAtTop(state)
    val fmt = remember { SimpleDateFormat("d MMM yyyy", Locale.FRANCE) }
    LazyColumn(
        Modifier.fillMaxSize().statusBarsPadding(), state = state,
        contentPadding = PaddingValues(start = Space.gutter, end = Space.gutter, bottom = 80.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        item {
            PanelTitle("Mes notes")
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                Chip("Albums", tab == 0) { tab = 0 }
                Chip("Sons", tab == 1) { tab = 1 }
                Spacer(Modifier.weight(1f))
                Chip("Note", sort == 0) { sort = 0 }
                Chip("Date", sort == 1) { sort = 1 }
            }
            Spacer(Modifier.height(Space.m))
        }
        if (list.isEmpty()) item {
            EmptyState(
                if (tab == 0) "Aucun album noté" else "Aucun son noté",
                if (tab == 0) "Ouvre un album et touche Noter l'album." else "Appui long sur un son, ou menu ⋯ du lecteur, puis Noter ce son.",
            )
        }
        items(list, key = { it.key }) { e ->
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                    .bounceClick(pressedScale = 0.98f, onLongClick = { Ratings.edit(e.kind, e.title, e.artist, e.cover) }) {
                        if (e.kind == Ratings.Kind.Album) { Panels.closeAll(); open(Detail.AlbumByName(e.title, e.artist)) }
                        else Player.playTitle(e.title, e.artist)
                    }
                    .padding(vertical = 8.dp),
                verticalAlignment = Alignment.Top,
            ) {
                Cover(model = e.cover, radius = 6.dp, modifier = Modifier.size(if (e.kind == Ratings.Kind.Album) 64.dp else 52.dp))
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(e.title, color = Txt, fontSize = 17.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(e.artist, color = Txt2, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Stars(e.stars, 14.dp)
                        Spacer(Modifier.width(8.dp))
                        Text(fmt.format(Date(e.at)), color = Txt3, fontSize = 12.sp)
                    }
                    if (e.review.isNotBlank()) Text(e.review, color = Txt2, fontSize = 13.sp, lineHeight = 19.sp, maxLines = 3, overflow = TextOverflow.Ellipsis)
                }
            }
        }
        if (list.isNotEmpty()) item {
            Text("Appui long pour modifier une note", color = Txt3, fontSize = 12.sp, modifier = Modifier.padding(top = 10.dp))
        }
    }
}

@Composable
private fun Chip(label: String, on: Boolean, onClick: () -> Unit) {
    Text(
        label, color = if (on) Ink else Txt, fontSize = 13.sp, fontWeight = FontWeight.Bold,
        modifier = Modifier.clip(RoundedCornerShape(12.dp)).background(if (on) Txt else Color.White.copy(alpha = 0.08f))
            .bounceClick(onClick = onClick).padding(horizontal = 12.dp, vertical = 8.dp),
    )
}

// ---------------------------------------------------------------- étoile rapide du lecteur

/**
 * Étoile à côté de « Paroles » : une touche ouvre la fenêtre de note ;
 * on reste appuyé → 5 étoiles verticales, on glisse vers le haut pour noter, on lâche pour garder.
 */
@Composable
fun QuickRateStar(title: String?, artist: String?) {
    if (title.isNullOrBlank()) return
    val a = artist.orEmpty()
    val items by Ratings.items.collectAsState()
    val current = items[Ratings.keyOf(Ratings.Kind.Track, title, a)]
    var holding by remember { mutableStateOf(false) }
    var value by remember { mutableIntStateOf(0) }
    val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current
    val hapticView = androidx.compose.ui.platform.LocalView.current
    val density = androidx.compose.ui.platform.LocalDensity.current
    val step = with(density) { 40.dp.toPx() }
    val dead = with(density) { 14.dp.toPx() }
    // dans le lecteur avec le verre liquide : les étoiles s'affichent en verre par-dessus le lecteur
    val sheetGlass = LocalSheetGlass.current
    val glassStars = sheetGlass != null
    if (glassStars) androidx.compose.runtime.DisposableEffect(Unit) { onDispose { PlayerOverlay.stars = null } }

    Box(
        Modifier.size(48.dp)
            .onGloballyPositioned { PlayerOverlay.starsAnchor = it.boundsInRoot() }
            .clip(PillShape)
            .pointerInput(title, a, glassStars) {
                awaitEachGesture {
                    val down = awaitFirstDown()
                    var cancelled = false
                    val up = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
                        val u = waitForUpOrCancellation()
                        if (u == null) cancelled = true
                        u
                    }
                    if (cancelled) return@awaitEachGesture
                    if (up != null) {
                        // simple touche : la fenêtre complète (avec la phrase d'avis)
                        Ratings.edit(Ratings.Kind.Track, title, a)
                        return@awaitEachGesture
                    }
                    holding = true
                    value = 0
                    // la note est poussée directement au menu en verre (pas besoin d'attendre l'écran)
                    if (glassStars) PlayerOverlay.stars = 0
                    Haptics.long(hapticView)
                    val startY = down.position.y
                    while (true) {
                        val ev = awaitPointerEvent()
                        val ch = ev.changes.firstOrNull { it.id == down.id } ?: break
                        if (!ch.pressed) break
                        ch.consume()
                        val upBy = startY - ch.position.y
                        val v = if (upBy < dead) 0 else (((upBy - dead) / step).toInt() + 1).coerceIn(1, 5)
                        if (v != value) {
                            value = v
                            if (glassStars) PlayerOverlay.stars = v
                            haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove)
                        }
                    }
                    holding = false
                    if (glassStars) PlayerOverlay.stars = null
                    if (value > 0) {
                        Ratings.set(Ratings.Target(Ratings.Kind.Track, title, a, null), value.toFloat(), current?.review.orEmpty())
                        Player.showToast("Noté ${value}/5")
                    }
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        if (current?.diamond == true) DiamondIcon(26.dp, lit = true)
        else Icon(
            if (current != null) HI.Star else HI.StarOutline,
            contentDescription = if (current != null) "Ta note : ${starsLabel(current.stars)}" else "Noter ce son",
            tint = if (current != null) Txt else Txt.copy(alpha = 0.75f), modifier = Modifier.size(26.dp),
        )
        if (holding && sheetGlass == null) {
            val lift = with(density) { 56.dp.roundToPx() }
            androidx.compose.ui.window.Popup(
                alignment = Alignment.BottomCenter,
                offset = androidx.compose.ui.unit.IntOffset(0, -lift),
            ) {
                Column(
                    Modifier.clip(Rounded(24)).background(Surface2).padding(horizontal = 8.dp, vertical = 10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(if (value == 0) "Glisse" else "$value/5", color = if (value == 0) Txt3 else Txt, fontSize = 13.sp, fontWeight = FontWeight.ExtraBold)
                    for (i in 5 downTo 1) {
                        val on = i <= value
                        val sc by androidx.compose.animation.core.animateFloatAsState(if (i == value) 1.25f else 1f, label = "qs$i")
                        Icon(
                            HI.Star, contentDescription = null,
                            tint = if (on) Txt else Color.White.copy(alpha = 0.16f),
                            modifier = Modifier.size(34.dp).graphicsLayer { scaleX = sc; scaleY = sc },
                        )
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------- « sons à noter »

/** À la fin d'un son souvent écouté mais pas encore noté, une petite bulle propose de le noter. */
object RatePrompt {
    data class Ask(val title: String, val artist: String, val plays: Int)
    val ask = kotlinx.coroutines.flow.MutableStateFlow<Ask?>(null)
    private var prev: Triple<String, String, Long>? = null
    private var lastAsk = 0L
    private var prefs: android.content.SharedPreferences? = null

    fun init(context: android.content.Context) {
        if (prefs == null) prefs = context.applicationContext.getSharedPreferences("hush_rate_prompt", android.content.Context.MODE_PRIVATE)
    }

    /** Appelé à chaque changement de son. */
    fun onTrackChange(title: String, artist: String) {
        val now = System.currentTimeMillis()
        val p = prev
        prev = Triple(title, artist, now)
        if (p == null) return
        val f = com.theo.remote.Features.flags.value
        if (!f.ratings || !f.ratePrompt) return
        val (t, a, start) = p
        if (now - start < 60_000) return // passé trop vite : pas un son qu'on a écouté
        if (now - lastAsk < 20 * 60_000) return // pas plus d'une bulle toutes les 20 min
        if (Ratings.track(t, a) != null) return
        val key = com.theo.remote.History.keyOf(t, a)
        val pr = prefs
        if (pr?.getBoolean(key, false) == true) return // déjà proposé une fois
        val plays = com.theo.remote.History.entries.value.firstOrNull { it.key == key }?.plays?.size ?: 0
        if (plays < 3) return
        lastAsk = now
        pr?.edit()?.putBoolean(key, true)?.apply()
        ask.value = Ask(t, a, plays)
    }
}

@Composable
fun RatePromptBubble() {
    val a by RatePrompt.ask.collectAsState()
    var last by remember { mutableStateOf<RatePrompt.Ask?>(null) }
    a?.let { last = it }
    LaunchedEffect(a) { if (a != null) { kotlinx.coroutines.delay(12_000); if (RatePrompt.ask.value == a) RatePrompt.ask.value = null } }
    androidx.compose.animation.AnimatedVisibility(
        visible = a != null,
        enter = androidx.compose.animation.slideInVertically { it } + androidx.compose.animation.fadeIn(),
        exit = androidx.compose.animation.slideOutVertically { it } + androidx.compose.animation.fadeOut(),
        modifier = Modifier.fillMaxWidth(),
    ) {
        val x = last ?: return@AnimatedVisibility
        Row(
            Modifier.padding(horizontal = Space.gutter).padding(bottom = 8.dp).fillMaxWidth().clip(Rounded(14)).background(Surface2).padding(start = 14.dp, end = 4.dp, top = 10.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text("Tu l'as écouté ${x.plays} fois", color = Txt2, fontSize = 12.sp)
                Text(x.title, color = Txt, fontSize = 15.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Row(Modifier.padding(top = 4.dp)) {
                    for (i in 1..5) Box(
                        Modifier.size(40.dp).clip(PillShape).bounceClick {
                            Ratings.set(Ratings.Target(Ratings.Kind.Track, x.title, x.artist, null), i.toFloat(), "")
                            Player.showToast("Noté $i/5")
                            RatePrompt.ask.value = null
                        },
                        contentAlignment = Alignment.Center,
                    ) { Icon(HI.StarOutline, contentDescription = "$i étoile${if (i > 1) "s" else ""}", tint = Txt, modifier = Modifier.size(26.dp)) }
                }
            }
            Box(
                Modifier.size(40.dp).clip(PillShape).bounceClick { RatePrompt.ask.value = null },
                contentAlignment = Alignment.Center,
            ) { Icon(HI.Close, contentDescription = "Plus tard", tint = Txt2, modifier = Modifier.size(20.dp)) }
        }
    }
}
