package com.theo.remote.ui

import android.graphics.Typeface
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.theo.remote.Accent
import com.theo.remote.Features
import com.theo.remote.Rewards
import androidx.glance.appwidget.updateAll
import kotlinx.coroutines.launch

// ---------------------------------------------------------------- police

/** Les polices au choix (celles du téléphone : rien à télécharger). */
val FontChoices = listOf(
    "inter" to "Inter",
    "system" to "Système",
    "condensed" to "Serrée",
    "serif" to "Élégante",
    "mono" to "Machine",
    "casual" to "Manuscrite",
)

fun fontFamilyOf(id: String): FontFamily = when (id) {
    "condensed" -> FontFamily(Typeface.create("sans-serif-condensed", Typeface.NORMAL))
    "serif" -> FontFamily.Serif
    "mono" -> FontFamily.Monospace
    "casual" -> FontFamily(Typeface.create("casual", Typeface.NORMAL))
    "system" -> FontFamily.Default
    // « inter » : avant, la police du téléphone ; avec le look Studio, la vraie Inter fournie avec Hush
    else -> if (studioOn) InterFamily else FontFamily.Default
}

/** La typo Material avec la police choisie partout. */
fun typographyWith(f: FontFamily): Typography {
    val t = Typography()
    if (f == FontFamily.Default) return t
    fun TextStyle.w() = copy(fontFamily = f)
    return Typography(
        displayLarge = t.displayLarge.w(), displayMedium = t.displayMedium.w(), displaySmall = t.displaySmall.w(),
        headlineLarge = t.headlineLarge.w(), headlineMedium = t.headlineMedium.w(), headlineSmall = t.headlineSmall.w(),
        titleLarge = t.titleLarge.w(), titleMedium = t.titleMedium.w(), titleSmall = t.titleSmall.w(),
        bodyLarge = t.bodyLarge.w(), bodyMedium = t.bodyMedium.w(), bodySmall = t.bodySmall.w(),
        labelLarge = t.labelLarge.w(), labelMedium = t.labelMedium.w(), labelSmall = t.labelSmall.w(),
    )
}

// ---------------------------------------------------------------- look

data class Look(val id: String, val name: String, val desc: String)

val Looks = listOf(
    Look("bitchord", "BitChord", "Barre sans les noms, pochette bord à bord, verre liquide, tout en blanc"),
    Look("dock", "Dock", "Noir, cartes à fin liseré, boutons en pilule, accent vert"),
    Look("verre", "Verre", "Verre dépoli et reflets, le look de Hush"),
    Look("net", "Net", "Surfaces grises unies, sans transparence"),
    Look("neon", "Néon", "Noir pur et liserés lumineux de ta couleur"),
    Look("noir", "Noir", "Juste un fond noir, tout le reste ne change pas"),
)

/** Un look règle d'un coup les options d'affichage qui vont avec (chacune reste modifiable après). */
fun setLook(id: String) {
    val now = Features.flags.value
    // en quittant le look BitChord, la barre et le mini-lecteur reviennent à ceux du Dock
    val f = if (now.look == "bitchord" && id != "bitchord") now.copy(navStyle = "dock", miniStyle = "contour", accent = "herbe", adaptiveColor = true) else now
    Features.set(
        when (id) {
            "bitchord" -> f.copy(
                look = id, refonte = true, studio = true, flatStyle = false, liquidGlass = true, amoled = true, bgColor = "noir", accent = "white",
                navStyle = "chord", miniStyle = "chord", threeTabs = true, tabLabels = false, wavyBar = false, playerBg = "pochette", adaptiveColor = false,
            )
            "net" -> f.copy(look = id, flatStyle = true, liquidGlass = false)
            "dock" -> f.copy(look = id, flatStyle = false, liquidGlass = true, amoled = true, accent = "herbe", navStyle = "dock", miniStyle = "contour")
            "neon" -> f.copy(look = id, flatStyle = false, liquidGlass = false, amoled = true)
            "noir" -> f.copy(look = id)
            else -> f.copy(look = "verre", flatStyle = false, liquidGlass = true, amoled = false)
        },
    )
}

// ---------------------------------------------------------------- page

