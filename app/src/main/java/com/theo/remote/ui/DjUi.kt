package com.theo.remote.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.theo.remote.DjHush
import com.theo.remote.DjLogic

/** DJ Hush : une radio sans fin à ton goût. */
@Composable
fun DjPanel() {
    val ctx = LocalContext.current
    val s by DjHush.state.collectAsState()
    Column(
        Modifier.fillMaxSize().statusBarsPadding().verticalScroll(rememberScrollState())
            .padding(horizontal = Space.gutter).padding(bottom = 60.dp),
        verticalArrangement = Arrangement.spacedBy(Space.m),
    ) {
        PanelTitle("DJ Hush")
        Text(
            "Une radio qui ne s'arrête jamais : surtout tes favoris, des sons que tu n'as pas lancés depuis longtemps, et des découvertes proches. Elle apprend avec « Plus de ça » et « Jamais ça ».",
            color = Txt2, fontSize = 15.sp, lineHeight = 21.sp,
        )

        Text("Énergie", color = Txt, fontSize = 15.sp, fontWeight = FontWeight.ExtraBold)
        Row(Modifier.fillMaxWidth().glass(PillShape, fill = 0.07f).padding(4.dp)) {
            listOf(DjLogic.Energy.Calm to "Calme", DjLogic.Energy.Normal to "Normal", DjLogic.Energy.Hype to "Énergique").forEach { (e, label) ->
                val on = s.energy == e
                Box(
                    Modifier.weight(1f).height(44.dp).clip(PillShape).background(if (on) Txt else Color.Transparent).bounceClick { DjHush.setEnergy(e) },
                    contentAlignment = Alignment.Center,
                ) { Text(label, color = if (on) Ink else Txt2, fontSize = 14.sp, fontWeight = if (on) FontWeight.ExtraBold else FontWeight.Bold) }
            }
        }

        // gros bouton : lancer / arrêter
        Box(
            Modifier.fillMaxWidth().height(76.dp).clip(PillShape).background(if (s.on) Color.White.copy(alpha = 0.10f) else Txt)
                .bounceClick(pressedScale = 0.97f) { if (s.on) DjHush.stop() else DjHush.start(ctx) },
            contentAlignment = Alignment.Center,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(if (s.on) HI.Close else HI.Radio, contentDescription = null, tint = if (s.on) Txt else Ink, modifier = Modifier.size(28.dp))
                Spacer(Modifier.width(10.dp))
                Text(
                    when { s.busy != null -> s.busy!!; s.on -> "Arrêter la radio"; else -> "Lancer DJ Hush" },
                    color = if (s.on) Txt else Ink, fontSize = 18.sp, fontWeight = FontWeight.Black,
                )
            }
        }

        if (s.on) {
            Row(horizontalArrangement = Arrangement.spacedBy(Space.s)) {
                DjAction(HI.Heart, "Plus de ça", Modifier.weight(1f)) { DjHush.moreOfThis() }
                DjAction(HI.Close, "Jamais ça", Modifier.weight(1f)) { DjHush.neverThis() }
            }
            Text("« Jamais ça » 3 fois sur le même artiste : il ne repasse plus du tout.", color = Txt3, fontSize = 13.sp)
        }

        if (s.counts.isNotEmpty()) {
            val fav = s.counts[DjLogic.Src.Fav] ?: 0
            val old = s.counts[DjLogic.Src.Forgotten] ?: 0
            val disc = s.counts[DjLogic.Src.Discovery] ?: 0
            Text("En réserve : $fav favoris récents · $old oubliés · $disc découvertes", color = Txt2, fontSize = 14.sp)
        }

        if (DjHush.bannedCount > 0 || !s.on) {
            Text(
                "Oublier mes « plus de ça » et « jamais ça »",
                color = Txt3, fontSize = 14.sp, fontWeight = FontWeight.Bold,
                modifier = Modifier.clip(PillShape).bounceClick { DjHush.resetTaste(ctx) }.padding(vertical = 10.dp),
            )
        }
    }
}

@Composable
private fun DjAction(icon: ImageVector, label: String, modifier: Modifier, onClick: () -> Unit) {
    Row(
        modifier.height(60.dp).clip(PillShape).background(Color.White.copy(alpha = 0.08f)).bounceClick(onClick = onClick).padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        Icon(icon, contentDescription = null, tint = Txt, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(8.dp))
        Text(label, color = Txt, fontSize = 15.sp, fontWeight = FontWeight.ExtraBold)
    }
}

/** La carte d'entrée dans la Bibliothèque. */
@Composable
fun DjCard() {
    val s by DjHush.state.collectAsState()
    Row(
        Modifier.fillMaxWidth().heightIn(min = 64.dp).clip(PillShape).glass(PillShape, fill = 0.08f)
            .bounceClick(pressedScale = 0.98f) { Panels.show(Panels.Kind.Dj) }.padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(HI.Radio, contentDescription = null, tint = if (s.on) Ok else Txt, modifier = Modifier.size(24.dp))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text("DJ Hush", color = Txt, fontSize = 16.sp, fontWeight = FontWeight.Black)
            Text(if (s.on) "En direct, à ton goût" else "Une radio sans fin, faite pour toi", color = Txt2, fontSize = 13.sp)
        }
        Icon(HI.Play, contentDescription = null, tint = Txt2, modifier = Modifier.size(22.dp))
    }
}
