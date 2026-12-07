package com.theo.remote.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.theo.remote.LocalMusic
import com.theo.remote.MixQueue
import com.theo.remote.Recognizer
import com.theo.remote.MusicApi
import com.theo.remote.UnifiedLogic
import com.theo.remote.UnifiedLogic.Origin

/** Un son de la bibliothèque unifiée : la version Spotify et/ou le fichier du téléphone. */
private data class Any2(val spotify: MusicApi.Result?, val local: LocalMusic.Track?, val cover: Any?)

/** Tous tes sons au même endroit : Spotify, téléphone et sons trouvés à l'écoute. */
@Composable
fun AllSongsPanel() {
    val ctx = LocalContext.current
    val local by LocalMusic.tracks.collectAsState()
    val found by Recognizer.history.collectAsState()
    var favs by remember { mutableStateOf<List<MusicApi.Result>?>(null) }
    var query by remember { mutableStateOf("") }
    var origin by remember { mutableStateOf<Origin?>(null) }
    LaunchedEffect(Unit) { favs = runCatching { InstantPlaylist.favorites() }.getOrDefault(emptyList()) }

    val merged = remember(favs, local, found) {
        val srcs = ArrayList<UnifiedLogic.Src<Any2>>()
        favs.orEmpty().forEach { srcs += UnifiedLogic.Src(Origin.Spotify, Any2(it, null, it.coverUrl), it.title, it.artistLine) }
        local.forEach { t -> srcs += UnifiedLogic.Src(Origin.Local, Any2(null, t, t.art?.let { java.io.File(it) }), t.title, t.artist) }
        found.forEach { f -> srcs += UnifiedLogic.Src(Origin.Found, Any2(f.spotify, null, f.spotify?.coverUrl), f.title, f.artist) }
        UnifiedLogic.merge(srcs)
    }
    val shown = remember(merged, query, origin) { UnifiedLogic.filter(merged, query, origin) }

    fun entryOf(m: UnifiedLogic.Merged<Any2>): LocalMusic.Entry? {
        val t = m.all.firstNotNullOfOrNull { it.item.spotify }
        val l = m.all.firstNotNullOfOrNull { it.item.local }
        return t?.let { LocalMusic.Entry.T(it) } ?: l?.let { LocalMusic.Entry.L(it) }
    }

    LazyColumn(
        Modifier.fillMaxSize().statusBarsPadding(),
        contentPadding = PaddingValues(start = Space.gutter, end = Space.gutter, bottom = 120.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        item(key = "head") {
            Column(verticalArrangement = Arrangement.spacedBy(Space.m)) {
                PanelTitle("Tous tes sons")
                Text(
                    if (favs == null) "Je rassemble tes favoris…" else "${merged.size} sons : Spotify, ton téléphone et ce que tu as trouvé à l'écoute",
                    color = Txt2, fontSize = 14.sp,
                )
                Row(
                    Modifier.fillMaxWidth().height(50.dp).clip(PillShape).background(Color.White.copy(alpha = 0.08f)).padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(HI.Search, contentDescription = null, tint = Txt2, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(10.dp))
                    Box(Modifier.weight(1f)) {
                        if (query.isEmpty()) Text("Chercher partout", color = Txt3, fontSize = 15.sp)
                        BasicTextField(
                            query, { query = it }, singleLine = true,
                            textStyle = TextStyle(color = Txt, fontSize = 15.sp, fontWeight = FontWeight.SemiBold),
                            cursorBrush = SolidColor(Txt), modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(Space.s)) {
                    (listOf<Origin?>(null) + Origin.entries).forEach { o ->
                        val on = origin == o
                        Box(
                            Modifier.height(40.dp).clip(PillShape).background(if (on) Txt else Color.White.copy(alpha = 0.08f))
                                .bounceClick { origin = o }.padding(horizontal = 16.dp),
                            contentAlignment = Alignment.Center,
                        ) { Text(o?.label ?: "Tout", color = if (on) Ink else Txt, fontSize = 14.sp, fontWeight = FontWeight.ExtraBold) }
                    }
                }
                if (shown.isNotEmpty()) Row(horizontalArrangement = Arrangement.spacedBy(Space.s)) {
                    BigAction(HI.Play, "Lire", Modifier.weight(1f)) {
                        val e = shown.mapNotNull { entryOf(it) }
                        if (e.isNotEmpty()) MixQueue.play(ctx, e)
                    }
                    BigAction(HI.Shuffle, "Aléatoire", Modifier.weight(1f)) {
                        val e = shown.mapNotNull { entryOf(it) }
                        if (e.isNotEmpty()) MixQueue.play(ctx, com.theo.remote.SmartShuffle.order(e, { m -> when (m) { is LocalMusic.Entry.L -> m.t.title; is LocalMusic.Entry.T -> m.r.title } }, { m -> when (m) { is LocalMusic.Entry.L -> m.t.artist; is LocalMusic.Entry.T -> m.r.artistLine } }))
                    }
                }
                Spacer(Modifier.height(4.dp))
            }
        }
        itemsIndexed(shown, key = { _, m -> m.key }) { i, m ->
            Row(
                Modifier.fillMaxWidth().clip(PillShape).bounceClick(pressedScale = 0.98f) {
                    // tout ce qui est affiché devient la suite, à partir de ce son
                    val e = shown.mapNotNull { entryOf(it) }
                    val start = shown.take(i).count { entryOf(it) != null }
                    if (e.isNotEmpty()) MixQueue.play(ctx, e, start)
                }.padding(horizontal = 6.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Cover(model = m.all.firstNotNullOfOrNull { it.item.cover }, radius = 10.dp, modifier = Modifier.size(50.dp))
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(m.title, color = Txt, fontSize = 15.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(m.artist, color = Txt2, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Spacer(Modifier.width(8.dp))
                m.origins.forEach { o ->
                    Text(
                        o.label, color = Ink, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier.padding(start = 4.dp).clip(PillShape).background(if (o == Origin.Spotify) Txt else Txt2).padding(horizontal = 6.dp, vertical = 2.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun BigAction(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, modifier: Modifier, onClick: () -> Unit) {
    Row(
        modifier.height(56.dp).clip(PillShape).background(Color.White.copy(alpha = 0.10f)).bounceClick(onClick = onClick),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center,
    ) {
        Icon(icon, contentDescription = null, tint = Txt, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(8.dp))
        Text(label, color = Txt, fontSize = 15.sp, fontWeight = FontWeight.ExtraBold)
    }
}

/** Carte d'entrée dans la Bibliothèque. */
@Composable
fun AllSongsCard() {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 64.dp).clip(PillShape).glass(PillShape, fill = 0.08f)
            .bounceClick(pressedScale = 0.98f) { Panels.show(Panels.Kind.AllSongs) }.padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(HI.Queue, contentDescription = null, tint = Txt, modifier = Modifier.size(24.dp))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text("Tous tes sons", color = Txt, fontSize = 16.sp, fontWeight = FontWeight.Black)
            Text("Spotify, téléphone et sons trouvés, ensemble", color = Txt2, fontSize = 13.sp)
        }
    }
}