private val AccentNames = mapOf(
    "violet" to "Lilas", "green" to "Menthe", "blue" to "Bleu", "pink" to "Rose", "orange" to "Orange",
    "cover" to "Pochette", "gold" to "Or", "neon" to "Néon", "ruby" to "Rubis",
    "cyan" to "Cyan", "red" to "Corail", "lime" to "Citron", "sand" to "Sable", "white" to "Blanc", "herbe" to "Herbe",
)

private val IconNames = mapOf(
    null to "Onde", "icon:unie" to "Unie", "icon:givree" to "Givrée", "icon:aurore" to "Aurore", "icon:champagne" to "Champagne",
    "icon:cerclee" to "Cerclée", "icon:brique" to "Brique", "icon:sapin" to "Sapin", "icon:encre" to "Encre", "icon:or" to "Or",
    "icon:lilas" to "Lilas", "icon:rouge" to "Rouge", "icon:bleu" to "Bleu", "icon:vert" to "Vert", "icon:rose" to "Rose", "icon:orange" to "Orange", "icon:jaune" to "Jaune", "icon:noir" to "Noir",
)

/** Personnaliser : look, couleur, police et icône de l'appli. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StylePanel() {
    val f by Features.flags.collectAsState()
    val ctx = LocalContext.current
    Column(
        Modifier.fillMaxSize().statusBarsPadding().verticalScroll(rememberScrollState())
            .padding(horizontal = Space.gutter).padding(bottom = 80.dp),
        verticalArrangement = Arrangement.spacedBy(Space.m),
    ) {
        PanelTitle("Personnaliser")

        StyleLabel("Look")
        Looks.forEach { l ->
            val on = f.look == l.id
            Row(
                Modifier.fillMaxWidth().clip(PillShape)
                    .background(if (on) Color.White.copy(alpha = 0.12f) else Color.White.copy(alpha = 0.05f))
                    .then(if (on) Modifier.border(1.5.dp, Ok, PillShape) else Modifier)
                    .bounceClick(pressedScale = 0.98f) { setLook(l.id) }.padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                LookSwatch(l.id)
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(l.name, color = Txt, fontSize = 17.sp, fontWeight = Wt.Black)
                    Text(l.desc, color = Txt2, fontSize = 13.sp)
                }
                if (on) Icon(HI.Check, contentDescription = "Choisi", tint = Ok, modifier = Modifier.size(22.dp))
            }
        }

        if (f.look == "bitchord") ChordSettings(f)

        StyleLabel("Design")
        StyleToggle("Nouveau design", "Épuré, fond uni, barre et mini-lecteur en verre dépoli. Coupé : l'ancien design", f.refonte) { Features.set(f.copy(refonte = it)) }

        if (f.refonte) {
            StyleLabel("Couleur du fond")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                BgColors.presets.forEach { (id, nc) ->
                    val on = f.bgColor == id
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(
                            Modifier.size(52.dp).clip(PillShape).background(Color(nc.second))
                                .border(if (on) 3.dp else 1.dp, if (on) Color.White else Color.White.copy(alpha = 0.18f), PillShape)
                                .bounceClick { Features.set(Features.flags.value.copy(bgColor = id)) },
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(nc.first, color = if (on) Txt else Txt2, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
            Text("Fond libre", color = Txt, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            HueBar(
                hue = f.bgColor.removePrefix("hue:").toIntOrNull()?.takeIf { f.bgColor.startsWith("hue:") },
                onHue = { h -> Features.set(Features.flags.value.copy(bgColor = "hue:$h")) },
            )
            StyleLabel("Fond du lecteur")
            StyleChips(listOf("pochette" to "Pochette floutée", "couleur" to "Couleur du fond"), f.playerBg) { Features.set(f.copy(playerBg = it)) }
        }

        StyleLabel("Couleur")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Accent.presets.forEach { (id, c) ->
                val on = f.accent == id
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(
                        Modifier.size(52.dp).clip(PillShape)
                            .background(if (c == 0L) Brush.linearGradient(listOf(Color(0xFFFF8A65), Color(0xFF7C4DFF))) else Brush.linearGradient(listOf(Color(c), Color(c))))
                            .then(if (on) Modifier.border(3.dp, Color.White, PillShape) else Modifier)
                            .bounceClick { Features.set(f.copy(accent = id)) },
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(AccentNames[id] ?: id, color = if (on) Txt else Txt2, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
        }

        // couleur libre : n'importe quelle teinte au doigt
        Text("Couleur libre", color = Txt, fontSize = 15.sp, fontWeight = FontWeight.Bold)
        HueBar(
            hue = f.accent.removePrefix("hue:").toIntOrNull()?.takeIf { f.accent.startsWith("hue:") },
            onHue = { h -> Features.set(Features.flags.value.copy(accent = "hue:$h")) },
        )

        StyleLabel("Taille du texte")
        StyleChips(listOf(90 to "Petit", 100 to "Normal", 110 to "Grand", 125 to "Très grand"), f.textScale) { Features.set(f.copy(textScale = it)) }

        StyleLabel("Mini-lecteur")
        StyleChips(listOf("chord" to "BitChord", "contour" to "Contour", "givre" to "Verre dépoli", "pochette" to "Couleur du son", "verre" to "Verre", "noir" to "Noir"), f.miniStyle) { Features.set(f.copy(miniStyle = it)) }

        StyleLabel("Barre d'onglets")
        StyleChips(listOf("chord" to "BitChord", "dock" to "Dock", "bulle" to "Bulle de verre", "classique" to "Classique"), f.navStyle) { Features.set(f.copy(navStyle = it)) }
        StyleToggle("Noms sous les icônes", "Accueil, Recherche, Biblio… écrits sous chaque icône", f.tabLabels) { Features.set(f.copy(tabLabels = it)) }
        StyleToggle("3 onglets seulement", "Stats et Cartes passent en boutons dans la Biblio", f.threeTabs) { Features.set(f.copy(threeTabs = it)) }

        StyleLabel("Lecteur")
        StyleToggle("Lecteur en verre", "Pochette bord à bord et grand panneau de verre", f.glassPlayer) { Features.set(f.copy(glassPlayer = it)) }
        StyleToggle("Pochette floutée en fond", "Sinon : juste les couleurs de la pochette", f.coverBackground) { Features.set(f.copy(coverBackground = it)) }
        StyleToggle("Pochette animée", "Elle respire au rythme du son", f.animatedCover) { Features.set(f.copy(animatedCover = it)) }
        // (pas de compteur dans le lecteur du look BitChord)
        if (f.look != "bitchord") StyleToggle("Compteur d'écoutes", "87e écoute sous le titre, et les paliers fêtés (100e, 500e…)", f.playCount) { Features.set(f.copy(playCount = it)) }
        StyleToggle("Barre ondulée", "La progression ondule pendant la lecture", f.wavyBar) { Features.set(f.copy(wavyBar = it)) }
        StyleToggle("Changement de son en douceur", "La pochette glisse à chaque nouveau son", f.smoothChange) { Features.set(f.copy(smoothChange = it)) }

        StyleLabel("Disposition")
        StyleToggle("Couleur adaptative", "Onglets et boutons prennent la couleur de la pochette", f.adaptiveColor) { Features.set(f.copy(adaptiveColor = it)) }
        StyleToggle("Accueil compact", "Cartes plus petites, plus de sons d'un coup", f.compactHome) { Features.set(f.copy(compactHome = it)) }
        StyleToggle("Mode gaucher", "Cœur, menu et boutons du lecteur à gauche", f.leftHanded) { Features.set(f.copy(leftHanded = it)) }

        StyleLabel("Police")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            FontChoices.forEach { (id, name) ->
                val on = f.font == id
                Column(
                    Modifier.width(100.dp).clip(PillShape).background(if (on) Txt else Color.White.copy(alpha = 0.07f))
                        .bounceClick { Features.set(f.copy(font = id)) }.padding(vertical = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    val fam = remember(id) { fontFamilyOf(id) }
                    Text("Aa", color = if (on) Ink else Txt, fontSize = 26.sp, fontFamily = fam, fontWeight = FontWeight.Bold)
                    Text(name, color = if (on) Ink else Txt2, fontSize = 12.sp, fontFamily = fam, fontWeight = FontWeight.Bold)
                }
            }
        }

        StyleLabel("Widget")
        Text("Le widget de l'écran d'accueil.", color = Txt3, fontSize = 13.sp)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            listOf("studio" to "Studio", "liquide" to "Liquide", "givre" to "Givré", "noir" to "Noir", "clair" to "Clair").forEach { (id, name) ->
                val on = f.widgetStyle == id
                Column(
                    Modifier.weight(1f).clip(PillShape).background(if (on) Txt else Color.White.copy(alpha = 0.07f))
                        .bounceClick {
                            Features.set(f.copy(widgetStyle = id))
                            kotlinx.coroutines.MainScope().launch { runCatching { com.theo.remote.HushWidget().updateAll(ctx) } }
                        }.padding(vertical = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(
                        Modifier.size(width = 56.dp, height = 28.dp).clip(Rounded(8))
                            .background(
                                when (id) {
                                    "givre" -> Brush.linearGradient(listOf(Color(0xFF4A4458), Color(0xFF2E3442)))
                                    "clair" -> Brush.linearGradient(listOf(Color(0xFFF2F3F5), Color(0xFFF2F3F5)))
                                    "pochette" -> Brush.linearGradient(listOf(Color(0xFF6B3A6E), Color(0xFF243B63)))
                                    else -> Brush.linearGradient(listOf(Color(0xFF0B0C10), Color(0xFF0B0C10)))
                                },
                            ).border(1.dp, Color.White.copy(alpha = 0.2f), Rounded(8)),
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(name, color = if (on) Ink else Txt, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                }
            }
        }

        StyleLabel("Icône de l'appli")
        Text("Choisis le style et la couleur du logo. Il change sur ton écran d'accueil après quelques secondes.", color = Txt3, fontSize = 13.sp)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Rewards.ICONS.forEach { (id, alias) ->
                val key = id ?: "classique"
                val on = f.appIcon == key
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(
                        Modifier.size(64.dp).clip(PillShape)
                            .then(if (on) Modifier.border(3.dp, Ok, PillShape) else Modifier)
                            .bounceClick {
                                Features.set(f.copy(appIcon = key))
                                Rewards.applyIcon(ctx, id)
                            },
                    ) { IconPreview(alias) }
                    Spacer(Modifier.height(4.dp))
                    Text(IconNames[id] ?: alias, color = if (on) Txt else Txt2, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

/** Les réglages d'apparence de BitChord, dans le même ordre (affichés avec le look BitChord). */
@Composable
private fun ChordSettings(f: Features.Flags) {
    val c = f.chord
    fun put(n: Features.Chord) = Features.set(Features.flags.value.copy(chord = n))
    StyleLabel("Apparence BitChord")
    StyleToggle("Réduire les animations", "Le fond du lecteur ne bouge plus et la barre ne rebondit plus", c.calm) { put(c.copy(calm = it)) }
    StyleToggle("Réduire le flou dynamique", "Des couleurs unies à la place du verre", c.solid) { put(c.copy(solid = it)) }
    StyleToggle("Désactiver les effets de fusion", "Textes et icônes du lecteur en blanc pur, sans la teinte de la pochette", c.noBlend) { put(c.copy(noBlend = it)) }
    StyleToggle("Masquer les noms", "Seulement les icônes dans la barre du bas", !f.tabLabels) { Features.set(f.copy(tabLabels = !it)) }
    val can = android.os.Build.VERSION.SDK_INT >= 33
    StyleToggle("Liquid Glass", if (can) "Le verre déforme ce qui passe dessous. Demande plus au téléphone" else "Demande Android 13 ou plus récent", f.liquidGlass && can) { if (can) Features.set(f.copy(liquidGlass = it)) }
    if (f.liquidGlass && can) {
        StyleToggle("Meilleures performances du verre", "Du verre dépoli, sans la déformation", c.lightGlass) { put(c.copy(lightGlass = it)) }
        StyleToggle("Flou progressif", "Ce qui défile se floute sous l'heure", c.topBlur) { put(c.copy(topBlur = it)) }
    }
    StyleToggle("Pochette plein écran", "Dans le lecteur, elle va jusqu'aux bords au lieu d'un carré", c.fullArt) { put(c.copy(fullArt = it)) }
    if (c.fullArt) StyleToggle("Pochette 4:3", "Plus haute que carrée", c.tallArt) { put(c.copy(tallArt = it)) }
    StyleToggle("Grande pochette des playlists", "En haut de la page, d'un bord à l'autre", c.pageArt) { put(c.copy(pageArt = it)) }
    StyleToggle("Durée totale", "À droite de la barre du son, au lieu du temps restant", f.showTotalTime) { Features.set(f.copy(showTotalTime = it)) }
    StyleToggle("Pochettes animées", "Quand l'album en a une", c.movingArt) { put(c.copy(movingArt = it)) }
    StyleToggle("Masquer l'aperçu des paroles", "Enlève la ligne au-dessus de la barre du son", !c.lyricLine) { put(c.copy(lyricLine = !it)) }
    StyleToggle("Flouter les paroles", "Seule la ligne chantée reste nette", c.lyricsBlur) { put(c.copy(lyricsBlur = it)) }
}

