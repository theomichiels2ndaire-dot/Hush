package com.theo.remote.ui

import com.theo.remote.SpotifyAuth

import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.background
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.alpha
import androidx.compose.foundation.horizontalScroll
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.theo.remote.Backup
import com.theo.remote.Features
import com.theo.remote.Player
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Position de chaque thème dans la page des Réglages (pour y sauter depuis la recherche). */
val LocalSettingsAnchors = androidx.compose.runtime.staticCompositionLocalOf<MutableMap<String, Int>?> { null }

/** Titre d'un thème dans les Réglages. */
@Composable
fun SettingsHeader(title: String) {
    val anchors = LocalSettingsAnchors.current
    val refonte = Features.flags.collectAsState().value.refonte
    Text(
        // refonte : petit intitulé de section en capitales grises, comme une liste groupée
        if (refonte) title.uppercase() else title,
        color = if (refonte) R6.Txt3 else Txt, fontSize = if (refonte) 13.sp else 17.sp,
        fontWeight = if (refonte) FontWeight.SemiBold else Wt.ExtraBold, letterSpacing = if (refonte) 0.5.sp else androidx.compose.ui.unit.TextUnit.Unspecified,
        modifier = Modifier.padding(top = Space.m, start = if (refonte) 16.dp else 4.dp)
            .then(if (anchors != null) Modifier.onGloballyPositioned { anchors[title] = it.positionInParent().y.toInt() } else Modifier),
    )
}

/** Réglages allégés : les options secondaires d'une carte, repliées sous « N options de plus ». */
private class CardFold {
    val shown = mutableStateOf(false)
    val hidden = androidx.compose.runtime.mutableStateMapOf<String, Unit>()
}
private val LocalCardFold = androidx.compose.runtime.compositionLocalOf<CardFold?> { null }

/** Les réglages toujours visibles (le reste est replié tant que tu n'y as jamais touché). */
private val ESSENTIAL = setOf(
    "Style Pochette", "Mode économie", "Noir pur (AMOLED)", "Couleur adaptative", "Retour haptique",
    "Reprendre où j'en étais", "Ouvrir Spotify avec Hush", "Fichiers locaux", "Aléatoire malin",
    "Enchaînement sans blanc", "Corriger les mauvaises versions", "Reprise exacte des playlists",
    "Carte d'identité musicale", "Wrapped de l'année", "Mode invité",
    "Paroles traduites", "Recherche vocale",
    "Notification enrichie", "Masquer le lecteur Spotify", "Message au futur toi", "Mes notes", "Tes notes partout", "Sons à noter", "Mode découverte", "Pochettes de playlists perso", "Écoute sans distraction", "Panneau latéral", "Widget playlists", "Raccourcis sur l'icône", "Où est ce son ?", "Profils par appareil", "Widget carré",
    "Sauvegarde auto", "Suivre des artistes",
)

@Composable
private fun SettingsCard(content: @Composable () -> Unit) {
    val flat = Features.flags.collectAsState().value.flatStyle
    val fold = remember { CardFold() }
    Column(
        // style Pochette : une simple liste sur le fond, séparée par des traits fins
        if (flat) Modifier.fillMaxWidth().padding(horizontal = 4.dp)
        else Modifier.fillMaxWidth().glass(Rounded(22), fill = 0.07f, edge = 0.12f).padding(Space.m),
        verticalArrangement = Arrangement.spacedBy(if (flat) 10.dp else Space.m),
    ) {
        androidx.compose.runtime.CompositionLocalProvider(LocalCardFold provides fold) { content() }
        val n = fold.hidden.size
        if (n > 0 || fold.shown.value) {
            Text(
                if (fold.shown.value) "Moins d'options" else "$n option${if (n > 1) "s" else ""} de plus",
                color = Txt2, fontSize = 15.sp, fontWeight = FontWeight.Bold,
                modifier = Modifier.clip(RoundedCornerShape(8.dp)).bounceClick { fold.shown.value = !fold.shown.value }.padding(vertical = 4.dp),
            )
        }
    }
}

