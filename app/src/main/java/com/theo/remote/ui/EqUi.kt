package com.theo.remote.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.theo.remote.AutoResume
import com.theo.remote.Eq
import com.theo.remote.Player
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.log2

// =====================================================================================
// Égaliseur 10 bandes et correction des écouteurs (dans Outils → Son)
// =====================================================================================

@Composable
private fun EqChip(label: String, on: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.clip(PillShape)
            .then(if (on) Modifier.background(Txt) else Modifier.glass(PillShape, fill = 0.08f, edge = 0.14f))
            .bounceClick(pressedScale = 0.93f, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 9.dp),
    ) { Text(label, color = if (on) Ink else Txt, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1) }
}

@Composable
private fun SoundCard(content: @Composable () -> Unit) {
    val shape = Rounded(22)
    Column(
        Modifier.fillMaxWidth().glass(shape, fill = 0.07f, edge = 0.12f).padding(Space.m),
        verticalArrangement = Arrangement.spacedBy(Space.s),
    ) { content() }
}

/** L'égaliseur : préréglages, puis les 10 bandes à glisser du doigt. */
@Composable
fun EqualizerCard() {
    val s by Eq.state.collectAsState()
    SoundCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Égaliseur", color = Txt, fontSize = 17.sp, fontWeight = Wt.ExtraBold, modifier = Modifier.weight(1f))
            if (!s.flat) Text(
                "Remettre à plat", color = Txt2, fontSize = 13.sp, fontWeight = FontWeight.Bold,
                modifier = Modifier.clip(PillShape).bounceClick { Eq.reset() }.padding(horizontal = 8.dp, vertical = 4.dp),
            )
        }
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Eq.PRESETS.forEach { p -> EqChip(p.label, s.preset == p.id) { Eq.setPreset(p.id) } }
            if (s.preset == Eq.CUSTOM || s.custom.any { it != 0f }) EqChip("Perso", s.preset == Eq.CUSTOM) { Eq.setPreset(Eq.CUSTOM) }
        }
        EqGraph(s.gains) { i, db -> Eq.setBand(i, db) }
        Text(
            "Glisse un point vers le haut ou le bas. Ça s'ajoute aux basses du bouton ≋ et à la correction de tes écouteurs.",
            color = Txt3, fontSize = 12.sp, lineHeight = 17.sp,
        )
    }
}

/** Position horizontale (0..1) d'une fréquence : les bandes sont espacées d'une octave. */
private fun xOf(f: Float): Float = ((log2(f / 31f) + 0.5f) / 10f).coerceIn(0f, 1f)