/** Rangée de choix (un seul actif). */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun <T> StyleChips(items: List<Pair<T, String>>, current: T, onPick: (T) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        items.forEach { (v, l) ->
            val on = v == current
            Box(
                Modifier.clip(PillShape).background(if (on) Txt else Color.White.copy(alpha = 0.07f))
                    .bounceClick { onPick(v) }.padding(horizontal = 14.dp, vertical = 10.dp),
            ) { Text(l, color = if (on) Ink else Txt, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1) }
        }
    }
}

/** Interrupteur simple, comme dans les Réglages. */
@Composable
private fun StyleToggle(title: String, sub: String, on: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(Rounded(16)).background(Color.White.copy(alpha = 0.05f))
            .bounceClick(pressedScale = 0.98f) { onChange(!on) }.padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, color = Txt, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            Text(sub, color = Txt2, fontSize = 12.sp)
        }
        Spacer(Modifier.width(10.dp))
        Box(
            Modifier.size(width = 46.dp, height = 28.dp).clip(RoundPill).background(if (on) Ok else Color.White.copy(alpha = 0.14f)).padding(3.dp),
            contentAlignment = if (on) Alignment.CenterEnd else Alignment.CenterStart,
        ) { Box(Modifier.size(22.dp).clip(RoundPill).background(if (on) Ink else Txt2)) }
    }
}

