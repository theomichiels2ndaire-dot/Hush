package com.theo.remote.ui

import com.theo.remote.toggleShuffle
import com.theo.remote.skipToQueueItem
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.theo.remote.History
import com.theo.remote.LocalMusic
import com.theo.remote.MixQueue
import com.theo.remote.TidalRemote
import kotlinx.coroutines.delay

/**
 * Lecteur en paysage (4.0) : à gauche la pochette et les boutons, à droite les paroles ou la file,
 * côte à côte. Pratique avec le téléphone posé sur un support.
 */
@Composable
fun LandscapePlayer(s: TidalRemote.State, onClose: () -> Unit) {
    val t = s.track
    var tab by remember { mutableStateOf(0) } // 0 paroles, 1 file
    val likes by History.likes.collectAsState()
    val liked = t != null && (s.tidalFavorite ?: likes.contains(History.keyOf(t.title, t.artist)))
    var pos by remember { mutableLongStateOf(s.livePosition()) }
    LaunchedEffect(s) { while (true) { pos = s.livePosition(); delay(500) } }

    Row(
        Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(horizontal = 24.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(28.dp),
    ) {
        // gauche : pochette, titre, progression, boutons
        Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.Center) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(44.dp).clip(RoundPill).background(Color.White.copy(alpha = 0.10f)).bounceClick { onClose() },
                    contentAlignment = Alignment.Center,
                ) { Icon(HI.Down, contentDescription = "Fermer", tint = Txt, modifier = Modifier.size(26.dp)) }
                Spacer(Modifier.width(16.dp))
                Cover(bitmap = t?.art, radius = 14.dp, modifier = Modifier.size(132.dp))
                Spacer(Modifier.width(16.dp))
                Column(Modifier.weight(1f)) {
                    Text(t?.title ?: "Hush", color = Txt, fontSize = 22.sp, fontWeight = FontWeight.Black, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text(t?.artist.orEmpty(), color = Txt2, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            Spacer(Modifier.height(20.dp))
            val dur = t?.durationMs ?: 0L
            val frac = if (dur > 0) (pos.toFloat() / dur).coerceIn(0f, 1f) else 0f
            Box(Modifier.fillMaxWidth().height(5.dp).clip(RoundPill).background(Color.White.copy(alpha = 0.18f))) {
                Box(Modifier.fillMaxHeight().fillMaxWidth(frac).clip(RoundPill).background(Txt))
            }
            Row(Modifier.fillMaxWidth().padding(top = 4.dp)) {
                Text(fmt(pos), color = Txt2, fontSize = 12.sp, modifier = Modifier.weight(1f))
                Text(fmt(dur), color = Txt2, fontSize = 12.sp)
            }
            Spacer(Modifier.height(14.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                LandButton(HI.Shuffle, "Aléatoire", tint = if (s.shuffle) Ok else Txt) { TidalRemote.toggleShuffle() }
                LandButton(HI.Prev, "Précédent", Modifier.weight(1f)) { TidalRemote.previous() }
                Box(
                    Modifier.weight(1.3f).height(64.dp).clip(RoundPill).background(Color.White).bounceClick(pressedScale = 0.94f) { TidalRemote.playPause() },
                    contentAlignment = Alignment.Center,
                ) { Icon(if (s.isPlaying) HI.Pause else HI.Play, contentDescription = if (s.isPlaying) "Pause" else "Lecture", tint = Color.Black, modifier = Modifier.size(32.dp)) }
                LandButton(HI.Next, "Suivant", Modifier.weight(1f)) { TidalRemote.next("landscape") }
                LandButton(if (liked) HI.Heart else HI.HeartOutline, "J'aime", tint = if (liked) Ok else Txt) { t?.let { toggleHeart(s, it) } }
            }
        }

        // droite : paroles ou file
        Column(Modifier.weight(1.1f).fillMaxHeight()) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("Paroles", "File d'attente").forEachIndexed { i, label ->
                    val on = tab == i
                    Box(
                        Modifier.height(38.dp).clip(BtnShape).background(if (on) Txt else Color.White.copy(alpha = 0.08f))
                            .bounceClick { tab = i }.padding(horizontal = 16.dp),
                        contentAlignment = Alignment.Center,
                    ) { Text(label, color = if (on) Ink else Txt, fontSize = 13.sp, fontWeight = FontWeight.ExtraBold) }
                }
            }
            Spacer(Modifier.height(10.dp))
            if (tab == 0) InlineLyrics(s, Modifier.fillMaxSize(), fontSize = 24, centered = true)
            else LandscapeQueue(s)
        }
    }
}

@Composable
private fun LandButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, modifier: Modifier = Modifier,
    tint: Color = Txt, onClick: () -> Unit,
) {
    Box(
        modifier.height(64.dp).widthIn(min = 56.dp).clip(RoundPill).background(Color.White.copy(alpha = 0.10f)).bounceClick(pressedScale = 0.92f, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(26.dp)) }
}

/** La suite, en liste simple : toucher un son y saute. */
@Composable
private fun LandscapeQueue(s: TidalRemote.State) {
    val upNext by TidalRemote.upNext.collectAsState()
    val mix by MixQueue.upcoming.collectAsState()
    data class Row3(val title: String, val artist: String, val cover: Any?, val go: (() -> Unit)?)
    val rows = remember(upNext, mix, s.queue, s.activeQueueId) {
        buildList {
            upNext.forEach { add(Row3(it.fullTitle, it.artistLine, it.coverUrl, null)) }
            if (mix.isNotEmpty()) mix.forEachIndexed { i, e ->
                when (e) {
                    is LocalMusic.Entry.T -> add(Row3(e.r.fullTitle, e.r.artistLine, e.r.coverUrl) { MixQueue.jumpTo(i) })
                    is LocalMusic.Entry.L -> add(Row3(e.t.title, e.t.artist, e.t.art?.let { java.io.File(it) }) { MixQueue.jumpTo(i) })
                }
            } else {
                val idx = s.queue.indexOfFirst { it.id == s.activeQueueId }
                s.queue.drop(idx + 1).forEach { q -> add(Row3(q.title, q.subtitle, q.icon) { TidalRemote.skipToQueueItem(q.id) }) }
            }
        }
    }
    if (rows.isEmpty()) {
        Text("Rien de prévu après ce son.", color = Txt2, fontSize = 14.sp)
        return
    }
    LazyColumn(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        itemsIndexed(rows) { _, r ->
            Row(
                Modifier.fillMaxWidth().clip(Rounded(12)).then(if (r.go != null) Modifier.bounceClick(pressedScale = 0.98f) { r.go.invoke() } else Modifier)
                    .padding(horizontal = 6.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Cover(model = r.cover, radius = 6.dp, modifier = Modifier.size(48.dp).aspectRatio(1f))
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(r.title, color = Txt, fontSize = 15.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(r.artist, color = Txt2, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}