/** Version fiable : en haut des Réglages, juste ce que tu utilises tous les jours (jamais replié). */
@Composable
fun EssentialCard() {
    val f by Features.flags.collectAsState()
    Column(
        Modifier.fillMaxWidth().glass(Rounded(22), fill = 0.07f, edge = 0.12f).padding(Space.m),
        verticalArrangement = Arrangement.spacedBy(Space.m),
    ) {
        Column {
            Text("L'essentiel", color = Txt, fontSize = 17.sp, fontWeight = FontWeight.Bold)
            Text("Ce que tu utilises tous les jours. Tout le reste est plus bas, rangé par thème.", color = Txt2, fontSize = 13.sp, lineHeight = 18.sp)
        }
        OptionRow("Booster de basses", "Bouton dans le lecteur : touche pour monter d'un cran, maintiens et glisse pour choisir le niveau", f.bass) { Features.set(f.copy(bass = it)) }
        OptionRow("Mes notes", "Note tes sons et tes albums sur 5 étoiles", f.ratings) { Features.set(f.copy(ratings = it)) }
        OptionRow("Tes notes partout", "Tes étoiles à côté des sons dans les playlists, albums, recherche et file", f.ratingsEverywhere) { Features.set(f.copy(ratingsEverywhere = it)) }
        OptionRow("Paroles dans le lecteur", "Le bouton paroles les affiche à la place de la pochette, sans ouvrir une autre page", f.inlineLyrics) { Features.set(f.copy(inlineLyrics = it)) }
        OptionRow("Paroles traduites", "Bouton traduire dans l'écran des paroles", f.translate) { Features.set(f.copy(translate = it)) }
        OptionRow("Dossiers de playlists", "Dans la Biblio : maintiens une playlist pour la ranger (Voiture…)", f.folders) { Features.set(f.copy(folders = it)) }
        OptionRow("Résultats pendant que tu tapes", "Plus besoin de valider : la recherche se lance toute seule", f.liveSearch) { Features.set(f.copy(liveSearch = it)) }
        OptionRow("Profils par appareil", "Ta voiture ou ton casque se connecte : volume, basses, égaliseur et mode voiture réglés pour lui (voir Appareils, en bas)", f.deviceProfiles) { Features.set(f.copy(deviceProfiles = it)) }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Mode voiture", color = Txt, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                Text("Gros boutons et paroles pour la route", color = Txt2, fontSize = 13.sp, lineHeight = 17.sp)
            }
            Spacer(Modifier.width(Space.s))
            PillButton("Ouvrir") { Panels.closeAll(); CarMode.open() }
        }
    }
}

/** Un bloc de réglages, jamais replié. */
@Composable
private fun PlainCard(content: @Composable () -> Unit) {
    Column(
        Modifier.fillMaxWidth().glass(Rounded(22), fill = 0.07f, edge = 0.12f).padding(Space.m),
        verticalArrangement = Arrangement.spacedBy(Space.m),
    ) { content() }
}







/** Version installée + bouton pour chercher une mise à jour. */
@Composable
fun UpdateCard() {
    val scope = rememberCoroutineScope()
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val update by com.theo.remote.Updater.available.collectAsState()
    val dl by com.theo.remote.Updater.progress.collectAsState()
    SettingsCard {
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Hush ${com.theo.remote.BuildConfig.VERSION_NAME}", color = Txt, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                Text(
                    when {
                        dl != null -> "Téléchargement… ${((dl ?: 0f) * 100).toInt()} %"
                        update != null -> "${update?.name} est dispo"
                        else -> "Chercher une nouvelle version"
                    },
                    color = Txt2, fontSize = 13.sp, lineHeight = 17.sp,
                )
            }
            Spacer(Modifier.width(10.dp))
            PillButton(if (update != null) "Installer" else "Vérifier") {
                val u = update
                scope.launch { if (u != null) com.theo.remote.Updater.install(ctx, u) else com.theo.remote.Updater.check(force = true) }
            }
        }
    }
}









