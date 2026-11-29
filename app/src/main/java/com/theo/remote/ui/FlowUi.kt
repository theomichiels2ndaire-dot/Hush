package com.theo.remote.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.theo.remote.FlowOrder
import com.theo.remote.LocalMusic
import com.theo.remote.MixQueue
import com.theo.remote.TidalApi
import com.theo.remote.TidalRemote
import kotlinx.coroutines.launch

/** « Ordre parfait » : la fenêtre ouverte depuis une playlist. */
object FlowUi {
    data class Target(val name: String, val tracks: List<TidalApi.Result>, val canWrite: Boolean)
    var target by mutableStateOf<Target?>(null)
    fun open(name: String, tracks: List<TidalApi.Result>, canWrite: Boolean) {
        if (tracks.size < 3) { TidalRemote.showToast("Il faut au moins 3 sons"); return }
        target = Target(name, tracks, canWrite)
    }
}

private fun items(l: List<TidalApi.Result>) = l.map { FlowOrder.Item(it.id, it.artistLine, it.bpm, it.key, it.keyScale) }

@Composable
fun FlowHost() {
    val t = FlowUi.target ?: return
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    BackHandler { FlowUi.target = null }
    val before = remember(t) { items(t.tracks) }
    val after = remember(t) { FlowOrder.order(before) }
    val byId = remember(t) { t.tracks.associateBy { it.id } }
    val known = remember(t) { t.tracks.count { it.bpm != null } }
    val keyed = remember(t) { t.tracks.count { it.key != null } }
    fun goodPairs(l: List<FlowOrder.Item>) = (1 until l.size).count { i ->
        FlowOrder.compatible(FlowOrder.camelot(l[i - 1].key, l[i - 1].scale), FlowOrder.camelot(l[i].key, l[i].scale))
    }
    var saving by remember { mutableStateOf(false) }

    Box(Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.55f)).bounceClick(pressedScale = 1f) { FlowUi.target = null })
        Column(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth().navigationBarsPadding().padding(10.dp)
                .clip(Rounded(30)).background(Color.Black).padding(Space.gutter),
            verticalArrangement = Arrangement.spacedBy(Space.s),
        ) {
            Text("Ordre parfait", color = Txt, fontSize = 26.sp, fontWeight = FontWeight.Black)
            Text("« ${t.name} » réorganisée comme un set : l'énergie monte, culmine vers les deux tiers, puis redescend, avec des tonalités qui s'enchaînent bien.", color = Txt2, fontSize = 14.sp, lineHeight = 19.sp)
            Spacer(Modifier.height(4.dp))
            EnergyCurves(FlowOrder.energies(before), FlowOrder.energies(after))
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                Legend(Txt3, "Avant"); Legend(Ok, "Après")
            }
            if (keyed > 0) Text("Tonalités qui s'enchaînent bien : ${goodPairs(before)} → ${goodPairs(after)} sur ${before.size - 1}", color = Txt2, fontSize = 13.sp)
            if (known < t.tracks.size) Text("Tidal ne donne pas le tempo de ${t.tracks.size - known} son${if (t.tracks.size - known > 1) "s" else ""} : ils sont placés au milieu.", color = Txt3, fontSize = 12.sp, lineHeight = 16.sp)
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                FlowButton(HI.Play, "Lire dans cet ordre", Modifier.weight(1f), strong = true) {
                    MixQueue.play(ctx, after.mapNotNull { byId[it.id] }.map { LocalMusic.Entry.T(it) })
                    TidalRemote.showToast("Lecture dans l'ordre parfait")
                    FlowUi.target = null
                }
                if (t.canWrite) FlowButton(HI.Add, if (saving) "…" else "Créer une copie", Modifier.weight(1f)) {
                    if (saving) return@FlowButton
                    saving = true
                    scope.launch {
                        runCatching {
                            val pl = TidalApi.createPlaylist("${t.name} · ordre parfait")
                            TidalApi.addToPlaylist(pl.id, after.map { it.id })
                            PlaylistStore.load()
                        }.onSuccess { TidalRemote.showToast("Playlist « ${t.name} · ordre parfait » créée") }
                            .onFailure { TidalRemote.showToast(netError(it)) }
                        saving = false
                        FlowUi.target = null
                    }
                }
            }
        }
    }
}

@Composable
private fun EnergyCurves(before: List<Float>, after: List<Float>) {
    val accent = Ok
    Canvas(Modifier.fillMaxWidth().height(120.dp).clip(Rounded(16)).background(Color.White.copy(alpha = 0.05f)).padding(12.dp)) {
        val all = before + after
        val lo = all.minOrNull() ?: 0f
        val hi = (all.maxOrNull() ?: 1f).coerceAtLeast(lo + 1f)
        fun path(l: List<Float>): Path {
            val p = Path()
            l.forEachIndexed { i, v ->
                val x = if (l.size == 1) 0f else size.width * i / (l.size - 1)
                val y = size.height * (1f - (v - lo) / (hi - lo))
                if (i == 0) p.moveTo(x, y) else p.lineTo(x, y)
            }
            return p
        }
        drawPath(path(before), Color.White.copy(alpha = 0.28f), style = Stroke(2.dp.toPx(), cap = StrokeCap.Round))
        drawPath(path(after), accent, style = Stroke(3.dp.toPx(), cap = StrokeCap.Round))
        drawCircle(accent, 4.dp.toPx(), Offset(size.width, size.height * (1f - (after.last() - lo) / (hi - lo))))
    }
}

@Composable
private fun Legend(c: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(width = 16.dp, height = 4.dp).clip(RoundPill).background(c))
        Spacer(Modifier.width(6.dp))
        Text(label, color = Txt2, fontSize = 12.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun FlowButton(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, modifier: Modifier, strong: Boolean = false, onClick: () -> Unit) {
    Row(
        modifier.height(54.dp).clip(PillShape).background(if (strong) Txt else Color.White.copy(alpha = 0.10f)).bounceClick(pressedScale = 0.96f, onClick = onClick),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center,
    ) {
        Icon(icon, contentDescription = null, tint = if (strong) Ink else Txt, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(8.dp))
        Text(label, color = if (strong) Ink else Txt, fontSize = 15.sp, fontWeight = FontWeight.ExtraBold)
    }
}