/** Barre arc-en-ciel : touche ou glisse pour choisir ta couleur. */
@Composable
private fun HueBar(hue: Int?, onHue: (Int) -> Unit) {
    val colors = remember { (0..6).map { Color(android.graphics.Color.HSVToColor(floatArrayOf(it * 60f, 0.55f, 1f))) } }
    var w by remember { mutableIntStateOf(1) }
    fun pick(x: Float) = onHue(((x / w).coerceIn(0f, 1f) * 359).toInt())
    Box(
        Modifier.fillMaxWidth().height(40.dp).clip(RoundPill).background(Brush.horizontalGradient(colors))
            .then(if (hue != null) Modifier.border(2.dp, Color.White, RoundPill) else Modifier)
            .onSizeChanged { w = it.width.coerceAtLeast(1) }
            .pointerInput(Unit) { detectTapGestures { pick(it.x) } }
            .pointerInput(Unit) { detectHorizontalDragGestures { change, _ -> change.consume(); pick(change.position.x) } },
    ) {
        if (hue != null) {
            val frac = hue / 359f
            Box(Modifier.fillMaxSize().padding(horizontal = 6.dp), contentAlignment = Alignment.CenterStart) {
                androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxSize()) {
                    Box(
                        Modifier.padding(start = (maxWidth - 28.dp) * frac).size(28.dp).clip(RoundPill)
                            .background(Color(Accent.fromHue(hue))).border(3.dp, Color.White, RoundPill)
                            .align(Alignment.CenterStart),
                    )
                }
            }
        }
    }
}

