package com.theo.remote.ui

import com.theo.remote.playTitle

import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Person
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
import androidx.compose.foundation.border
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.theo.remote.History
import com.theo.remote.MusicApi
import com.theo.remote.Player
import com.theo.remote.SpotifyAuth

// ---------------------------------------------------------------- refonte 6.0 : briques communes

/** Couleurs de la refonte (fond uni très sombre, surfaces grises, textes secondaires lisibles). */
object R6 {
    val Bg: Color get() = if (studioOn) Color.Black else Color(0xFF0A0A0C)
    val Surface: Color get() = if (studioOn) Color(0xFF1C1C1E) else Color(0xFF17171B)
    val Field: Color get() = if (studioOn) Color(0xFF1C1C1E) else Color(0xFF1C1C21)
    val Txt2: Color get() = if (studioOn) Color(0xFF9A9AA1) else Color(0xFFA1A1AA)
    val Txt3: Color get() = if (studioOn) Color(0xFF8E8E93) else Color(0xFF8E8E96)
}

/** Couleurs de fond au choix (toujours très sombres, pour que le texte reste lisible). */
object BgColors {
    val presets = listOf(
        "noir" to ("Noir" to 0xFF0A0A0CL),
        "pur" to ("Noir pur" to 0xFF000000L),
        "ardoise" to ("Ardoise" to 0xFF12151CL),
        "nuit" to ("Bleu nuit" to 0xFF0E1226L),
        "prune" to ("Prune" to 0xFF1A1020L),
        "foret" to ("Forêt" to 0xFF0D1A14L),
        "bordeaux" to ("Bordeaux" to 0xFF1E0E12L),
        "sable" to ("Sable" to 0xFF1C1810L),
    )

    /** Teinte libre : la couleur choisie au curseur, gardée très sombre. */
    fun fromHue(h: Int): Color = Color(android.graphics.Color.HSVToColor(floatArrayOf(h.toFloat(), 0.5f, 0.15f)))

    fun of(id: String): Color {
        if (id.startsWith("hue:")) return fromHue(id.removePrefix("hue:").toIntOrNull() ?: 230)
        return Color(presets.firstOrNull { it.first == id }?.second?.second ?: 0xFF0A0A0CL)
    }
}

/** Titre trop long : il défile doucement au lieu d'être coupé (refonte). */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
fun Modifier.marqueeIf(on: Boolean): Modifier =
    if (on) this.basicMarquee(iterations = Int.MAX_VALUE, initialDelayMillis = 1800) else this

/** Grand titre d'écran (Accueil, Recherche, Bibliothèque…), avec un bouton à droite si besoin. */
@Composable
fun LargeTitle(text: String, modifier: Modifier = Modifier, trailing: (@Composable () -> Unit)? = null) {
    Row(modifier.fillMaxWidth().padding(horizontal = Space.gutter), verticalAlignment = Alignment.CenterVertically) {
        Text(
            text, color = Txt, fontSize = 34.sp, lineHeight = 40.sp, fontWeight = Wt.ExtraBold, letterSpacing = (-0.7).sp,
            maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f),
        )
        trailing?.invoke()
    }
}

/** Titre de section, avec un lien à droite (« Tout voir »). */
@Composable
fun SectionHeader(title: String, action: String? = null, onAction: (() -> Unit)? = null) {
    Row(Modifier.fillMaxWidth().padding(horizontal = Space.gutter), verticalAlignment = Alignment.CenterVertically) {
        Text(title, color = Txt, fontSize = 21.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.2).sp, modifier = Modifier.weight(1f))
        if (action != null && onAction != null) Text(
            action, color = Ok, fontSize = 15.sp, fontWeight = FontWeight.Medium,
            modifier = Modifier.clip(RoundedCornerShape(8.dp)).bounceClick(pressedScale = 0.95f, onClick = onAction).padding(horizontal = 4.dp, vertical = 6.dp),
        )
    }
}

