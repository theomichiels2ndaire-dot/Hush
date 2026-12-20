package com.theo.remote.ui

import android.os.SystemClock
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.theo.remote.Features
import com.theo.remote.GymMode
import com.theo.remote.History
import com.theo.remote.LastFm
import com.theo.remote.Player
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Durées de repos proposées (s). */
private val REST_CHOICES = listOf(45, 60, 90, 120, 180)

private fun clock(s: Long): String = "%d:%02d".format(s / 60, s % 60)
private fun restLabel(sec: Int) = if (sec < 60) "$sec s" else clock(sec.toLong())

/** Mode muscu : la séance, l'anneau de repos au centre, et les commandes en gros. */
@Composable
fun GymScreen(s: Player.State) {
    val g by GymMode.state.collectAsState()
    val f by Features.flags.collectAsState()
    val view = LocalView.current
    val ctx = LocalContext.current
    val haptic = rememberHaptic(strong = true)
    val colors = rememberCoverColors(s.track?.art)

    DisposableEffect(f.gymScreenOn) {
        view.keepScreenOn = f.gymScreenOn
        onDispose { view.keepScreenOn = false }
    }
    // retour : on réduit, la séance continue (notif pour revenir)
    BackHandler { GymMode.hide() }

    var now by remember { mutableLongStateOf(SystemClock.elapsedRealtime()) }
    LaunchedEffect(g.resting, g.active) {
        while (true) {
            now = SystemClock.elapsedRealtime()
            delay(if (g.resting) 100 else 1000)
        }
    }

    Box(Modifier.fillMaxSize().background(Color.Black)) {
        if (f.coverBackground) BlurredCover(s.track?.art) else Ambient(colors, strength = 0.9f, modifier = Modifier.fillMaxSize(), animated = true)
        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.5f)))
        BoxWithConstraints(Modifier.fillMaxSize().systemBarsPadding().padding(horizontal = 20.dp, vertical = 12.dp)) {
            val ring = minOf(maxWidth - 40.dp, maxHeight * 0.4f, 320.dp)
            Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
                GymTopBar(g, now)
                Spacer(Modifier.height(18.dp))
                GymNowPlaying(s, haptic)
                Spacer(Modifier.weight(1f))
                RestRing(g, now, ring) { haptic(); GymMode.setDone(ctx) }
                Spacer(Modifier.height(18.dp))
                AnimatedContent(
                    targetState = g.resting,
                    transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(160)) },
                    label = "gymUnder",
                ) { resting ->
                    if (resting) RestAdjust(haptic) else RestChips(f.gymRest)
                }
                Spacer(Modifier.weight(1f))
                GymControls(s, haptic)
                Spacer(Modifier.height(14.dp))
                GymBottom(g)
            }
        }
    }
}

/** Réduire, le temps de la séance et le nombre de séries, et Terminer. */
@Composable
private fun GymTopBar(g: GymMode.State, now: Long) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier.size(46.dp).clip(PillShape).glass(PillShape, fill = 0.14f).bounceClick { GymMode.hide() },
            contentAlignment = Alignment.Center,
        ) { Icon(HI.Down, contentDescription = "Réduire", tint = Txt, modifier = Modifier.size(26.dp)) }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text("Muscu", color = Txt, fontSize = 20.sp, fontWeight = Wt.Black)
            val elapsed = if (g.active) (now - g.startedAt).coerceAtLeast(0) / 1000 else 0
            val sets = "${g.sets} série${if (g.sets > 1) "s" else ""}"
            Text(
                "${clock(elapsed)} · $sets", color = Txt2, fontSize = 14.sp, fontWeight = FontWeight.SemiBold,
                style = LocalTextStyle.current.copy(fontFeatureSettings = "tnum"),
            )
        }
        Box(
            Modifier.height(42.dp).clip(PillShape).glass(PillShape, fill = 0.14f).bounceClick { GymMode.stop() }.padding(horizontal = 16.dp),
            contentAlignment = Alignment.Center,
        ) { Text("Terminer", color = Txt, fontSize = 14.sp, fontWeight = FontWeight.Bold) }
    }
}