@Composable
private fun StyleLabel(t: String) {
    Spacer(Modifier.height(4.dp))
    Text(t, color = Txt, fontSize = 20.sp, fontWeight = Wt.Black)
}

@Composable
private fun LookSwatch(id: String) {
    val base = Modifier.size(54.dp).clip(PillShape)
    when (id) {
        "net" -> Box(base.background(Color(0xFF1C1C1C)), contentAlignment = Alignment.Center) {
            Box(Modifier.size(width = 30.dp, height = 12.dp).clip(PillShape).background(Color(0xFF3A3A3A)))
        }
        "noir" -> Box(base.background(Color.Black).border(1.dp, Color.White.copy(alpha = 0.18f), PillShape), contentAlignment = Alignment.Center) {
            Box(Modifier.size(width = 30.dp, height = 12.dp).clip(PillShape).background(Color.White.copy(alpha = 0.18f)))
        }
        "bitchord" -> Box(base.background(Brush.verticalGradient(listOf(Color(0xFFD9591C), Color(0xFF2A0D08)))), contentAlignment = Alignment.BottomCenter) {
            Box(Modifier.padding(bottom = 10.dp).size(width = 38.dp, height = 12.dp).clip(RoundPill).background(Color.White.copy(alpha = 0.40f)))
        }
        "neon" -> Box(base.background(Color.Black).border(1.5.dp, Ok, PillShape), contentAlignment = Alignment.Center) {
            Box(Modifier.size(width = 30.dp, height = 12.dp).clip(PillShape).border(1.5.dp, Ok, PillShape))
        }
        else -> Box(base.background(Brush.linearGradient(listOf(Color(0xFF3B4A7A), Color(0xFF6B3A6E)))), contentAlignment = Alignment.Center) {
            Box(Modifier.size(width = 30.dp, height = 12.dp).clip(PillShape).background(Color.White.copy(alpha = 0.35f)))
        }
    }
}