private val SECTIONS = mapOf(
    "tools" to "Outils (Shazam, trajet, réveil…)",
    "chartsAgo" to "N°1 en France il y a 5 ans",
    "skips" to "Sons souvent passés",
    "resume" to "Reprendre où j'en étais",
    "now" to "En ce moment",
    "foryou" to "Pour toi (grandes cartes)",
    "mix" to "Mix du jour",
    "gem" to "Son caché du jour",
    "yearAgo" to "Il y a un an",
    "shortcuts" to "Raccourcis",
    "mood" to "Ton humeur",
    "weekly" to "Tes sons de la semaine",
    "moment" to "Pour ce moment de la journée",
    "releases" to "Nouveautés de tes artistes",
    "upcoming" to "Bientôt chez tes artistes (sorties à venir)",
    "growing" to "Ta playlist qui grandit",
    "playlists" to "Tes playlists",
    "forgotten" to "Ressortis du placard",
    "recents" to "Écoutés récemment",
)

/** Ce qui apparaît sur l'accueil, et dans quel ordre. */
@Composable
fun HomeSectionsCard() {
    val f by Features.flags.collectAsState()
    SettingsCard {
        Text("Sections de l'accueil", color = Txt, fontSize = 17.sp, fontWeight = Wt.ExtraBold)
        Text("Les flèches changent l'ordre, l'interrupteur affiche ou masque.", color = Txt3, fontSize = 12.sp)
        val order = f.homeOrder
        order.forEachIndexed { i, id ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(SECTIONS[id] ?: id, color = if (id in f.hidden) Txt3 else Txt, fontSize = 13.sp, modifier = Modifier.weight(1f))
                ArrowBtn("↑", i > 0) { Features.set(f.copy(homeOrder = order.toMutableList().apply { add(i - 1, removeAt(i)) })) }
                ArrowBtn("↓", i < order.size - 1) { Features.set(f.copy(homeOrder = order.toMutableList().apply { add(i + 1, removeAt(i)) })) }
                Spacer(Modifier.width(6.dp))
                GlassSwitch(id !in f.hidden) { on -> Features.set(f.copy(hidden = if (on) f.hidden - id else f.hidden + id)) }
            }
        }
        Text(
            "Remettre l'ordre d'origine", color = Txt2, fontSize = 13.sp, fontWeight = FontWeight.Bold,
            modifier = Modifier.clip(RoundedCornerShape(8.dp)).bounceClick(pressedScale = 0.95f) { Features.set(f.copy(homeOrder = Features.HOME_DEFAULT)) }.padding(vertical = 4.dp),
        )
    }
}

@Composable
private fun ArrowBtn(label: String, enabled: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.size(38.dp).clip(PillShape).bounceClick(enabled = enabled, pressedScale = 0.85f, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Text(label, color = if (enabled) Txt else Txt3.copy(alpha = 0.4f), fontSize = 17.sp, fontWeight = Wt.ExtraBold) }
}



/** Sons masqués (« Pas pour moi »). */
@Composable
fun BlockedCard() {
    val items by com.theo.remote.Blocked.items.collectAsState()
    SettingsCard {
        Text("Sons masqués", color = Txt, fontSize = 17.sp, fontWeight = Wt.ExtraBold)
        if (items.isEmpty()) {
            Text("Appui long sur un son → Pas pour moi : il n'apparaîtra plus dans le Mix du jour, les humeurs, le blind test ni l'accueil.", color = Txt2, fontSize = 13.sp, lineHeight = 18.sp)
        }
        items.forEach { b ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(b.title, color = Txt, fontSize = 15.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                    Text(b.artist, color = Txt2, fontSize = 12.sp, maxLines = 1)
                }
                Text(
                    "Remettre", color = Txt, fontSize = 13.sp, fontWeight = FontWeight.Bold,
                    modifier = Modifier.clip(RoundedCornerShape(8.dp)).bounceClick(pressedScale = 0.95f) { com.theo.remote.Blocked.unblock(b.key) }.padding(6.dp),
                )
            }
        }
    }
}