/** Pochette « Titres likés » : un aplat de la couleur d'accent avec un cœur. */
@Composable
fun LikedArt(radius: Dp, modifier: Modifier) {
    BoxWithConstraints(modifier.clip(RoundedCornerShape(radius)).background(if (chordOn) Color(0xFF9E1B32) else Ok), contentAlignment = Alignment.Center) {
        Icon(HI.Heart, contentDescription = null, tint = if (chordOn) Color.White else R6.Bg, modifier = Modifier.size(maxWidth * 0.38f))
    }
}

/** Pochette d'une playlist (image, sinon mosaïque de ses sons ; « Titres likés » à part). */
@Composable
fun PlaylistArt(p: MusicApi.Playlist, radius: Dp, modifier: Modifier) {
    if (p.id == FAVORITES_ID) { LikedArt(radius, modifier); return }
    if (p.id == DIAMONDS_ID) { DiamondArt(radius, modifier); return }
    val ctx = LocalContext.current
    var mosaic by remember(p.id) { mutableStateOf<List<String>>(emptyList()) }
    val art = rememberPlaylistArt(p)
    if (art == null) LaunchedEffect(p.id) { mosaic = MosaicCache.get(ctx, p.id) }
    if (art != null) Cover(model = art, radius = radius, modifier = modifier)
    else Mosaic(mosaic, radius, modifier)
}

// ---------------------------------------------------------------- compteur d'écoutes

/** « 87e écoute » sous le titre du lecteur ; les paliers (100e, 500e…) sont fêtés en couleur. */
@Composable
fun PlayCountLine(title: String?, artist: String?) {
    if (title.isNullOrBlank() || !com.theo.remote.Features.flags.collectAsState().value.playCount) return
    val entries by History.entries.collectAsState()
    val key = History.keyOf(title, artist.orEmpty())
    val n = remember(entries, key) { com.theo.remote.PlayCounts.get(key, entries.firstOrNull { it.key == key }?.plays?.size ?: 0) }
    if (n <= 0) return
    val label = if (n == 1) "Première écoute" else "${n}e écoute"
    if (n in com.theo.remote.PlayCounts.MILESTONES) {
        // palier : petite pastille qui apparaît avec un rebond
        val pop = remember(key, n) { androidx.compose.animation.core.Animatable(0.6f) }
        LaunchedEffect(key, n) { pop.animateTo(1f, androidx.compose.animation.core.spring(dampingRatio = 0.45f, stiffness = 380f)) }
        Row(
            Modifier.padding(top = 8.dp).graphicsLayer { scaleX = pop.value; scaleY = pop.value; transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0f, 0.5f) }
                .clip(CircleShape).background(Ok.copy(alpha = 0.18f)).padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(HI.Sparkle, contentDescription = null, tint = Ok, modifier = Modifier.size(14.dp))
            Spacer(Modifier.width(6.dp))
            Text(label, color = Ok, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        }
    } else {
        Text(label, color = Txt.copy(alpha = 0.55f), fontSize = 13.sp, fontWeight = FontWeight.Medium, modifier = Modifier.padding(top = 6.dp))
    }
}

// ---------------------------------------------------------------- titre qui se replie

/** Le grand titre de l'onglet en cours, quand on a assez scrollé pour qu'il passe dans la barre du haut. */
object TopTitle {
    /** (titre, onglet à remonter quand on touche la barre) */
    val current = kotlinx.coroutines.flow.MutableStateFlow<Pair<String, String>?>(null)
    fun set(title: String, tab: String, on: Boolean) {
        if (on) current.value = title to tab else if (current.value?.first == title) current.value = null
    }
}

/** À mettre dans un écran : publie son titre dans la barre du haut quand [scrolled] est vrai. */
@Composable
fun CollapsingTitle(title: String, tab: String, scrolled: Boolean) {
    LaunchedEffect(scrolled) { TopTitle.set(title, tab, scrolled) }
    androidx.compose.runtime.DisposableEffect(title) { onDispose { TopTitle.set(title, tab, false) } }
}

