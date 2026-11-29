package com.theo.remote.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.theo.remote.History
import com.theo.remote.TidalRemote
import com.theo.remote.VoiceControl
import kotlinx.coroutines.delay

/** Le lecteur Hush sur l'écran verrouillé : heure, pochette, paroles, gros boutons. */
@Composable
fun LockPlayerScreen(onUnlock: () -> Unit, onClose: () -> Unit) {
    val ctx = LocalContext.current
    val s by TidalRemote.state.collectAsState()
    val t = s.track
    var now by remember { mutableStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) { while (true) { now = System.currentTimeMillis(); delay(5_000) } }
    var lyrics by remember { mutableStateOf(false) }
    var drag by remember { mutableFloatStateOf(0f) }
    val lift by animateFloatAsState(drag, label = "lift")
    val likes by History.likes.collectAsState()
    val liked = t != null && (s.tidalFavorite ?: likes.contains(History.keyOf(t.title, t.artist)))
    val voice by VoiceControl.status.collectAsState()

    Box(
        Modifier.fillMaxSize().background(Color.Black)
            // glisser vers le haut : déverrouiller
            .pointerInput(Unit) {
                detectVerticalDragGestures(
                    onDragEnd = { if (drag < -220f) onUnlock(); drag = 0f },
                    onDragCancel = { drag = 0f },
                ) { c, d -> c.consume(); drag = (drag + d).coerceAtMost(0f) }
            },
    ) {
        BlurredCover(t?.art)
        Column(
            Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(horizontal = 24.dp)
                .graphicsLayer { translationY = lift; alpha = (1f + lift / 900f).coerceIn(0.3f, 1f) },
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.height(24.dp))
            val time = java.text.SimpleDateFormat("HH:mm", java.util.Locale.FRANCE).format(java.util.Date(now))
            val date = java.text.SimpleDateFormat("EEEE d MMMM", java.util.Locale.FRANCE).format(java.util.Date(now))
            Text(time, color = Color.White, fontSize = 64.sp, fontWeight = FontWeight.Black, letterSpacing = (-1.5).sp)
            Text(date.replaceFirstChar { it.uppercase() }, color = Color.White.copy(alpha = 0.75f), fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(24.dp))

            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                if (lyrics && t != null) InlineLyrics(s, Modifier.fillMaxSize(), fontSize = 28, centered = true)
                else Cover(bitmap = t?.art, radius = 22.dp, modifier = Modifier.size(280.dp).clip(Rounded(22)).bounceClick(pressedScale = 0.97f) { lyrics = true })
            }
            Spacer(Modifier.height(18.dp))
            Text(t?.title ?: "Hush", color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Black, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
            Text(t?.artist.orEmpty(), color = Color.White.copy(alpha = 0.72f), fontSize = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(22.dp))

            // gros boutons
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                LockButton(HI.Prev, "Précédent", Modifier.weight(1f)) { TidalRemote.previous() }
                Box(
                    Modifier.weight(1.3f).height(84.dp).clip(Rounded(24)).background(Color.White).bounceClick(pressedScale = 0.95f) { TidalRemote.playPause() },
                    contentAlignment = Alignment.Center,
                ) { Icon(if (s.isPlaying) HI.Pause else HI.Play, contentDescription = if (s.isPlaying) "Pause" else "Lecture", tint = Color.Black, modifier = Modifier.size(40.dp)) }
                LockButton(HI.Next, "Suivant", Modifier.weight(1f)) { TidalRemote.next("lock") }
            }
            Spacer(Modifier.height(12.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                LockButton(if (liked) HI.Heart else HI.HeartOutline, "J'aime", Modifier.weight(1f), small = true, tint = if (liked) Ok else Color.White) {
                    t?.let { toggleHeart(s, it) }
                }
                LockButton(HI.Lyrics, "Paroles", Modifier.weight(1f), small = true, tint = if (lyrics) Ok else Color.White) { lyrics = !lyrics }
                if (com.theo.remote.Features.flags.collectAsState().value.voiceControl) {
                    LockButton(HI.Mic, "Micro", Modifier.weight(1f), small = true, tint = if (voice is VoiceControl.Status.Listening) Ok else Color.White) {
                        VoiceControl.listenOnce(ctx)
                    }
                }
            }
            (voice as? VoiceControl.Status.Heard)?.let { h ->
                Spacer(Modifier.height(8.dp))
                Text(h.label, color = Color.White.copy(alpha = 0.85f), fontSize = 14.sp, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(18.dp))
            Text(
                "Glisse vers le haut pour déverrouiller",
                color = Color.White.copy(alpha = 0.55f), fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
                modifier = Modifier.clip(RoundPill).bounceClick { onUnlock() }.padding(horizontal = 12.dp, vertical = 8.dp),
            )
            Spacer(Modifier.height(10.dp))
        }
    }
}

@Composable
private fun LockButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, modifier: Modifier,
    small: Boolean = false, tint: Color = Color.White, onClick: () -> Unit,
) {
    Box(
        modifier.height(if (small) 56.dp else 84.dp).clip(Rounded(if (small) 18 else 24)).background(Color.White.copy(alpha = 0.14f))
            .bounceClick(pressedScale = 0.95f, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(if (small) 24.dp else 34.dp)) }
}