@Composable
private fun OptionRow(title: String, sub: String, on: Boolean, onChange: (Boolean) -> Unit) {
    val flat = Features.flags.collectAsState().value.let { it.flatStyle || it.refonte }
    val refonteRow = Features.flags.collectAsState().value.refonte
    val fold = LocalCardFold.current
    val showAll by SettingsFold.showAll.collectAsState()
    val secondary = fold != null && !showAll && title !in ESSENTIAL && !SettingsFold.used(title)
    if (secondary && !fold!!.shown.value) {
        // replié : on le compte juste pour « N options de plus »
        LaunchedEffect(title) { fold.hidden[title] = Unit }
        return
    }
    if (fold != null && !secondary) LaunchedEffect(title) { fold.hidden.remove(title) }
    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(title, color = Txt, fontSize = if (refonteRow) 16.sp else 15.sp, fontWeight = if (refonteRow) FontWeight.Medium else FontWeight.Bold)
                // refonte : seulement les explications courtes, pas de pavé sous chaque option
                if (!refonteRow || sub.length <= 48) Text(sub, color = if (refonteRow) R6.Txt2 else Txt2, fontSize = 13.sp, lineHeight = 17.sp)
            }
            Spacer(Modifier.width(Space.s))
            GlassSwitch(on) { v -> SettingsFold.bump(title); onChange(v) }
        }
        if (flat) Box(Modifier.padding(top = 10.dp).fillMaxWidth().height(1.dp).background(Color.White.copy(alpha = 0.08f)))
    }
}

/** Exporter / importer une sauvegarde. */
@Composable
fun BackupCard() {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var confirmImport by remember { mutableStateOf(false) }

    val exporter = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) scope.launch {
            runCatching { Backup.export(ctx, uri) }
                .onSuccess { Player.showToast("Sauvegarde enregistrée") }
                .onFailure { Player.showToast(it.message ?: "Échec de la sauvegarde") }
        }
    }
    val importer = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            runCatching { Backup.import(ctx, uri) }.onFailure { Player.showToast(it.message ?: "Restauration impossible") }
        }
    }

    val shape = Rounded(22)
    Column(Modifier.fillMaxWidth().glass(shape, fill = 0.07f, edge = 0.12f).padding(Space.m), verticalArrangement = Arrangement.spacedBy(Space.s)) {
        Text("Sauvegarde", color = Txt, fontSize = 17.sp, fontWeight = Wt.ExtraBold)
        Text(
            "Tout Hush : historique, stats Last.fm, réglages, notes, paroles favorites, artistes suivis, défis, playlists intelligentes, réglages du son, pochettes… Ta connexion Spotify n'est pas incluse : tu te reconnectes après une restauration.",
            color = Txt2, fontSize = 13.sp, lineHeight = 18.sp,
        )
        val summary = remember { Backup.summary(ctx) }
        Text("Contenu : $summary", color = Txt3, fontSize = 12.sp, lineHeight = 16.sp)
        val f by Features.flags.collectAsState()
        OptionRow("Sauvegarde auto", "Chaque jour dans Téléchargements/Hush", f.autoBackup) { Features.set(f.copy(autoBackup = it)) }
        Row(horizontalArrangement = Arrangement.spacedBy(Space.s)) {
            PillButton("Exporter") {
                val day = SimpleDateFormat("yyyy-MM-dd", Locale.FRANCE).format(Date())
                exporter.launch("Hush-sauvegarde-$day.json")
            }
            PillButton(if (confirmImport) "Sûr ? Tout sera remplacé" else "Importer", filled = false) {
                if (confirmImport) { confirmImport = false; importer.launch(arrayOf("application/json", "application/octet-stream", "text/plain")) }
                else confirmImport = true
            }
        }
    }
}



// ---------------------------------------------------------------- recherche dans les Réglages

/** Index de recherche des Réglages : options à interrupteur + raccourcis vers un thème. */
object SettingsIndex {
    sealed class Item(val title: String, val sub: String, val section: String, val keywords: String)
    class Flag(title: String, sub: String, section: String, val get: (Features.Flags) -> Boolean, val set: (Features.Flags, Boolean) -> Features.Flags, val after: ((android.content.Context, Boolean) -> Unit)? = null) : Item(title, sub, section, "")
    class Link(title: String, sub: String, section: String, keywords: String) : Item(title, sub, section, keywords)

