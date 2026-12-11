package com.theo.remote.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.theo.remote.MusicApi
import com.theo.remote.Player
import com.theo.remote.SpotifyAuth
import kotlinx.coroutines.launch
import java.text.Normalizer
import java.util.Locale

// =====================================================================================
// Importer une liste : tu colles des titres (un par ligne), Hush trouve chaque son sur Spotify
// et crée la playlist dans l'ordre exact de la liste.
// =====================================================================================

object ImportList {
    var open by mutableStateOf(false)

    /** Une ligne de la liste : ce que tu as écrit, et les sons trouvés (le premier = choisi). */
    data class Line(val asked: String, val options: List<MusicApi.Result>, val pick: Int = 0) {
        val chosen get() = options.getOrNull(pick)
    }

    private fun n(x: String) = Normalizer.normalize(x.lowercase(Locale.ROOT), Normalizer.Form.NFD)
        .replace(Regex("\\p{M}"), "").replace(Regex("[^a-z0-9]"), "")

    /** Enlève « 1. », « 03 - », « #1 » au début d'une ligne copiée d'un classement. */
    fun clean(line: String): String = line.trim()
        .replace(Regex("^#?\\d{1,3}\\s*[.)\\-:]\\s+"), "")
        .replace(Regex("\\s+[—–-]\\s*\\d+\\s*$"), "") // « — 1707 » (votes) à la fin
        .trim()

    /** Plus c'est haut, plus le son colle au titre (et à l'artiste) demandés. */
    private fun score(r: MusicApi.Result, title: String, artist: String?): Int {
        val want = n(title)
        val got = n(r.title)
        var s = when {
            got == want -> 100
            got.startsWith(want) || want.startsWith(got) -> 70
            got.contains(want) || want.contains(got) -> 45
            else -> 0
        }
        if (!artist.isNullOrBlank()) {
            val a = n(artist)
            if (r.artists.any { n(it) == a }) s += 60
            else if (r.artists.any { n(it).contains(a) || a.contains(n(it)) }) s += 40
        }
        return s
    }

    /** Cherche un son. La ligne peut être « Titre » ou « Titre - Artiste ». */
    suspend fun find(line: String, defaultArtist: String): Line {
        val parts = line.split(Regex("\\s+[—–-]\\s+"), limit = 2)
        val title = parts[0].trim()
        val artist = parts.getOrNull(1)?.trim()?.ifBlank { null } ?: defaultArtist.trim().ifBlank { null }
        val q = listOfNotNull(title, artist).joinToString(" ")
        var res = runCatching { MusicApi.search(q) }.getOrDefault(emptyList())
        if (res.isEmpty() && artist != null) res = runCatching { MusicApi.search(title) }.getOrDefault(emptyList())
        val sorted = res.distinctBy { it.id }.sortedByDescending { score(it, title, artist) }
        return Line(line, sorted.take(5))
    }
}