/** La barre du haut en verre dépoli, avec le petit titre centré (touche = remonter en haut). */
@Composable
fun TopTitleBar(backdrop: Backdrop, visible: Boolean) {
    val cur by TopTitle.current.collectAsState()
    var last by remember { mutableStateOf<Pair<String, String>?>(null) }
    cur?.let { last = it }
    androidx.compose.animation.AnimatedVisibility(
        visible = visible && cur != null,
        enter = androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(160)),
        exit = androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(160)),
    ) {
        val t = last ?: return@AnimatedVisibility
        if (com.theo.remote.Features.flags.collectAsState().value.titlePill) {
            // Hush 7 : juste une pilule de verre avec le nom de la page, rien sur toute la largeur
            Box(Modifier.fillMaxWidth().statusBarsPadding().padding(top = 6.dp), contentAlignment = Alignment.TopCenter) {
                Box(
                    Modifier.height(36.dp).clip(PillShape)
                        .bounceClick(pressedScale = 0.94f) { NavEvents.reselect(t.second) },
                    contentAlignment = Alignment.Center,
                ) {
                    BackdropBlur(backdrop, PillShape, cornerRadius = 18.dp, modifier = Modifier.matchParentSize())
                    Box(Modifier.matchParentSize().background(Color.Black.copy(alpha = 0.35f)).background(Color.White.copy(alpha = 0.10f)).border(1.dp, Color.White.copy(alpha = 0.14f), PillShape))
                    Text(t.first, color = Txt, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(horizontal = 18.dp))
                }
            }
            return@AnimatedVisibility
        }
        Box(Modifier.fillMaxWidth().bounceClick(pressedScale = 1f) { NavEvents.reselect(t.second) }) {
            BackdropBlur(backdrop, androidx.compose.ui.graphics.RectangleShape, cornerRadius = 0.dp, modifier = Modifier.matchParentSize())
            Box(Modifier.matchParentSize().background(Color.Black.copy(alpha = 0.30f)).background(Color.White.copy(alpha = 0.08f)))
            Box(Modifier.fillMaxWidth().statusBarsPadding().height(44.dp), contentAlignment = Alignment.Center) {
                Text(t.first, color = Txt, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

// ---------------------------------------------------------------- Accueil

@Composable
fun HomeRefonte(
    s: Player.State,
    onOpenPlaylist: (MusicApi.Playlist) -> Unit,
    onOpenLibrary: () -> Unit,
) {
    val entries by History.entries.collectAsState()
    val loggedIn by SpotifyAuth.loggedIn.collectAsState()
    val playlists by PlaylistStore.list.collectAsState()
    val plays by com.theo.remote.PlaylistPlays.list.collectAsState()
    val blocked by com.theo.remote.Blocked.items.collectAsState()
    val releases by NewReleases.list.collectAsState()
    val features by com.theo.remote.Features.flags.collectAsState()
    val ctx = LocalContext.current
    val openDetail = LocalOpenDetail.current

    // pochettes manquantes, playlists et nouveautés : chargées comme sur l'ancien Accueil
    val missing = entries.count { it.coverUrl == null }
    LaunchedEffect(missing) { if (missing > 0) History.resolveCovers() }
    LaunchedEffect(loggedIn) { if (loggedIn) runCatching { PlaylistStore.load() } }
    LaunchedEffect(entries.isNotEmpty()) { if (entries.isNotEmpty()) runCatching { NewReleases.refresh(ctx) } }

    val visible = remember(entries, blocked) { entries.filterNot { com.theo.remote.Blocked.isBlocked(it.title, it.artist) } }
    val all = playlists.orEmpty()
    // « À reprendre » : les playlists lancées en dernier (sinon les premières), et Titres likés juste après
    val resume = remember(all, plays, loggedIn) {
        if (!loggedIn) emptyList() else {
            val byId = all.associateBy { it.id }
            val recent = plays.sortedByDescending { it.lastAt }.mapNotNull { byId[it.id] }.take(4)
            val base = recent.ifEmpty { all.take(3) }
            base.take(1) + FavoritesPlaylist + base.drop(1)
        }
    }
    val pinIds by com.theo.remote.PlaylistPins.ids.collectAsState()
    val pinned = remember(all, pinIds) { pinIds.mapNotNull { id -> all.firstOrNull { it.id == id } } }
    val rest = remember(all, resume, pinIds) { all.filter { p -> resume.none { it.id == p.id } && p.id !in pinIds }.take(12) }
    val recents = remember(visible) { visible.take(16) }

    val scroll = rememberSteadyScrollState()
    LaunchedEffect(Unit) { NavEvents.reselect.collect { if (it == "Home") scroll.animateScrollTo(0) } }
    val homeScrolled by remember { androidx.compose.runtime.derivedStateOf { scroll.value > 150 } }
    CollapsingTitle("Accueil", "Home", homeScrolled)
    // tirer vers le bas : on recharge tes playlists, les nouveautés et les pochettes
    HushRefresh(onRefresh = {
        runCatching { PlaylistStore.load(force = true) }
        runCatching { NewReleases.refresh(ctx) }
        runCatching { History.resolveCovers() }
    }, modifier = Modifier.fillMaxSize()) {
    Column(
        Modifier.fillMaxSize().statusBarsPadding().verticalScroll(scroll).padding(top = 14.dp, bottom = 190.dp),
        verticalArrangement = Arrangement.spacedBy(30.dp),
    ) {
        LargeTitle("Accueil") {
            // le mode voiture reste à un geste (utilisé tous les jours)
            Box(
                Modifier.size(44.dp).clip(CircleShape).background(R6.Field)
                    .bounceClick(pressedScale = 0.9f) { CarMode.open() },
                contentAlignment = Alignment.Center,
            ) { Icon(Icons.Rounded.DirectionsCar, contentDescription = "Mode voiture", tint = Txt, modifier = Modifier.size(22.dp)) }
            Spacer(Modifier.width(10.dp))
            Box(
                Modifier.size(44.dp).clip(CircleShape).background(Color(0xFF2A2A31))
                    .bounceClick(pressedScale = 0.9f) { Panels.show(Panels.Kind.Settings) },
                contentAlignment = Alignment.Center,
            ) { Icon(Icons.Rounded.Person, contentDescription = "Réglages", tint = Txt, modifier = Modifier.size(24.dp)) }
        }

        if (!s.hasPermission || !s.connected) Box(Modifier.padding(horizontal = Space.gutter)) { SetupCard(s) }

        if (!loggedIn) {
            Column(
                Modifier.padding(horizontal = Space.gutter).fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(R6.Surface).padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text("Connecte Spotify", color = Txt, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                Text("Pour retrouver tes playlists et tes titres likés ici.", color = R6.Txt2, fontSize = 14.sp, lineHeight = 20.sp)
                Spacer(Modifier.height(8.dp))
                PillButton("Se connecter à Spotify") { SpotifyAuth.login(ctx) }
            }
        }

        if (pinned.isNotEmpty()) Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            SectionHeader("Épinglées")
            LazyRow(contentPadding = PaddingValues(horizontal = Space.gutter), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                items(pinned, key = { "pin-" + it.id }) { p -> SmallPlaylistTile(p) { onOpenPlaylist(p) } }
            }
        }

        // pendant le chargement : des formes grises qui pulsent à la place des cartes
        if (loggedIn && playlists == null) Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            SectionHeader("À reprendre")
            val brush = shimmerBrush()
            Row(Modifier.padding(horizontal = Space.gutter), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                repeat(2) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Box(Modifier.size(270.dp).clip(RoundedCornerShape(14.dp)).background(brush))
                        Box(Modifier.size(width = 160.dp, height = 14.dp).clip(RoundedCornerShape(7.dp)).background(brush))
                    }
                }
            }
        }

        if (resume.isNotEmpty()) Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            SectionHeader("À reprendre")
            LazyRow(contentPadding = PaddingValues(horizontal = Space.gutter), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                items(resume, key = { "r-" + it.id }) { p -> BigPlaylistCard(p) { onOpenPlaylist(p) } }
            }
        }

        if (rest.isNotEmpty()) Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            SectionHeader("Tes playlists", "Tout voir", onOpenLibrary)
            LazyRow(contentPadding = PaddingValues(horizontal = Space.gutter), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                items(rest, key = { "p-" + it.id }) { p -> SmallPlaylistTile(p) { onOpenPlaylist(p) } }
            }
        }

        if (recents.isNotEmpty()) Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            SectionHeader("Écoutés récemment")
            LazyRow(contentPadding = PaddingValues(horizontal = Space.gutter), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                items(recents, key = { "h-" + it.key }) { e -> RecentTile(e) }
            }
        }

        if (releases.isNotEmpty() && "releases" !in features.hidden) Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            SectionHeader("Nouveautés")
            LazyRow(contentPadding = PaddingValues(horizontal = Space.gutter), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                items(releases, key = { "rel-" + it.id }) { a -> ReleaseTile(a) { openDetail(Detail.AlbumRef(a)) } }
            }
        }
    }
    }
}