    val items: List<Item> = SettingsCatalog.themes.flatMap { t -> t.opts.map { Flag(it.title, it.sub, t.title, it.get, it.set, it.after) } } +
        SettingsCatalog.style.map { Flag(it.title, it.sub, "Style", it.get, it.set) } + listOf(
        Link("Clé setlist.fm", "Pour les setlists des concerts", "Tes goûts", "setlist concert"),
        Link("Taille du texte", "Petit, normal, grand, très grand", "Style", "police lisibilite"),
        Link("Clé Ticketmaster", "Pour les concerts de tes artistes", "Tes goûts", "concerts billets"),
        Link("Couleur d'accent", "Vert, lilas, bleu, rose, orange ou couleur de la pochette", "Style", "couleur theme lilas violet"),
        Link("Sections de l'accueil", "Afficher, masquer et réordonner les sections", "Accueil", "accueil ordre masquer"),
        Link("Objectif d'écoute", "Minutes de musique visées par jour", "Stats", "objectif minutes"),
        Link("Transitions", "Fondu entre les sons, DJ auto, début et fin des sons", "Lecture", "fondu crossfade dj"),
        Link("Reprise auto", "Relance la musique quand le casque ou la voiture se connecte", "Lecture", "bluetooth casque voiture"),
        Link("Gestes", "Secouer, retourner le téléphone…", "Lecture", "secouer retourner gestes"),
        Link("Heure du rappel", "Choisir l'heure du rappel d'écoute du soir", "Widgets et notifications", "rappel heure"),
        Link("Sons masqués", "Les sons Pas pour moi", "Tes goûts", "bloquer pas pour moi masquer"),
        Link("Exporter / importer", "Sauvegarder ou restaurer tout Hush", "Avancé", "sauvegarde backup restaurer"),
        Link("Appareils", "Casques et voitures reconnus", "Appareils", "bluetooth casque voiture"),
        Link("Diagnostic", "Vérifier que tout marche", "Avancé", "probleme bug permissions test"),
        Link("Journal des plantages", "Les dernières erreurs de Hush", "Avancé", "crash bug erreur plantage"),
    )

    fun norm(x: String): String = java.text.Normalizer.normalize(x.lowercase(), java.text.Normalizer.Form.NFD)
        .replace(Regex("\\p{M}+"), "").replace('’', '\'')

    fun search(q: String): List<Item> {
        val words = norm(q).split(' ').filter { it.isNotBlank() }
        if (words.isEmpty()) return emptyList()
        return items.filter { i -> val hay = norm(i.title + " " + i.sub + " " + i.section + " " + i.keywords); words.all { hay.contains(it) } }
    }
}