/** Aperçu d'une icône du lanceur : son fond et son dessin, comme sur l'écran d'accueil. */
@Composable
private fun IconPreview(alias: String) {
    val ctx = LocalContext.current
    val suffix = alias.removePrefix("Launcher").lowercase()
    val bmp = remember(alias) {
        runCatching {
            val res = ctx.resources
            fun id(n: String) = res.getIdentifier(n, "drawable", ctx.packageName)
            val bgId = if (suffix == "onde") id("ic_launcher_bg") else id("ic_launcher_bg_$suffix")
            val fgId = if (suffix == "onde") id("ic_launcher_fg") else id("ic_launcher_fg_$suffix")
            val size = 160
            val out = android.graphics.Bitmap.createBitmap(size, size, android.graphics.Bitmap.Config.ARGB_8888)
            val c = android.graphics.Canvas(out)
            // une icône adaptative déborde de 18 % de chaque côté : on montre la partie visible
            val pad = (size * 0.18f).toInt()
            listOf(bgId, fgId).filter { it != 0 }.forEach { rid ->
                androidx.core.content.ContextCompat.getDrawable(ctx, rid)?.let { d ->
                    d.setBounds(-pad, -pad, size + pad, size + pad)
                    d.draw(c)
                }
            }
            out.asImageBitmap()
        }.getOrNull()
    }
    if (bmp != null) Image(bmp, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
    else Box(Modifier.fillMaxSize().background(Color.White.copy(alpha = 0.08f)))
}

/** La carte « Personnaliser » en haut des Réglages. */
@Composable
fun StyleCard() {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 64.dp).clip(PillShape).glass(PillShape, fill = 0.08f)
            .bounceClick(pressedScale = 0.98f) { Panels.show(Panels.Kind.Style) }.padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(28.dp).clip(PillShape).background(Brush.linearGradient(listOf(Ok, Color(0xFF60A5FA)))))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text("Personnaliser", color = Txt, fontSize = 16.sp, fontWeight = Wt.Black)
            Text("Look, couleur, police, icône", color = Txt2, fontSize = 13.sp, lineHeight = 17.sp, maxLines = 2)
        }
    }
}

/** Inter, fournie avec l'appli (licence libre OFL). */
val InterFamily = FontFamily(
    androidx.compose.ui.text.font.Font(com.theo.remote.R.font.inter_regular, androidx.compose.ui.text.font.FontWeight.Normal),
    androidx.compose.ui.text.font.Font(com.theo.remote.R.font.inter_medium, androidx.compose.ui.text.font.FontWeight.Medium),
    androidx.compose.ui.text.font.Font(com.theo.remote.R.font.inter_semibold, androidx.compose.ui.text.font.FontWeight.SemiBold),
    androidx.compose.ui.text.font.Font(com.theo.remote.R.font.inter_bold, androidx.compose.ui.text.font.FontWeight.Bold),
    androidx.compose.ui.text.font.Font(com.theo.remote.R.font.inter_extrabold, androidx.compose.ui.text.font.FontWeight.ExtraBold),
    androidx.compose.ui.text.font.Font(com.theo.remote.R.font.inter_extrabold, androidx.compose.ui.text.font.FontWeight.Black),
)