/** Grande carte de playlist (« À reprendre »). */
@Composable
private fun BigPlaylistCard(p: MusicApi.Playlist, onClick: () -> Unit) {
    if (chordOn) {
        // look BitChord : une seule carte, à la couleur de la pochette
        val bg = if (p.coverUrl == null) R6.Surface else androidx.compose.ui.graphics.lerp(rememberUrlCoverColors(p.coverUrl).b, Color.Black, 0.55f)
        Column(Modifier.width(236.dp).clip(RoundedCornerShape(14.dp)).background(bg).bounceClick(pressedScale = 0.97f, onClick = onClick)) {
            PlaylistArt(p, 0.dp, Modifier.size(236.dp))
            Column(Modifier.padding(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 14.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(p.name, color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(if (p.id == FAVORITES_ID) "Tes likes Spotify" else "${p.count} titre${if (p.count > 1) "s" else ""}", color = Color.White.copy(alpha = 0.82f), fontSize = 13.sp, maxLines = 1)
            }
        }
        return
    }
    Column(Modifier.width(270.dp).bounceClick(pressedScale = 0.97f, onClick = onClick), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        PlaylistArt(p, 14.dp, Modifier.size(270.dp))
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                if (p.id == FAVORITES_ID) "Playlist · tes likes" else if (p.id == DIAMONDS_ID) "Playlist · tes masterclass" else "Playlist · ${p.count} titre${if (p.count > 1) "s" else ""}",
                color = R6.Txt3, fontSize = 13.sp, maxLines = 1,
            )
            Text(p.name, color = Txt, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

/** Petite tuile de playlist (« Tes playlists »). */
@Composable
private fun SmallPlaylistTile(p: MusicApi.Playlist, onClick: () -> Unit) {
    Column(Modifier.width(150.dp).bounceClick(pressedScale = 0.96f, onClick = onClick), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        PlaylistArt(p, 12.dp, Modifier.size(150.dp))
        Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text(p.name, color = Txt, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text("${p.count} titre${if (p.count > 1) "s" else ""}", color = R6.Txt2, fontSize = 13.sp, maxLines = 1)
        }
    }
}

/** Un son écouté récemment : touche = lecture, appui long = menu du son. */
@Composable
private fun RecentTile(e: History.Entry) {
    val haptic = rememberHaptic()
    val model: Any? = e.coverUrl ?: e.artPath?.let { java.io.File(it) }
    Column(
        Modifier.width(150.dp).bounceClick(
            pressedScale = 0.96f,
            onLongClick = { haptic(); TrackMenu.open(TrackMenu.Target(e.title, e.artist, model, album = e.album)) },
        ) { haptic(); Player.playTitle(e.title, e.artist) },
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Cover(model = model, radius = 12.dp, modifier = Modifier.size(150.dp))
        Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text(e.title, color = Txt, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(e.artist, color = R6.Txt2, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}