/** Résultats de recherche : les interrupteurs directement, les autres réglages ouvrent leur thème. */
@Composable
fun SettingsSearchResults(query: String, onOpenSection: (String) -> Unit) {
    val f by Features.flags.collectAsState()
    val ctx = LocalContext.current
    val results = remember(query) { SettingsIndex.search(query) }
    if (results.isEmpty()) {
        Text("Aucun réglage pour $query.", color = Txt2, fontSize = 13.sp)
        return
    }
    SettingsCard {
        results.forEach { item ->
            when (item) {
                is SettingsIndex.Flag -> Column {
                    OptionRow(item.title, item.sub, item.get(f)) { if (item.title == "Mode simple") Features.setSimple(it) else Features.set(item.set(f, it)); item.after?.invoke(ctx, it) }
                    Text(item.section, color = Txt3, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
                is SettingsIndex.Link -> Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).bounceClick(pressedScale = 0.97f) { onOpenSection(item.section) },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(item.title, color = Txt, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                        Text(item.sub, color = Txt2, fontSize = 13.sp, lineHeight = 17.sp)
                        Text(item.section, color = Txt3, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                    Text("Ouvrir ›", color = Txt, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

/** Champ de recherche des Réglages. */
@Composable
fun SettingsSearchField(query: String, onChange: (String) -> Unit) {
    val shape = Rounded(16)
    Row(
        Modifier.fillMaxWidth().glass(shape, fill = 0.09f, edge = 0.16f).padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        androidx.compose.material3.Icon(HI.Search, contentDescription = null, tint = Txt2, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(10.dp))
        Box(Modifier.weight(1f)) {
            if (query.isEmpty()) Text("Chercher un réglage", color = Txt3, fontSize = 15.sp)
            androidx.compose.foundation.text.BasicTextField(
                value = query, onValueChange = { onChange(it.take(40)) }, singleLine = true,
                textStyle = androidx.compose.ui.text.TextStyle(color = Txt, fontSize = 15.sp),
                cursorBrush = androidx.compose.ui.graphics.SolidColor(Txt),
                modifier = Modifier.fillMaxWidth(),
            )
        }
        if (query.isNotEmpty()) {
            androidx.compose.material3.Icon(
                HI.Close, contentDescription = "Effacer", tint = Txt2,
                modifier = Modifier.size(20.dp).clip(PillShape).bounceClick(pressedScale = 0.85f) { onChange("") },
            )
        }
    }
}

// ---------------------------------------------------------------- Hush 7 : un thème = une section

/** Le compte Spotify : se connecter ou se déconnecter. */
@Composable
fun AccountRow() {
    val logged by SpotifyAuth.loggedIn.collectAsState()
    val ctx = LocalContext.current
    PlainCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Compte Spotify", color = Txt, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                Text(if (logged) "Connecté" else "Pas connecté", color = Txt2, fontSize = 13.sp)
            }
            PillButton(if (logged) "Se déconnecter" else "Se connecter", filled = false) {
                if (SpotifyAuth.loggedIn.value) { SpotifyAuth.logout(); PlaylistStore.clear() } else SpotifyAuth.login(ctx)
            }
        }
    }
}

/** Toutes les options d'un thème, plus ses réglages qui ne sont pas des interrupteurs. */
@Composable
fun ThemeOptions(theme: SettingsCatalog.Theme) {
    val f by Features.flags.collectAsState()
    val ctx = LocalContext.current
    PlainCard {
        if (theme.desc.isNotEmpty()) Text(theme.desc, color = Txt3, fontSize = 12.sp, lineHeight = 16.sp)
        theme.opts.forEach { o ->
            OptionRow(o.title, o.sub, o.get(f)) { v ->
                if (o.title == "Mode simple") Features.setSimple(v) else Features.set(o.set(Features.flags.value, v))
                o.after?.invoke(ctx, v)
            }
            // réglages qui dépendent d'une option : juste en dessous
            when {
                o.title == "Thèmes de saison" && f.seasonal -> SeasonChips()
                o.title == "Rappel d'écoute" && f.reminder -> ReminderHours()
                o.title == "DJ qui parle" && f.djVoice -> DjVoiceSettings()
            }
        }
        if (theme.title == "Stats") GoalChips()
    }
}

@Composable
private fun Chips(items: List<Pair<String, Boolean>>, onPick: (Int) -> Unit) {
    Row(Modifier.horizontalScroll(androidx.compose.foundation.rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items.forEachIndexed { i, (l, on) ->
            Box(
                Modifier.clip(PillShape)
                    .then(if (on) Modifier.background(Txt) else Modifier.glass(PillShape, fill = 0.08f, edge = 0.14f))
                    .bounceClick { onPick(i) }
                    .padding(horizontal = 14.dp, vertical = 8.dp),
            ) { Text(l, color = if (on) Ink else Txt, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1) }
        }
    }
}

@Composable
private fun SeasonChips() {
    val f by Features.flags.collectAsState()
    val list = listOf("auto" to "Auto", "halloween" to "Halloween", "noel" to "Noël", "ete" to "Été")
    Chips(list.map { it.second to (f.season == it.first) }) { Features.set(Features.flags.value.copy(season = list[it].first)) }
}

@Composable
private fun ReminderHours() {
    val f by Features.flags.collectAsState()
    val hours = listOf(19, 20, 21, 22, 23)
    Chips(hours.map { "${it}h" to (f.reminderHour == it) }) { Features.set(Features.flags.value.copy(reminderHour = hours[it])) }
}

@Composable
private fun GoalChips() {
    val f by Features.flags.collectAsState()
    val goals = listOf(0 to "Aucun", 30 to "30 min", 60 to "1 h", 90 to "1 h 30", 120 to "2 h")
    Text("Objectif d'écoute par jour", color = Txt, fontSize = 15.sp, fontWeight = FontWeight.Bold)
    Chips(goals.map { it.second to (f.goalMin == it.first) }) { Features.set(Features.flags.value.copy(goalMin = goals[it].first)) }
}

/** Les artistes que tu suis, avec « Ne plus suivre ». */
@Composable
fun FollowedList() {
    val f by Features.flags.collectAsState()
    val artists by com.theo.remote.Follow.artists.collectAsState()
    val ctx = LocalContext.current
    if (!f.follow) return
    PlainCard {
        Text("Artistes suivis", color = Txt, fontSize = 15.sp, fontWeight = FontWeight.Bold)
        if (artists.isEmpty()) Text("Tu ne suis encore personne : bouton Suivre sur la page d'un artiste.", color = Txt2, fontSize = 13.sp)
        artists.forEach { a ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(a, color = Txt, fontSize = 15.sp, fontWeight = FontWeight.Bold, maxLines = 1, modifier = Modifier.weight(1f))
                Text(
                    "Ne plus suivre", color = Txt, fontSize = 13.sp, fontWeight = FontWeight.Bold,
                    modifier = Modifier.clip(RoundedCornerShape(8.dp)).bounceClick(pressedScale = 0.95f) { com.theo.remote.Follow.toggle(ctx, a) }.padding(6.dp),
                )
            }
        }
    }
}

/** Le DJ qui parle : tous les combien de sons, et un exemple à écouter. */
@Composable
private fun DjVoiceSettings() {
    val f by Features.flags.collectAsState()
    val ctx = LocalContext.current
    val every = listOf(1 to "Chaque son", 3 to "Tous les 3", 5 to "Tous les 5")
    Chips(every.map { it.second to (f.djVoiceEvery == it.first) }) { Features.set(Features.flags.value.copy(djVoiceEvery = every[it].first)) }
    // la voix : les plus naturelles d'abord (voix neuronales de Google), touche pour l'entendre
    var ready by remember { mutableStateOf(com.theo.remote.DjVoice.isReady) }
    LaunchedEffect(Unit) { com.theo.remote.DjVoice.warm(ctx); kotlinx.coroutines.delay(1500); ready = com.theo.remote.DjVoice.isReady }
    val voices = remember(ready) { if (ready) com.theo.remote.DjVoice.voices().take(8) else emptyList() }
    if (voices.isNotEmpty()) {
        Text("Voix", color = Txt, fontSize = 15.sp, fontWeight = FontWeight.Bold)
        val current = f.djVoiceName.ifEmpty { voices.first().name }
        Chips(voices.mapIndexed { i, v -> ("Voix ${'A' + i}" + if (v.isNetworkConnectionRequired) " · naturelle" else "") to (v.name == current) }) {
            com.theo.remote.DjVoice.pick(ctx, voices[it].name)
        }
        Text("Les voix « naturelles » sont les plus humaines, il faut internet. Sans réseau, Hush prend une voix du téléphone.", color = Txt3, fontSize = 12.sp, lineHeight = 16.sp)
    }
    Text(
        "Écouter un exemple", color = Ok, fontSize = 14.sp, fontWeight = FontWeight.Bold,
        modifier = Modifier.clip(RoundedCornerShape(8.dp)).bounceClick(pressedScale = 0.95f) { com.theo.remote.DjVoice.preview(ctx) }.padding(vertical = 6.dp),
    )
}
