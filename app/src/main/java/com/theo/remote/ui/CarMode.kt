package com.theo.remote.ui

import com.theo.remote.toggleShuffle

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Radio
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.theo.remote.History
import com.theo.remote.Player
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Mode voiture : grosse pochette, gros boutons, lisible d'un coup d'œil. */
object CarMode {
    private val _shown = MutableStateFlow(false)
    val shown: StateFlow<Boolean> = _shown
    fun open() { _shown.value = true }
    fun close() { _shown.value = false }
    /** Paroles en gros à la place des gros boutons (gardé d'une ouverture à l'autre). */
    val lyrics = MutableStateFlow(false)
}

@Composable
fun CarModeScreen(s: Player.State) {
    val t = s.track
    val colors = rememberCoverColors(t?.art)
    val view = LocalView.current
    val haptic = rememberHaptic(strong = true)
    val carGlass = rememberBackdrop()

    // 4.0 : mains libres — Hush écoute tant que le mode voiture est ouvert
    val voiceCtx = androidx.compose.ui.platform.LocalContext.current
    val vf = com.theo.remote.Features.flags.collectAsState().value
    DisposableEffect(vf.handsFree && vf.voiceControl) {
        if (vf.handsFree && vf.voiceControl) com.theo.remote.VoiceControl.setHandsFree(voiceCtx, true)
        onDispose { com.theo.remote.VoiceControl.setHandsFree(voiceCtx, false) }
    }

    // volume selon la vitesse : tant que le mode voiture est ouvert (et la position autorisée)
    val speedOn = vf.speedVolume || vf.speedTempo
    var locOk by remember { mutableStateOf(com.theo.remote.SpeedVolume.hasPermission(voiceCtx)) }
    val askLoc = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.RequestPermission(),
    ) { ok -> locOk = ok; if (!ok) Player.showToast("Sans la position, le volume ne suit pas la vitesse") }
    LaunchedEffect(speedOn) { if (speedOn && !locOk) askLoc.launch(android.Manifest.permission.ACCESS_FINE_LOCATION) }
    DisposableEffect(speedOn, locOk) {
        if (speedOn && locOk) com.theo.remote.SpeedVolume.start(voiceCtx)
        onDispose { com.theo.remote.SpeedVolume.stop(voiceCtx) }
    }

    // l'écran reste allumé tant que le mode voiture est ouvert
    DisposableEffect(Unit) {
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = false }
    }
    BackHandler { CarMode.close() }

    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            .background(Color.Black)
            // glisser à gauche / à droite n'importe où : son suivant / précédent
            .pointerInput(Unit) {
                var total = 0f
                detectHorizontalDragGestures(
                    onDragStart = { total = 0f },
                    onDragEnd = {
                        if (total < -140f) { haptic(); Player.next() }
                        else if (total > 140f) { haptic(); Player.previous() }
                    },
                ) { _, d -> total += d }
            },
    ) {
        val landscape = maxWidth > maxHeight
        // le fond (lumières de la pochette) est ce que les boutons en verre liquide tordent
        Box(Modifier.fillMaxSize().backdropSource(carGlass)) {
            // la pochette floutée en fond, comme le lecteur (sinon les couleurs de la pochette)
            // refonte : noir uni, rien ne distrait
            if (!com.theo.remote.Features.flags.collectAsState().value.refonte) {
                if (com.theo.remote.Features.flags.collectAsState().value.coverBackground) BlurredCover(s.track?.art)
                else Ambient(colors, strength = 0.95f, modifier = Modifier.fillMaxSize(), animated = true)
                // voile sombre pour que le texte reste lisible en plein soleil comme de nuit
                Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.28f)))
            }
        }
        // 2.0 : le mode voiture est toujours en verre liquide (si le téléphone le permet)
        val carLiquid = android.os.Build.VERSION.SDK_INT >= 33 && !com.theo.remote.Features.flags.collectAsState().value.eco && !com.theo.remote.Features.flags.collectAsState().value.refonte
        androidx.compose.runtime.CompositionLocalProvider(LocalCarGlass provides (if (carLiquid) carGlass else null)) {

        if (landscape) {
            // paysage (tel sur support) : infos à gauche, gros boutons à droite
            Row(Modifier.fillMaxSize().systemBarsPadding().padding(20.dp), horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                Column(Modifier.width(330.dp).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    CarTopBar()
                    CarHeader(s)
                    Spacer(Modifier.weight(1f))
                    CarProgress(s)
                    CarBottomRow(s, haptic)
                }
                CarBigButtons(s, haptic, Modifier.weight(1f).fillMaxHeight())
            }
        } else {
            // portrait : le son en haut, une énorme pause, précédent / suivant en deux gros pavés, puis J'aime et Aléatoire
            Column(
                Modifier.fillMaxSize().systemBarsPadding().padding(horizontal = 20.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp),
            ) {
                CarTopBar()
                CarHeader(s)
                CarProgress(s)
                CarBigButtons(s, haptic, Modifier.weight(1f).fillMaxWidth())
                CarBottomRow(s, haptic)
            }
        }
        }
    }
}