/** Pochette, titre, artiste et J'aime. */
@Composable
private fun GymNowPlaying(s: Player.State, haptic: () -> Unit) {
    val t = s.track
    val likes by History.likes.collectAsState()
    val liked = s.appLiked ?: (t != null && likes.contains(History.keyOf(t.title, t.artist)))
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Cover(bitmap = t?.art, radius = 14.dp, modifier = Modifier.size(64.dp).studioShadow(18.dp, Rounded(14)))
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(t?.title ?: "Rien en lecture", color = Txt, fontSize = 20.sp, fontWeight = Wt.ExtraBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(t?.artist ?: "Lance un son ou un mix énergique", color = Txt2, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (t != null) Box(
            Modifier.size(48.dp).clip(PillShape).bounceClick { haptic(); toggleHeart(s, t) },
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                if (liked) HI.Heart else HI.HeartOutline, contentDescription = if (liked) "Aimé" else "J'aime",
                tint = if (liked) Color(0xFFFF4D6D) else Txt, modifier = Modifier.size(26.dp),
            )
        }
    }
}

/**
 * L'anneau : entre deux séries, un gros bouton « Série finie » ;
 * pendant le repos, le compte à rebours qui se vide (orange sur les 10 dernières secondes).
 */
@Composable
private fun RestRing(g: GymMode.State, now: Long, size: Dp, onDone: () -> Unit) {
    val accent = Ok
    val left = if (g.resting) (g.restEnd - now).coerceAtLeast(0) else 0L
    val frac = if (g.resting && g.restTotal > 0) (left.toFloat() / g.restTotal).coerceIn(0f, 1f) else 1f
    val hurry = g.resting && left <= 10_000
    val ringColor = if (hurry) Warn else accent
    val idleGlow by animateFloatAsState(if (g.resting) 0f else 1f, tween(300), label = "gymIdle")
    Box(
        Modifier.size(size).clip(CircleShape).bounceClick(enabled = !g.resting, pressedScale = 0.96f, onClick = onDone),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val stroke = 14.dp.toPx()
            val r = this.size.minDimension / 2f - stroke / 2f
            val c = Offset(this.size.width / 2f, this.size.height / 2f)
            // le disque : plein et lumineux entre deux séries (c'est un bouton), sombre pendant le repos
            drawCircle(
                Brush.radialGradient(
                    listOf(accent.copy(alpha = 0.10f + 0.22f * idleGlow), accent.copy(alpha = 0.04f + 0.08f * idleGlow)),
                    center = c, radius = r,
                ),
                radius = r, center = c,
            )
            drawCircle(Color.White.copy(alpha = 0.09f), radius = r, center = c, style = Stroke(stroke))
            val sweep = 360f * frac
            if (sweep > 0.5f) drawArc(
                ringColor.copy(alpha = if (g.resting) 1f else 0.55f + 0.45f * idleGlow),
                startAngle = -90f, sweepAngle = sweep, useCenter = false,
                topLeft = Offset(c.x - r, c.y - r), size = Size(r * 2, r * 2),
                style = Stroke(stroke, cap = StrokeCap.Round),
            )
        }
        val big = (size.value * 0.22f).sp
        if (g.resting) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("REPOS", color = Txt2, fontSize = 13.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
                Text(
                    clock((left + 999) / 1000), color = if (hurry) Warn else Txt, fontSize = big, fontWeight = Wt.Black,
                    style = LocalTextStyle.current.copy(fontFeatureSettings = "tnum"),
                )
                Text("Série ${g.sets + 1} ensuite", color = Txt2, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            }
        } else {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("SÉRIE ${g.sets + 1}", color = Txt2, fontSize = 13.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
                Spacer(Modifier.height(4.dp))
                Text("Série finie", color = Txt, fontSize = (size.value * 0.11f).sp, fontWeight = Wt.Black)
                Spacer(Modifier.height(4.dp))
                Text("Touche pour lancer le repos", color = Txt3, fontSize = 13.sp)
            }
        }
    }
}