@Composable
fun ImportListHost() {
    if (!ImportList.open) return
    val scope = rememberCoroutineScope()
    var name by remember { mutableStateOf("") }
    var artist by remember { mutableStateOf("") }
    var text by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf<String?>(null) }
    var lines by remember { mutableStateOf<List<ImportList.Line>?>(null) }
    var saving by remember { mutableStateOf(false) }
    fun close() { ImportList.open = false }
    BackHandler { if (lines != null) lines = null else close() }

    fun search() {
        val asked = text.lines().map { ImportList.clean(it) }.filter { it.isNotBlank() }
        if (asked.isEmpty() || busy != null) return
        scope.launch {
            val out = ArrayList<ImportList.Line>()
            asked.forEachIndexed { i, l ->
                busy = "Je cherche ${i + 1}/${asked.size} : $l"
                out += ImportList.find(l, artist)
            }
            busy = null
            lines = out
        }
    }

    Box(Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.45f)).clickable(remember { MutableInteractionSource() }, null) { close() })
        GlassPlate(
            RoundedCornerShape(30.dp), 30.dp,
            Modifier.align(Alignment.BottomCenter).navigationBarsPadding().imePadding().padding(10.dp).fillMaxWidth().heightIn(max = 720.dp),
        ) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(Modifier.align(Alignment.CenterHorizontally).size(width = 40.dp, height = 5.dp).clip(PillShape).background(Color.White.copy(alpha = 0.25f)))
                Text("Importer une liste", color = Txt, fontSize = 26.sp, fontWeight = FontWeight.Black)

                val found = lines
                if (found == null) {
                    Text("Colle tes sons, un par ligne. Hush crée la playlist dans cet ordre.", color = Txt2, fontSize = 15.sp)
                    Field(name, { name = it }, "Nom de la playlist", single = true)
                    Field(artist, { artist = it }, "Artiste (si c'est le même pour tous)", single = true)
                    Field(text, { text = it }, "360Trickshot\nJapanexpo\nCR7 Man Utd\n…", single = false)
                    busy?.let { Text(it, color = Txt2, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                    PillButton(if (busy != null) "Recherche…" else "Trouver les sons") { search() }
                } else {
                    val ok = found.count { it.chosen != null }
                    Text("$ok/${found.size} trouvés · touche un son pour changer de version", color = Txt2, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    LazyColumn(Modifier.weight(1f, fill = false).heightIn(max = 420.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        itemsIndexed(found) { i, l ->
                            val r = l.chosen
                            Row(
                                Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).clickable(enabled = l.options.size > 1) {
                                    lines = found.toMutableList().also { it[i] = l.copy(pick = (l.pick + 1) % l.options.size) }
                                }.padding(vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text("${i + 1}", color = Txt3, fontSize = 13.sp, fontWeight = FontWeight.Bold, modifier = Modifier.width(26.dp))
                                Cover(model = r?.coverUrl, radius = 8.dp, modifier = Modifier.size(42.dp))
                                Spacer(Modifier.width(12.dp))
                                Column(Modifier.weight(1f)) {
                                    if (r != null) {
                                        Text(r.fullTitle, color = Txt, fontSize = 15.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(r.artistLine, color = Txt2, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    } else {
                                        Text(l.asked, color = Txt, fontSize = 15.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text("Pas trouvé, il sera sauté", color = Color(0xFFFFB547), fontSize = 13.sp)
                                    }
                                }
                                if (l.options.size > 1) Text("${l.pick + 1}/${l.options.size}", color = Txt3, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Box(Modifier.weight(1f)) { PillButton("Modifier", filled = false) { lines = null } }
                        Box(Modifier.weight(1f)) { PillButton(if (saving) "Création…" else "Créer la playlist") {
                            if (saving) return@PillButton
                            if (!SpotifyAuth.canWrite.value) { Player.showToast("Reconnecte Spotify pour que Hush puisse créer des playlists"); return@PillButton }
                            val ids = found.mapNotNull { it.chosen?.id }
                            if (ids.isEmpty()) { Player.showToast("Aucun son trouvé"); return@PillButton }
                            saving = true
                            scope.launch {
                                val title = name.trim().ifBlank { "Ma liste" }
                                runCatching {
                                    val p = MusicApi.createPlaylist(title, "Importée avec Hush")
                                    // un seul envoi, dans l'ordre de la liste (Spotify découpe par 100)
                                    MusicApi.addToPlaylist(p.id, ids, checkExisting = false)
                                    runCatching { PlaylistStore.load(force = true) }
                                }.onSuccess { Player.showToast("Playlist $title créée (${ids.size} sons)"); lines = null; text = ""; close() }
                                    .onFailure { Player.showToast(it.message ?: "Échec de la création") }
                                saving = false
                            }
                        } }
                    }
                }
                Spacer(Modifier.height(4.dp))
            }
        }
    }
}

@Composable
private fun Field(value: String, onChange: (String) -> Unit, hint: String, single: Boolean) {
    Box(
        Modifier.fillMaxWidth().let { if (single) it.height(50.dp) else it.heightIn(min = 140.dp, max = 260.dp) }
            .clip(RoundedCornerShape(16.dp)).background(Color.White.copy(alpha = 0.1f))
            .padding(horizontal = 16.dp, vertical = if (single) 0.dp else 12.dp),
        contentAlignment = if (single) Alignment.CenterStart else Alignment.TopStart,
    ) {
        if (value.isEmpty()) Text(hint, color = Txt3, fontSize = 16.sp)
        BasicTextField(
            value, onChange, singleLine = single,
            textStyle = TextStyle(color = Txt, fontSize = 16.sp, fontWeight = FontWeight.SemiBold),
            cursorBrush = SolidColor(Txt),
            modifier = Modifier.fillMaxWidth(),
        )
    }
}
