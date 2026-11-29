package com.theo.remote.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.theo.remote.MusicMap

/** La carte de ta musique : d'où viennent les artistes que tu écoutes. */
@Composable
fun MusicMapPanel() {
    val ctx = LocalContext.current
    val st by MusicMap.state.collectAsState()
    LaunchedEffect(Unit) { MusicMap.load(ctx) }
    var openCode by remember { mutableStateOf<String?>(null) }
    val total = st.countries.sumOf { it.plays }.coerceAtLeast(1)

    LazyColumn(
        Modifier.fillMaxSize().statusBarsPadding(),
        contentPadding = PaddingValues(start = Space.gutter, end = Space.gutter, bottom = 120.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item(key = "head") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                PanelTitle("Ta carte")
                Text(
                    when {
                        st.countries.isEmpty() && st.loading -> "Je cherche d'où viennent tes artistes… ${st.done}/${st.total}"
                        st.countries.isEmpty() -> "Écoute un peu de musique, ta carte se remplira toute seule."
                        else -> "${st.countries.size} pays · ${st.countries.sumOf { it.artists.size }} artistes" + if (st.loading) " · je continue (${st.done}/${st.total})" else ""
                    },
                    color = Txt2, fontSize = 14.sp,
                )
                WorldDots(st.countries)
            }
        }
        items(st.countries, key = { it.code }) { c ->
            val share = c.plays.toFloat() / total
            Column(
                Modifier.fillMaxWidth().clip(Rounded(16)).background(Color.White.copy(alpha = 0.05f))
                    .bounceClick(pressedScale = 0.98f) { openCode = if (openCode == c.code) null else c.code }.padding(14.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(MusicMap.flag(c.code), fontSize = 26.sp)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(MusicMap.countryName(c.code), color = Txt, fontSize = 16.sp, fontWeight = FontWeight.ExtraBold)
                        Text(
                            "${c.artists.size} artiste${if (c.artists.size > 1) "s" else ""} · " + c.artists.take(3).joinToString(", ") { it.first },
                            color = Txt2, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Text("${(share * 100).toInt()} %", color = Txt, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.height(8.dp))
                Box(Modifier.fillMaxWidth().height(5.dp).clip(RoundPill).background(Color.White.copy(alpha = 0.08f))) {
                    Box(Modifier.fillMaxHeight().fillMaxWidth(share.coerceIn(0.02f, 1f)).clip(RoundPill).background(Ok))
                }
                if (openCode == c.code) {
                    Spacer(Modifier.height(10.dp))
                    c.artists.forEach { (n, plays) ->
                        Row(Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
                            Text(n, color = Txt, fontSize = 14.sp, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("$plays écoute${if (plays > 1) "s" else ""}", color = Txt2, fontSize = 12.sp)
                        }
                    }
                }
            }
        }
        if (st.unknown > 0 && !st.loading) item(key = "unknown") {
            Text("Pays inconnu pour ${st.unknown} artiste${if (st.unknown > 1) "s" else ""} (pas trouvé·s dans MusicBrainz).", color = Txt3, fontSize = 12.sp)
        }
    }
}

/** Planisphère en points lumineux : un point par pays, plus gros quand tu l'écoutes beaucoup. */
@Composable
private fun WorldDots(countries: List<MusicMap.Country>) {
    val accent = Ok
    val max = countries.maxOfOrNull { it.plays }?.toFloat() ?: 1f
    Canvas(
        Modifier.fillMaxWidth().aspectRatio(2f).clip(Rounded(18))
            .background(Brush.verticalGradient(listOf(Color(0xFF0D1220), Color(0xFF05070C)))),
    ) {
        val w = size.width; val h = size.height
        fun pos(lat: Float, lon: Float) = Offset((lon + 180f) / 360f * w, (85f - lat) / 145f * h)
        // trame discrète (méridiens et parallèles)
        for (lon in -150..150 step 30) drawLine(Color.White.copy(alpha = 0.05f), pos(85f, lon.toFloat()), pos(-60f, lon.toFloat()), 1f)
        for (lat in -60..80 step 20) drawLine(Color.White.copy(alpha = 0.05f), pos(lat.toFloat(), -180f), pos(lat.toFloat(), 180f), 1f)
        // tous les pays connus en tout petits points : la forme du monde se devine
        MusicMap.centers.values.forEach { (la, lo) -> drawCircle(Color.White.copy(alpha = 0.12f), 2.dp.toPx(), pos(la, lo)) }
        countries.forEach { c ->
            val (la, lo) = MusicMap.centers[c.code] ?: return@forEach
            val k = (c.plays / max).coerceIn(0.08f, 1f)
            val r = (4f + 14f * k).dp.toPx()
            val p = pos(la, lo)
            drawCircle(Brush.radialGradient(listOf(accent.copy(alpha = 0.55f), Color.Transparent), center = p, radius = r * 2.4f), r * 2.4f, p)
            drawCircle(accent, r * 0.45f, p)
        }
    }
}