@Composable
private fun EqGraph(gains: List<Float>, onBand: (Int, Float) -> Unit) {
    val accent = Ok
    val measurer = rememberTextMeasurer()
    var active by remember { mutableIntStateOf(-1) }
    val haptic = rememberHaptic()
    val current by androidx.compose.runtime.rememberUpdatedState(gains)
    val baseStyle = LocalTextStyle.current
    Column {
        Canvas(
            Modifier.fillMaxWidth().height(190.dp).pointerInput(Unit) {
                val pad = 22.dp.toPx()
                awaitEachGesture {
                    val down = awaitFirstDown()
                    val col = (down.position.x / size.width * 10).toInt().coerceIn(0, 9)
                    active = col
                    down.consume()
                    var last = current[col]
                    // on part de la valeur actuelle : un simple appui ne fait pas sauter le point
                    val startY = down.position.y
                    val startDb = last
                    drag(down.id) { ch ->
                        ch.consume()
                        val mid = size.height / 2f
                        val dy = ch.position.y - startY
                        val v = (startDb - dy / (mid - pad) * Eq.MAX_DB).coerceIn(-Eq.MAX_DB, Eq.MAX_DB)
                        val snapped = Math.round(v * 2) / 2f
                        if (snapped != last) {
                            last = snapped
                            if (snapped == 0f || snapped % 3f == 0f) haptic()
                            onBand(col, snapped)
                        }
                    }
                    active = -1
                }
            },
        ) {
            val pad = 22.dp.toPx()
            val mid = size.height / 2f
            fun y(db: Float) = mid - db / Eq.MAX_DB * (mid - pad)
            val w = size.width
            // repères : 0 dB plus marqué, ±6 et ±12 discrets
            listOf(-12f, -6f, 6f, 12f).forEach { db ->
                drawLine(Color.White.copy(alpha = 0.05f), Offset(0f, y(db)), Offset(w, y(db)), 1.dp.toPx())
            }
            drawLine(Color.White.copy(alpha = 0.16f), Offset(0f, mid), Offset(w, mid), 1.dp.toPx())
            // un rail par bande
            for (i in 0 until 10) {
                val x = (i + 0.5f) / 10f * w
                drawLine(
                    Color.White.copy(alpha = if (i == active) 0.22f else 0.07f), Offset(x, pad), Offset(x, size.height - pad),
                    2.dp.toPx(), cap = StrokeCap.Round,
                )
            }
            // la courbe, lissée comme ce que tu entends, et sa lueur dessous
            val curve = Path()
            val fill = Path()
            val steps = 90
            for (k in 0..steps) {
                val t = k / steps.toFloat()
                val x0 = 0.05f + t * 0.9f
                val f = 31f * Math.pow(2.0, (x0 * 10f - 0.5f).toDouble()).toFloat()
                val px = xOf(f) * w
                val py = y(Eq.userAt(gains, f))
                if (k == 0) { curve.moveTo(px, py); fill.moveTo(px, mid); fill.lineTo(px, py) } else { curve.lineTo(px, py); fill.lineTo(px, py) }
                if (k == steps) fill.lineTo(px, mid)
            }
            fill.close()
            drawPath(fill, Brush.verticalGradient(listOf(accent.copy(alpha = 0.32f), accent.copy(alpha = 0.04f), accent.copy(alpha = 0.32f)), startY = pad, endY = size.height - pad))
            drawPath(curve, accent, style = Stroke(2.5.dp.toPx(), cap = StrokeCap.Round))
            // les points
            for (i in 0 until 10) {
                val x = (i + 0.5f) / 10f * w
                val py = y(gains[i])
                val on = i == active
                if (on) drawCircle(accent.copy(alpha = 0.3f), 15.dp.toPx(), Offset(x, py))
                drawCircle(Color.White, (if (on) 8.dp else 6.dp).toPx(), Offset(x, py))
                drawCircle(accent, (if (on) 3.5.dp else 2.5.dp).toPx(), Offset(x, py))
            }
            // la valeur du point qu'on bouge
            if (active in 0..9) {
                val g = gains[active]
                val label = (if (g > 0) "+" else "") + (if (g % 1f == 0f) "${g.toInt()}" else "$g") + " dB"
                val r = measurer.measure(label, baseStyle.copy(color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold))
                val x = ((active + 0.5f) / 10f * w - r.size.width / 2f).coerceIn(0f, w - r.size.width)
                val py = y(g)
                val ty = if (py - 30.dp.toPx() < 0) py + 14.dp.toPx() else py - 30.dp.toPx()
                drawText(r, topLeft = Offset(x, ty))
            }
        }
        Row(Modifier.fillMaxWidth()) {
            Eq.LABELS.forEachIndexed { i, l ->
                Text(
                    l, color = if (i == active) Txt else Txt3, fontSize = 11.sp, fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center, modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

/** La correction des écouteurs : on reconnaît le modèle, ou tu le cherches. */
@Composable
fun HeadphoneFixCard() {
    val out by Eq.output.collectAsState()
    val fixes by Eq.fixes.collectAsState()
    val devices by AutoResume.devices.collectAsState()
    val scope = rememberCoroutineScope()
    var suggestion by remember(out) { mutableStateOf<Eq.Model?>(null) }
    LaunchedEffect(out) { suggestion = out?.let { Eq.suggest(it) } }
    var searching by remember(out) { mutableStateOf(false) }
    var query by remember(out) { mutableStateOf("") }
    var results by remember { mutableStateOf<List<Eq.Model>>(emptyList()) }
    LaunchedEffect(query) {
        delay(120)
        results = Eq.search(query)
    }
    var busy by remember { mutableStateOf<String?>(null) }
    fun applyModel(dev: String, m: Eq.Model) {
        if (busy != null) return
        busy = m.name
        scope.launch {
            val ok = Eq.applyModel(dev, m)
            busy = null
            if (ok) {
                searching = false
                Player.showToast("Correction ${m.name} appliquée")
            } else Player.showToast("Impossible de télécharger la correction, vérifie ta connexion")
        }
    }

    SoundCard {
        Text("Correction des écouteurs", color = Txt, fontSize = 17.sp, fontWeight = Wt.ExtraBold)
        val dev = out
        if (dev == null) {
            Text(
                "Connecte tes écouteurs ou ton casque : Hush corrige leur son pour qu'ils sonnent juste, à partir de mesures faites en labo (AutoEQ).",
                color = Txt2, fontSize = 13.sp, lineHeight = 19.sp,
            )
            val known = fixes.filter { it.value.on }.keys
            if (known.isNotEmpty()) Text("Déjà réglés : ${known.joinToString(", ")}", color = Txt3, fontSize = 12.sp, lineHeight = 17.sp)
            return@SoundCard
        }
        Text("Sortie : $dev", color = Txt2, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (devices.firstOrNull { it.name == dev }?.car == true) {
            Text(
                "C'est ta voiture : pas de correction d'écouteurs ici. Le préréglage Voiture de l'égaliseur est fait pour ça.",
                color = Txt3, fontSize = 12.sp, lineHeight = 17.sp,
            )
            return@SoundCard
        }
        val fix = fixes[dev]
        if (fix != null && !searching) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(fix.model, color = Txt, fontSize = 15.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(if (fix.on) "Correction appliquée" else "Correction coupée", color = if (fix.on) Ok else Txt3, fontSize = 12.sp)
                }
                Spacer(Modifier.width(Space.s))
                GlassSwitch(fix.on) { Eq.setFixOn(dev, it) }
            }
            FixCurve(fix.curve, fix.on)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                EqChip("Changer de modèle", false) { searching = true; query = "" }
                EqChip("Retirer", false) { Eq.forgetFix(dev) }
            }
            Text("Elle ne s'applique que quand ces écouteurs jouent le son.", color = Txt3, fontSize = 12.sp, lineHeight = 17.sp)
            return@SoundCard
        }
        val sug = suggestion
        if (sug != null && !searching) {
            Text("Ce sont des ${sug.name} ?", color = Txt, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                EqChip(if (busy == sug.name) "Téléchargement…" else "Oui, corriger", true) { applyModel(dev, sug) }
                EqChip("Non, chercher", false) { searching = true; query = "" }
            }
            return@SoundCard
        }
        Row(
            Modifier.fillMaxWidth().height(46.dp).clip(PillShape).background(Color.White.copy(alpha = 0.08f)).padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(HI.Search, contentDescription = null, tint = Txt2, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(10.dp))
            Box(Modifier.weight(1f)) {
                if (query.isEmpty()) Text("Marque et modèle", color = Txt3, fontSize = 15.sp)
                BasicTextField(
                    query, { query = it }, singleLine = true,
                    textStyle = LocalTextStyle.current.copy(color = Txt, fontSize = 15.sp, fontWeight = FontWeight.SemiBold),
                    cursorBrush = SolidColor(Txt), modifier = Modifier.fillMaxWidth(),
                )
            }
        }
        if (query.isBlank()) {
            Text("Par exemple : buds2 pro, airpods pro 2, wh-1000xm5…", color = Txt3, fontSize = 12.sp)
        } else if (results.isEmpty()) {
            Text("Aucun modèle trouvé. Essaie juste la marque ou un bout du nom.", color = Txt3, fontSize = 12.sp)
        } else {
            Column {
                results.take(8).forEach { m ->
                    Row(
                        Modifier.fillMaxWidth().clip(Rounded(12)).bounceClick(pressedScale = 0.98f) { applyModel(dev, m) }
                            .padding(horizontal = 6.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(m.name, color = Txt, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                        if (busy == m.name) Text("…", color = Txt2, fontSize = 14.sp)
                    }
                }
            }
        }
        if (searching) EqChip("Annuler", false) { searching = false }
    }
}

/** Petite courbe de la correction (ce que Hush change sur tes écouteurs). */
@Composable
private fun FixCurve(curve: List<Pair<Float, Float>>, on: Boolean) {
    val accent = if (on) Ok else Txt3
    Canvas(Modifier.fillMaxWidth().height(70.dp)) {
        val mid = size.height / 2f
        val span = (curve.maxOfOrNull { kotlin.math.abs(it.second) } ?: 6f).coerceAtLeast(6f)
        drawLine(Color.White.copy(alpha = 0.12f), Offset(0f, mid), Offset(size.width, mid), 1.dp.toPx())
        val p = Path()
        val steps = 80
        for (k in 0..steps) {
            val t = k / steps.toFloat()
            // de 20 Hz à 20 kHz
            val f = 20f * Math.pow(1000.0, t.toDouble()).toFloat()
            val x = t * size.width
            val y = mid - Eq.interp(curve, f) / span * (mid - 4.dp.toPx())
            if (k == 0) p.moveTo(x, y) else p.lineTo(x, y)
        }
        drawPath(p, accent, style = Stroke(2.dp.toPx(), cap = StrokeCap.Round))
    }
}