/** Petite pochette + titre en très grand + artiste. */
@Composable
private fun CarHeader(s: Player.State) {
    val t = s.track
    Row(verticalAlignment = Alignment.CenterVertically) {
        Crossfade(targetState = t?.art, animationSpec = tween(400), label = "carCover") { art ->
            Cover(bitmap = art, radius = 18.dp, modifier = Modifier.size(104.dp).shadow(24.dp, Rounded(18)))
        }
        Spacer(Modifier.width(16.dp))
        AnimatedContent(
            targetState = (t?.title ?: "Rien en lecture") to (t?.artist ?: "Lance un son dans Spotify"),
            transitionSpec = { fadeIn(tween(300)) togetherWith fadeOut(tween(200)) },
            label = "carTitle",
            modifier = Modifier.weight(1f),
        ) { (title, artist) ->
            Column {
                Text(title, color = Txt, fontSize = 34.sp, lineHeight = 38.sp, fontWeight = FontWeight.Black, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(4.dp))
                Text(artist, color = Color.White.copy(alpha = 0.7f), fontSize = 20.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

/** L'énorme pause sur toute la largeur, précédent et suivant en deux gros pavés de verre dessous. */
@Composable
private fun CarBigButtons(s: Player.State, haptic: () -> Unit, modifier: Modifier) {
    val playing = rememberSteadyPlaying(s.isPlaying)
    val lyricsOn by CarMode.lyrics.collectAsState()
    if (lyricsOn) {
        // paroles en gros, et les trois boutons sur une ligne en dessous
        Column(modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
            InlineLyrics(s, Modifier.weight(1f).fillMaxWidth(), fontSize = 36, centered = true)
            Row(Modifier.fillMaxWidth().height(112.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                CarTile(HI.Prev, "Précédent", Modifier.weight(1f).fillMaxHeight(), corner = 28, iconSize = 56.dp) { haptic(); Player.previous() }
                CarTile(
                    if (playing) HI.Pause else HI.Play, if (playing) "Pause" else "Lecture",
                    Modifier.weight(1.3f).fillMaxHeight(), corner = 28, iconSize = 64.dp, strong = true,
                ) { haptic(); Player.playPause() }
                CarTile(HI.Next, "Suivant", Modifier.weight(1f).fillMaxHeight(), corner = 28, iconSize = 56.dp) { haptic(); Player.next() }
            }
        }
        return
    }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        CarTile(
            if (playing) HI.Pause else HI.Play, if (playing) "Pause" else "Lecture",
            Modifier.weight(1f).fillMaxWidth(), corner = 32, iconSize = 88.dp, strong = true,
        ) { haptic(); Player.playPause() }
        Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            CarTile(HI.Prev, "Précédent", Modifier.weight(1f).fillMaxHeight(), corner = 28, iconSize = 64.dp) { haptic(); Player.previous() }
            CarTile(HI.Next, "Suivant", Modifier.weight(1f).fillMaxHeight(), corner = 28, iconSize = 64.dp) { haptic(); Player.next() }
        }
    }
}

/** Un gros pavé en verre liquide (la pause est plus claire pour se repérer d'un coup d'œil). */
@Composable
private fun CarTile(icon: ImageVector, label: String, modifier: Modifier, corner: Int, iconSize: Dp, strong: Boolean = false, onClick: () -> Unit) {
    val shape = Rounded(corner)
    Box(
        modifier.carGlass(shape) { glass(shape, fill = if (strong) 0.9f else 0.12f) }.bounceClick(pressedScale = 0.95f, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        CarGlassLayer(shape, corner.dp, 30.dp, 18.dp)
        if (strong && LocalCarGlass.current != null) Box(Modifier.fillMaxSize().background(Color.White.copy(alpha = 0.16f)))
        Icon(icon, contentDescription = label, tint = if (strong && LocalCarGlass.current == null) Color.Black else Txt, modifier = Modifier.size(iconSize))
    }
}

/** J'aime et Aléatoire, en deux pilules de verre. */
@Composable
private fun CarBottomRow(s: Player.State, haptic: () -> Unit) {
    val t = s.track
    val likes by History.likes.collectAsState()
    val liked = s.appLiked ?: (t != null && likes.contains(History.keyOf(t.title, t.artist)))
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        CarPill(
            if (liked) HI.Heart else HI.HeartOutline, if (liked) "Aimé" else "J'aime",
            Modifier.weight(1f), tint = if (liked) Color(0xFFFF4D6D) else Txt,
        ) { haptic(); t?.let { toggleHeart(s, it) } }
        CarPill(
            HI.Shuffle, "Aléatoire", Modifier.weight(1f), tint = if (s.shuffle) Ok else Txt,
        ) { haptic(); Player.toggleShuffle() }
        val lyricsOn by CarMode.lyrics.collectAsState()
        CarPill(
            HI.Lyrics, "Paroles", Modifier.weight(1f), tint = if (lyricsOn) Ok else Txt,
        ) { haptic(); CarMode.lyrics.value = !lyricsOn }
        if (com.theo.remote.Features.flags.collectAsState().value.voiceControl) {
            val ctx = androidx.compose.ui.platform.LocalContext.current
            val voice by com.theo.remote.VoiceControl.status.collectAsState()
            CarPill(
                HI.Mic, "Micro", Modifier.weight(1f), tint = if (voice is com.theo.remote.VoiceControl.Status.Listening) Ok else Txt,
            ) { haptic(); com.theo.remote.VoiceControl.listenOnce(ctx) }
        }
    }
}

/** Le fond du mode voiture, pour le verre liquide des boutons (null = verre classique). */
private val LocalCarGlass = androidx.compose.runtime.staticCompositionLocalOf<Backdrop?> { null }

/** Fond d'un bouton du mode voiture : verre liquide si actif, sinon [fallback]. */
@Composable
private fun Modifier.carGlass(shape: androidx.compose.ui.graphics.Shape, fallback: Modifier.() -> Modifier): Modifier =
    if (LocalCarGlass.current != null) this.clip(shape) else this.fallback()

@Composable
private fun CarGlassLayer(shape: androidx.compose.ui.graphics.Shape, corner: androidx.compose.ui.unit.Dp, depth: androidx.compose.ui.unit.Dp, refraction: androidx.compose.ui.unit.Dp) {
    val b = LocalCarGlass.current ?: return
    LiquidGlass(b, shape, cornerRadius = corner, modifier = Modifier.fillMaxSize(), blur = 3.dp, depth = depth, refraction = refraction, chroma = 0.26f, spec = 1.1f)
    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.12f)))
}

/** Heure en grand (utile en conduisant) + bouton pour quitter. */
@Composable
private fun CarTopBar() {
    var now by remember { mutableStateOf(Date()) }
    LaunchedEffect(Unit) { while (true) { now = Date(); delay(10_000) } }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(
            SimpleDateFormat("HH:mm", Locale.FRANCE).format(now),
            color = Txt, fontSize = 30.sp, fontWeight = FontWeight.Black, letterSpacing = (-0.5).sp,
        )
        // vitesse et volume ajouté (volume selon la vitesse)
        val kmh by com.theo.remote.SpeedVolume.speedKmh.collectAsState()
        val plus by com.theo.remote.SpeedVolume.boost.collectAsState()
        Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
            kmh?.let { v ->
                Text(
                    "$v km/h" + if (plus > 0) " · volume +$plus" else "",
                    color = if (plus > 0) Ok else Txt.copy(alpha = 0.6f), fontSize = 15.sp, fontWeight = FontWeight.SemiBold,
                )
            }
        }
        Box(
            Modifier.size(54.dp).carGlass(PillShape) { glass(PillShape, fill = 0.16f) }.bounceClick { CarMode.close() },
            contentAlignment = Alignment.Center,
        ) {
            CarGlassLayer(PillShape, 27.dp, 20.dp, 11.dp)
            Icon(HI.Close, contentDescription = "Quitter le mode voiture", tint = Txt, modifier = Modifier.size(28.dp))
        }
    }
}