@Composable
private fun GymChip(label: String, on: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        modifier.height(44.dp).clip(PillShape)
            .then(if (on) Modifier.background(Txt) else Modifier.glass(PillShape, fill = 0.12f, edge = 0.14f))
            .bounceClick(pressedScale = 0.93f, onClick = onClick)
            .padding(horizontal = 18.dp),
        contentAlignment = Alignment.Center,
    ) { Text(label, color = if (on) Ink else Txt, fontSize = 15.sp, fontWeight = FontWeight.Bold, maxLines = 1) }
}

/** Entre deux séries : la durée du repos. */
@Composable
private fun RestChips(current: Int) {
    Row(
        Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        REST_CHOICES.forEach { sec -> GymChip(restLabel(sec), current == sec) { GymMode.setRestDefault(sec) } }
    }
}

/** Pendant le repos : −15 s, Reprendre, +15 s. */
@Composable
private fun RestAdjust(haptic: () -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
        GymChip("−15 s", false) { haptic(); GymMode.addRest(-15) }
        GymChip("Reprendre", true) { haptic(); GymMode.skipRest() }
        GymChip("+15 s", false) { haptic(); GymMode.addRest(15) }
    }
}

/** Précédent, lecture (gros rond blanc), suivant. */
@Composable
private fun GymControls(s: Player.State, haptic: () -> Unit) {
    val playing = rememberSteadyPlaying(s.isPlaying)
    Row(horizontalArrangement = Arrangement.spacedBy(24.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier.size(72.dp).clip(CircleShape).glass(CircleShape, fill = 0.14f).bounceClick { haptic(); Player.previous() },
            contentAlignment = Alignment.Center,
        ) { Icon(HI.Prev, contentDescription = "Précédent", tint = Txt, modifier = Modifier.size(34.dp)) }
        Box(
            Modifier.size(92.dp).clip(CircleShape).background(Color.White).bounceClick { haptic(); Player.playPause() },
            contentAlignment = Alignment.Center,
        ) { Icon(if (playing) HI.Pause else HI.Play, contentDescription = if (playing) "Pause" else "Lecture", tint = Color(0xFF111114), modifier = Modifier.size(44.dp)) }
        Box(
            Modifier.size(72.dp).clip(CircleShape).glass(CircleShape, fill = 0.14f).bounceClick { haptic(); Player.next() },
            contentAlignment = Alignment.Center,
        ) { Icon(HI.Next, contentDescription = "Suivant", tint = Txt, modifier = Modifier.size(34.dp)) }
    }
}

/** Lancer un mix énergique de tes sons, et ce que fait le zappeur de sons calmes. */
@Composable
private fun GymBottom(g: GymMode.State) {
    val f by Features.flags.collectAsState()
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val busy by com.theo.remote.ui.MoodMix.busy.collectAsState()
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        GymChip(if (busy == MoodMix.Mood.Hype) "Je prépare ton mix…" else "Lancer un mix énergique", false) {
            if (busy == null) scope.launch { MoodMix.play(ctx, MoodMix.Mood.Hype) }
        }
        val note = when {
            !f.gymSkipCalm -> null
            LastFm.apiKey.isBlank() -> "Ajoute ta clé Last.fm (Stats) pour zapper les sons calmes"
            g.skipped > 0 -> "${g.skipped} son${if (g.skipped > 1) "s" else ""} calme${if (g.skipped > 1) "s" else ""} zappé${if (g.skipped > 1) "s" else ""}"
            else -> "Les sons calmes passent tout seuls"
        }
        if (note != null) Text(note, color = Txt3, fontSize = 12.sp)
    }
}