/** Pochette en relief, ombre aux couleurs du son ; elle rétrécit un peu quand c'est en pause. */
@Composable
private fun CarCover(s: Player.State, colors: CoverColors, modifier: Modifier) {
    val playing = rememberSteadyPlaying(s.isPlaying)
    val scale by animateFloatAsState(if (playing) 1f else 0.86f, tween(450), label = "carCoverScale")
    val shape = Rounded(24)
    Box(modifier.widthIn(max = 420.dp).aspectRatio(1f, matchHeightConstraintsFirst = true), contentAlignment = Alignment.Center) {
        Crossfade(targetState = s.track?.art, animationSpec = tween(400), label = "carCover") { art ->
            Cover(
                bitmap = art,
                radius = 24.dp,
                modifier = Modifier
                    .fillMaxSize(scale)
                    .shadow(36.dp, shape, ambientColor = colors.a, spotColor = colors.a),
            )
        }
    }
}

/** Titre + artiste à gauche, cœur à droite (comme Apple Music). */
@Composable
private fun CarInfo(s: Player.State, haptic: () -> Unit) {
    val t = s.track
    val likes by History.likes.collectAsState()
    val liked = s.appLiked ?: (t != null && likes.contains(History.keyOf(t.title, t.artist)))
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        AnimatedContent(
            targetState = (t?.title ?: "Rien en lecture") to (t?.artist ?: "Lance un son dans Spotify"),
            transitionSpec = { fadeIn(tween(300)) togetherWith fadeOut(tween(200)) },
            label = "carTitle",
            modifier = Modifier.weight(1f),
        ) { (title, artist) ->
            Column {
                Text(title, color = Txt, fontSize = 34.sp, lineHeight = 36.sp, fontWeight = FontWeight.Black, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(2.dp))
                Text(artist, color = Color.White.copy(alpha = 0.66f), fontSize = 22.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        Spacer(Modifier.width(14.dp))
        Box(
            Modifier.size(62.dp).carGlass(PillShape) { glass(PillShape, fill = 0.16f) }.bounceClick(pressedScale = 0.88f) { haptic(); t?.let { toggleHeart(s, it) } },
            contentAlignment = Alignment.Center,
        ) {
            CarGlassLayer(PillShape, 31.dp, 22.dp, 12.dp)
            Icon(
                if (liked) HI.Heart else HI.HeartOutline,
                contentDescription = if (liked) "Retirer des favoris" else "J'aime",
                tint = if (liked) Color(0xFFFF4D6D) else Txt,
                modifier = Modifier.size(30.dp),
            )
        }
    }
}

@Composable
private fun CarProgress(s: Player.State) {
    val t = s.track
    val pos = rememberLivePosition(s, intervalMs = 1000)
    val dur = t?.durationMs ?: 0L
    val progress = if (dur > 0) (pos.toFloat() / dur).coerceIn(0f, 1f) else 0f
    val p by animateFloatAsState(progress, tween(900), label = "carProgress")
    Column(Modifier.fillMaxWidth()) {
        Box(Modifier.fillMaxWidth().height(8.dp).clip(PillShape).background(Color.White.copy(alpha = 0.22f))) {
            Box(Modifier.fillMaxHeight().fillMaxWidth(p).clip(PillShape).background(Color.White.copy(alpha = 0.92f)))
        }
        Spacer(Modifier.height(6.dp))
        Row(Modifier.fillMaxWidth()) {
            Text(fmt(pos), color = Color.White.copy(alpha = 0.6f), fontSize = 13.sp, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
            Text("-" + fmt((dur - pos).coerceAtLeast(0)), color = Color.White.copy(alpha = 0.6f), fontSize = 13.sp, fontWeight = FontWeight.Medium)
        }
    }
}

/** Boutons nus façon Apple Music, mais avec de très grandes zones de toucher. */
@Composable
private fun CarControls(s: Player.State, haptic: () -> Unit, compact: Boolean) {
    val side = if (compact) 92.dp else 108.dp
    val main = if (compact) 120.dp else 140.dp
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
        CarIcon(HI.Prev, "Précédent", side, 0.66f) { haptic(); Player.previous() }
        CarIcon(
            if (rememberSteadyPlaying(s.isPlaying)) HI.Pause else HI.Play,
            "Lecture / pause", main, 0.78f,
        ) { haptic(); Player.playPause() }
        CarIcon(HI.Next, "Suivant", side, 0.66f) { haptic(); Player.next() }
    }
}

@Composable
private fun CarIcon(icon: ImageVector, label: String, size: Dp, ratio: Float, onClick: () -> Unit) {
    val liquid = LocalCarGlass.current != null
    Box(
        Modifier.size(size).clip(PillShape).bounceClick(pressedScale = 0.86f, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        // verre liquide : de grosses gouttes de verre ; l'icône un peu plus petite à l'intérieur
        CarGlassLayer(PillShape, size / 2, size * 0.34f, size * 0.16f)
        Icon(icon, contentDescription = label, tint = Txt, modifier = Modifier.size(size * (if (liquid) ratio * 0.72f else ratio)))
    }
}

@Composable
private fun CarPill(icon: ImageVector, label: String, modifier: Modifier, tint: Color = Txt, onClick: () -> Unit) {
    val shape = PillShape
    Row(
        modifier.height(64.dp).carGlass(shape) { glass(shape, fill = 0.14f) }.bounceClick(pressedScale = 0.96f, onClick = onClick),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CarGlassLayer(shape, 34.dp, 22.dp, 13.dp)
            Row(verticalAlignment = Alignment.CenterVertically) {
                // juste l'icône, en grand (le nom reste lu par l'accessibilité)
                Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(30.dp))
            }
        }
    }
}
