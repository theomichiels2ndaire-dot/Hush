package com.theo.remote.ui

import androidx.compose.foundation.gestures.detectHorizontalDragGestures

import com.theo.remote.peekAdjacent
import com.theo.remote.retryVersion

import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.graphics.toArgb
import android.content.Intent
import android.os.SystemClock
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.scaleIn
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.animateContentSize
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.animation.Crossfade
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.drawBehind
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Quiz
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Style
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import kotlinx.coroutines.launch
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.theo.remote.MusicApi
import com.theo.remote.Player
import kotlinx.coroutines.delay

private enum class Tab { Home, Search, Library, Stats, Cards }
private enum class Sheet { None, Player, Lyrics }

@Composable
fun RemoteApp() {
    val s by Player.state.collectAsState()
    // 4.0 : « suivant » instantané à l'écran (le prochain son s'affiche avant que Spotify l'ait chargé)
    val preview by com.theo.remote.NextPreview.preview.collectAsState()
    LaunchedEffect(preview) { if (preview != null) { kotlinx.coroutines.delay(6100); com.theo.remote.NextPreview.clear() } }
    val shown = com.theo.remote.NextPreview.display(s, preview)
    var tab by rememberSaveable { mutableStateOf(Tab.Home) }
    // Cartes à la place de Stats (et inversement si l'option est coupée)
    val cardsOn = com.theo.remote.Features.flags.collectAsState().value.songCards
    val threeTabs = com.theo.remote.Features.flags.collectAsState().value.threeTabs
    LaunchedEffect(cardsOn, threeTabs) {
        if (cardsOn && tab == Tab.Stats) tab = Tab.Cards
        if (!cardsOn && tab == Tab.Cards) tab = Tab.Stats
        com.theo.remote.Features.flags.value.let { if ((it.simpleMode || it.threeTabs) && (tab == Tab.Stats || tab == Tab.Cards)) tab = Tab.Home }
    }
    var sheet by rememberSaveable { mutableStateOf(Sheet.None) }
    var openPlaylist by remember { mutableStateOf<MusicApi.Playlist?>(null) }
    // garde la dernière playlist affichée pendant l'animation de fermeture
    var shownPlaylist by remember { mutableStateOf<MusicApi.Playlist?>(null) }
    SideEffect { if (openPlaylist != null) shownPlaylist = openPlaylist }
    LaunchedEffect(Unit) { NavEvents.openPlaylistEvents.collect { openPlaylist = it; sheet = Sheet.None } }
    var sheetDrag by remember { mutableFloatStateOf(0f) }
    // le mini-lecteur d'un panneau (Fichiers locaux) demande le grand lecteur
    LaunchedEffect(Unit) { PlayerOpen.requests.collect { sheetDrag = 0f; sheet = Sheet.Player } }
    val backdrop = rememberBackdrop()
    // tout le lecteur ouvert (fond + contenu) : ce que tordent les fenêtres ouvertes depuis le lecteur
    val sheetGlass = rememberBackdrop()
    val tabStates = androidx.compose.runtime.saveable.rememberSaveableStateHolder()
    // option : en quittant l'onglet Recherche, la recherche en cours est effacée (retour à l'historique)
    val searchReset = com.theo.remote.Features.flags.collectAsState().value.searchReset
    LaunchedEffect(tab) {
        if (tab != Tab.Search && searchReset) { resetSearch(); tabStates.removeState(Tab.Search.name) }
    }
    // pages artiste / album empilées (artiste → album → …)
    var details by remember { mutableStateOf(listOf<Detail>()) }
    val openDetail: (Detail) -> Unit = remember {
        { d -> sheet = Sheet.None; details = details + d }
    }
    val colors = rememberCoverColors(s.track?.art)
    // couleur d'accent « pochette » : une version claire de la couleur du son en cours
    SideEffect {
        com.theo.remote.Accent.cover = androidx.compose.ui.graphics.lerp(colors.b, Color.White, 0.35f).toArgb().toLong() and 0xFFFFFFFFL
        CoverTint.color.value = if (s.track?.art != null) androidx.compose.ui.graphics.lerp(colors.b, Color.White, 0.35f) else Color.Unspecified
    }

    // tout est fermé, sur l'Accueil : il faut faire retour deux fois pour quitter (jamais par erreur)
    val backCtx = androidx.compose.ui.platform.LocalContext.current
    var exitArmedAt by remember { androidx.compose.runtime.mutableLongStateOf(0L) }
    val safeExit = com.theo.remote.Features.flags.collectAsState().value.safeBack
    BackHandler(enabled = safeExit && sheet == Sheet.None && tab == Tab.Home && openPlaylist == null && details.isEmpty()) {
        val now = android.os.SystemClock.elapsedRealtime()
        if (now - exitArmedAt < 2000) { exitArmedAt = 0L; (backCtx as? android.app.Activity)?.moveTaskToBack(true) }
        else { exitArmedAt = now; Player.showToast("Refais retour pour quitter Hush") }
    }
    // retour prédictif (option) : pendant le geste, la page du dessus rétrécit et laisse voir celle d'en dessous ;
    // lâcher = retour, revenir en arrière = annuler
    val predictive = com.theo.remote.Features.flags.collectAsState().value.predictiveBack
    val backProg = remember { androidx.compose.animation.core.Animatable(0f) }
    var backEdge by remember { androidx.compose.runtime.mutableIntStateOf(0) }
    var backTarget by remember { mutableStateOf<String?>(null) }
    val backScope = rememberCoroutineScope()
    BackHandler(enabled = sheet == Sheet.Lyrics || (!predictive && sheet != Sheet.None)) {
        sheet = if (sheet == Sheet.Lyrics) Sheet.Player else Sheet.None
    }
    if (predictive) PredictiveBack(sheet == Sheet.Player, "sheet", backProg, { backEdge = it }, { backTarget = it }, backScope) { sheet = Sheet.None }
    if (predictive) PredictiveBack(sheet == Sheet.None && openPlaylist != null && details.isEmpty(), "playlist", backProg, { backEdge = it }, { backTarget = it }, backScope) { openPlaylist = null }
    else BackHandler(enabled = sheet == Sheet.None && openPlaylist != null) { openPlaylist = null }
    BackHandler(enabled = sheet == Sheet.None && tab != Tab.Home && openPlaylist == null && details.isEmpty()) { tab = Tab.Home }
    if (predictive) PredictiveBack(sheet == Sheet.None && details.isNotEmpty(), "detail", backProg, { backEdge = it }, { backTarget = it }, backScope) { details = details.dropLast(1) }
    else BackHandler(enabled = sheet == Sheet.None && details.isNotEmpty()) { details = details.dropLast(1) }
    // la page qui suit le geste de retour : plus petite, décalée vers le bord opposé, coins arrondis
    fun Modifier.backFollow(which: String): Modifier = this.graphicsLayer {
        val p = if (backTarget == which) backProg.value else 0f
        if (p > 0.001f) {
            val sc = 1f - 0.1f * p
            scaleX = sc; scaleY = sc
            translationX = (if (backEdge == 0) 1f else -1f) * p * 36.dp.toPx()
            shape = RoundedCornerShape(32.dp.toPx() * p)
            clip = true
        }
    }

    // barre qui se rétracte (option) : on fait défiler vers le bas → mini-lecteur et barre réduits ; on remonte → ils reviennent
    val shrinkOn = com.theo.remote.Features.flags.collectAsState().value.shrinkBars
    var barsCollapsed by remember { mutableStateOf(false) }
    val barDensity = androidx.compose.ui.platform.LocalDensity.current
    val barScroll = remember(barDensity) {
        val threshold = with(barDensity) { 44.dp.toPx() }
        object : androidx.compose.ui.input.nestedscroll.NestedScrollConnection {
            var acc = 0f
            override fun onPostScroll(consumed: Offset, available: Offset, source: androidx.compose.ui.input.nestedscroll.NestedScrollSource): Offset {
                val dy = consumed.y
                if (dy == 0f) return Offset.Zero
                if (kotlin.math.sign(dy) != kotlin.math.sign(acc)) acc = 0f
                acc += dy
                if (acc < -threshold) { barsCollapsed = true; acc = 0f }
                else if (acc > threshold) { barsCollapsed = false; acc = 0f }
                return Offset.Zero
            }
        }
    }
    LaunchedEffect(tab, openPlaylist, details.size, sheet) { barsCollapsed = false }
    val collapsed = shrinkOn && barsCollapsed && sheet == Sheet.None

    // l'arrière-plan recule un peu quand le lecteur s'ouvre (et revient pendant qu'on le glisse)
    val open = animateFloatAsState(
        if (sheet != Sheet.None) 1f else 0f,
        spring(dampingRatio = 1f, stiffness = 420f),
        label = "open",
    )
    // lu seulement au dessin (pas à chaque recomposition) pour rester fluide pendant le geste
    fun depth() = open.value * (1f - sheetDrag)

    CompositionLocalProvider(LocalOpenDetail provides openDetail) {
    Box(Modifier.fillMaxSize().background(Ink)) {
        Box(
            Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val d = depth()
                    val sc = 1f - 0.06f * d
                    scaleX = sc
                    scaleY = sc
                    shape = RoundedCornerShape(28.dp.toPx() * d.coerceIn(0f, 1f))
                    clip = d > 0.01f
                },
        ) {
            Box(Modifier.fillMaxSize().then(if (shrinkOn) Modifier.nestedScroll(barScroll) else Modifier).backdropSource(backdrop)) {
            // fond animé figé quand il est caché sous le lecteur, une playlist ou une page (économie de batterie)
            // refonte : fond uni, sans taches de couleur
            val refonte = com.theo.remote.Features.flags.collectAsState().value.refonte
            if (!refonte) {
                Ambient(colors, strength = 0.95f, themeable = true, animated = sheet == Sheet.None && openPlaylist == null && details.isEmpty() && Panels.open.collectAsState().value == Panels.Kind.None)
                TimeTint()
            }

            AnimatedContent(
                targetState = tab,
                transitionSpec = {
                    val dir = if (targetState.ordinal > initialState.ordinal) 1 else -1
                    (fadeIn(tween(160, delayMillis = 20)) + slideInHorizontally(tween(220)) { it / 14 * dir }) togetherWith
                        (fadeOut(tween(100)) + slideOutHorizontally(tween(220)) { -it / 14 * dir })
                },
                label = "tabs",
            ) { t ->
                Box(Modifier.fillMaxSize()) {
                    if (t == Tab.Home) SeasonOverlay()
                    // chaque onglet garde sa position quand on y revient
                    tabStates.SaveableStateProvider(t.name) {
                    when (t) {
                        Tab.Home -> if (refonte) HomeRefonte(
                            s,
                            onOpenPlaylist = { openPlaylist = it },
                            onOpenLibrary = { tab = Tab.Library },
                        ) else HomeScreen(
                            s,
                            onOpenPlayer = { sheetDrag = 0f; sheet = Sheet.Player },
                            onOpenPlaylist = { openPlaylist = it },
                        )
                        Tab.Search -> SearchScreen(s)
                        Tab.Library -> LibraryScreen(s, onOpen = { openPlaylist = it })
                        Tab.Stats -> StatsScreen()
                        Tab.Cards -> CardsScreen()
                    }
                    }
                }
            }

            // une playlist : fenêtre qui monte par-dessus, à fermer en glissant vers le bas
            AnimatedVisibility(
                visible = openPlaylist != null,
                // pochette qui s'envole depuis la grille : la page apparaît en fondu ; sinon elle monte
                enter = if (com.theo.remote.Features.flags.collectAsState().value.coverMorph && PlaylistAnchor.has(openPlaylist?.id)) fadeIn(tween(240))
                else slideInVertically(spring(dampingRatio = 0.86f, stiffness = 440f)) { it } + fadeIn(tween(180)),
                exit = slideOutVertically(tween(260)) { it } + fadeOut(tween(220)),
            ) {
                val p = openPlaylist ?: shownPlaylist
                if (p != null) {
                    SwipeDismissible(onDismiss = { openPlaylist = null }, modifier = Modifier.fillMaxSize().backFollow("playlist")) {
                        if (refonte) Box(Modifier.fillMaxSize().background(Ink))
                        else Ambient(rememberUrlCoverColors(p.coverUrl), strength = 0.95f, header = true)
                        PlaylistScreen(p, s, onBack = { openPlaylist = null })
                    }
                }
            }

            // pages artiste / album : montent par-dessus, à fermer en glissant vers le bas
            AnimatedContent(
                targetState = details,
                transitionSpec = {
                    if (targetState.size >= initialState.size) {
                        (slideInVertically(spring(dampingRatio = 0.86f, stiffness = 440f)) { it } + fadeIn(tween(180))) togetherWith
                            fadeOut(tween(250))
                    } else {
                        fadeIn(tween(200)) togetherWith (slideOutVertically(tween(260)) { it } + fadeOut(tween(220)))
                    }
                },
                label = "details",
            ) { stack ->
                val d = stack.lastOrNull()
                if (d == null) {
                    Box(Modifier.fillMaxSize())
                } else {
                    SwipeDismissible(onDismiss = { details = details.dropLast(1) }, modifier = Modifier.fillMaxSize().backFollow("detail")) {
                        if (d.isArtist) ArtistScreen(d, s, onBack = { details = details.dropLast(1) })
                        else AlbumScreen(d, s, onBack = { details = details.dropLast(1) })
                    }
                }
            }
            } // fin du contenu qui passe sous les barres

            // refonte : le grand titre replié dans une barre en verre dépoli en haut
            if (com.theo.remote.Features.flags.collectAsState().value.refonte) Box(Modifier.align(Alignment.TopCenter).fillMaxWidth()) {
                ChordTopBlur(backdrop)
                TopTitleBar(backdrop, visible = openPlaylist == null && details.isEmpty())
            }

            // mini-lecteur + barre de navigation (cachés pendant une sélection multiple : ses actions prennent la place)
            val selActive by SelectionMode.active.collectAsState()
            AnimatedVisibility(
                visible = !selActive,
                enter = slideInVertically(SoftSpringInt) { it } + fadeIn(),
                exit = slideOutVertically(tween(220)) { it } + fadeOut(tween(160)),
                modifier = Modifier.align(Alignment.BottomCenter),
            ) {
            Column(Modifier.fillMaxWidth()) {
                val toast by Player.toast.collectAsState()
                var lastToast by remember { mutableStateOf("") }
                SideEffect { toast?.let { lastToast = it } }
                AnimatedVisibility(
                    visible = toast != null,
                    enter = slideInVertically(SoftSpringInt) { it / 2 } + fadeIn(),
                    exit = fadeOut(tween(200)) + slideOutVertically { it / 2 },
                    modifier = Modifier.align(Alignment.CenterHorizontally),
                ) {
                    Text(
                        toast ?: lastToast,
                        color = Ink, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .padding(horizontal = 24.dp, vertical = 8.dp)
                            .clip(PillShape)
                            .background(Txt)
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                    )
                }
                // « Annuler » pendant 5 s après une action
                val undo by Player.undo.collectAsState()
                var lastUndo by remember { mutableStateOf("") }
                SideEffect { undo?.let { lastUndo = it.label } }
                AnimatedVisibility(
                    visible = undo != null,
                    enter = slideInVertically(SoftSpringInt) { it / 2 } + fadeIn(),
                    exit = fadeOut(tween(200)) + slideOutVertically { it / 2 },
                    modifier = Modifier.align(Alignment.CenterHorizontally),
                ) {
                    BottomBar(undo?.label ?: lastUndo, "Annuler") { Player.runUndo() }
                }
                // nouvelle version de Hush disponible
                val update by com.theo.remote.Updater.available.collectAsState()
                val dl by com.theo.remote.Updater.progress.collectAsState()
                val uctx = androidx.compose.ui.platform.LocalContext.current
                val uscope = rememberCoroutineScope()
                // vérifie à chaque retour dans l'appli (au plus toutes les 10 min)
                val ulife = (uctx as? androidx.lifecycle.LifecycleOwner)?.lifecycle
                DisposableEffect(ulife) {
                    val obs = androidx.lifecycle.LifecycleEventObserver { _, e ->
                        if (e == androidx.lifecycle.Lifecycle.Event.ON_RESUME) uscope.launch { com.theo.remote.Updater.check() }
                    }
                    ulife?.addObserver(obs)
                    if (ulife == null) uscope.launch { com.theo.remote.Updater.check() }
                    onDispose { ulife?.removeObserver(obs) }
                }
                AnimatedVisibility(
                    visible = update != null && undo == null,
                    enter = slideInVertically(SoftSpringInt) { it / 2 } + fadeIn(),
                    exit = fadeOut(tween(200)) + slideOutVertically { it / 2 },
                    modifier = Modifier.align(Alignment.CenterHorizontally),
                ) {
                    val u = update
                    BottomBar(
                        if (dl != null) "Téléchargement… ${((dl ?: 0f) * 100).toInt()} %" else "${u?.name ?: "Hush"} est dispo",
                        if (dl != null) null else "Installer",
                        onClose = { com.theo.remote.Updater.dismiss() },
                    ) { u?.let { r -> uscope.launch { com.theo.remote.Updater.install(uctx, r) } } }
                }
                RatePromptBubble()
                Row(
                    Modifier.fillMaxWidth().animateContentSize(spring(dampingRatio = 0.86f, stiffness = 420f)),
                    verticalAlignment = Alignment.Top,
                ) {
                    // réduit : l'onglet en cours dans une pastille (la toucher fait revenir la barre)
                    AnimatedVisibility(
                        visible = collapsed,
                        enter = fadeIn(tween(180)) + scaleIn(spring(dampingRatio = 0.7f, stiffness = 420f), initialScale = 0.6f) + expandHorizontally(spring(dampingRatio = 0.86f, stiffness = 420f)),
                        exit = fadeOut(tween(140)) + scaleOut(tween(180), targetScale = 0.6f) + shrinkHorizontally(tween(220)),
                    ) {
                        TabBubble(tab, backdrop) { barsCollapsed = false }
                    }
                    Column(Modifier.weight(1f)) {
                        AnimatedVisibility(
                            visible = s.connected && s.track != null,
                            enter = slideInVertically(SoftSpringInt) { it } + fadeIn(),
                            exit = slideOutVertically { it } + fadeOut(),
                        ) {
                            Column {
                                MiniPlayer(shown, backdrop, compact = collapsed, onOpen = { sheetDrag = 0f; sheet = Sheet.Player })
                                Spacer(Modifier.height(8.dp))
                            }
                        }
                    }
                }
                // réduit : juste la place de la barre de gestes d'Android
                AnimatedVisibility(
                    visible = collapsed,
                    enter = expandVertically(spring(dampingRatio = 0.86f, stiffness = 420f)),
                    exit = shrinkVertically(spring(dampingRatio = 0.86f, stiffness = 420f)),
                ) { Spacer(Modifier.fillMaxWidth().navigationBarsPadding().height(6.dp)) }
                AnimatedVisibility(
                    visible = !collapsed,
                    enter = expandVertically(spring(dampingRatio = 0.86f, stiffness = 420f)) + fadeIn(tween(200)),
                    exit = shrinkVertically(spring(dampingRatio = 0.86f, stiffness = 420f)) + fadeOut(tween(140)),
                ) {
                BottomNav(
                    tab, backdrop,
                    onLong = { t ->
                        when (t) {
                            Tab.Search -> { tab = Tab.Search; openPlaylist = null; details = emptyList(); NavEvents.voice() }
                            Tab.Library -> if (com.theo.remote.Features.flags.value.localFiles) Panels.show(Panels.Kind.Local)
                            Tab.Stats, Tab.Cards -> Panels.show(Panels.Kind.Rewards)
                            Tab.Home -> Panels.show(Panels.Kind.Tools)
                        }
                    },
                ) {
                    // re-toucher l'onglet actif : on remonte tout en haut
                    if (it == tab && openPlaylist == null && details.isEmpty()) NavEvents.reselect(it.name)
                    tab = it; openPlaylist = null; details = emptyList()
                }
                }
            }
            }

            // assombrit l'arrière-plan quand le lecteur est ouvert
            Box(
                Modifier.fillMaxSize().drawBehind {
                    val d = depth()
                    if (d > 0.01f) drawRect(Color.Black.copy(alpha = 0.35f * d))
                },
            )
        }

        // 4.0 : seul le lecteur tourne avec le téléphone ; le reste de l'appli reste en portrait
        val actForRotation = LocalContext.current as? android.app.Activity
        val landOn = com.theo.remote.Features.flags.collectAsState().value.landscape
        LaunchedEffect(sheet, landOn) {
            actForRotation?.requestedOrientation =
                if (landOn && sheet != Sheet.None) android.content.pm.ActivityInfo.SCREEN_ORIENTATION_FULL_USER
                else android.content.pm.ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        }
        AnimatedVisibility(
            visible = sheet != Sheet.None,
            // la pochette grandit depuis le mini-lecteur (dans PlayerScreen) : le lecteur, lui, apparaît en fondu
            enter = if (CoverAnchor.mini != null) fadeIn(tween(240)) else slideInVertically(spring(dampingRatio = 0.86f, stiffness = 420f)) { it },
            exit = slideOutVertically(tween(260)) { it } + fadeOut(tween(240)),
        ) {
            AnimatedContent(
                targetState = if (sheet == Sheet.Lyrics) Sheet.Lyrics else Sheet.Player,
                transitionSpec = {
                    (fadeIn(tween(170)) + scaleIn(tween(220), initialScale = 0.98f)) togetherWith
                        (fadeOut(tween(130)) + scaleOut(tween(220), targetScale = 1.01f))
                },
                label = "sheet",
            ) { which ->
                SwipeDismissible(
                    onDismiss = {
                        // on NE remet PAS sheetDrag à 0 ici : l'arrière-plan est déjà revenu en place,
                        // le remettre à 0 le ferait rétrécir puis rebondir (tremblement)
                        sheet = if (which == Sheet.Lyrics) Sheet.Player else Sheet.None
                    },
                    onProgress = { if (which == Sheet.Player) sheetDrag = it },
                    modifier = Modifier.fillMaxSize().backFollow("sheet"),
                ) {
                    // le fond animé est aussi ce que les boutons en verre liquide du lecteur tordent,
                    // et tout le lecteur (fond + contenu) ce que tordent ses menus
                    val playerGlass = rememberBackdrop()
                    val refonteSheet = com.theo.remote.Features.flags.collectAsState().value.refonte
                    val liquidSheet = liquidOn() && !refonteSheet
                    Box(Modifier.fillMaxSize().backdropSource(sheetGlass)) {
                        Box(Modifier.fillMaxSize().backdropSource(playerGlass)) {
                            // 2.0 : la pochette en grand et floutée derrière le lecteur
                            // refonte : la pochette en cours, floutée, en fond
                            if (refonteSheet) {
                                if (com.theo.remote.Features.flags.collectAsState().value.playerBg == "couleur") Box(Modifier.fillMaxSize().background(Ink))
                                else {
                                    val bf = com.theo.remote.Features.flags.collectAsState().value
                                    val bc = bf.look == "bitchord"
                                    // look BitChord, flou réduit : un aplat de la couleur de la pochette
                                    if (bc && bf.chord.solid) Box(Modifier.fillMaxSize().background(androidx.compose.ui.graphics.lerp(colors.b, Color.Black, 0.6f)))
                                    else BlurredCover(s.track?.art, animated = !bf.eco && !(bc && bf.chord.calm))
                                }
                            }
                            else if (com.theo.remote.Features.flags.collectAsState().value.coverBackground) BlurredCover(s.track?.art)
                            else Ambient(colors, strength = 1f, animated = true)
                        }
                        if (which == Sheet.Lyrics) {
                            LyricsScreen(s, onQueue = { PlayerUi.openQueue.value = true; sheet = Sheet.Player }, onClose = { sheet = Sheet.Player })
                        } else {
                            androidx.compose.runtime.CompositionLocalProvider(
                                LocalPlayerGlass provides (if (liquidSheet) playerGlass else null),
                                LocalSheetGlass provides (if (liquidSheet) sheetGlass else null),
                            ) {
                                // 4.0 : téléphone tourné → lecteur en paysage (paroles ou file à côté)
                                val landscape = androidx.compose.ui.platform.LocalConfiguration.current.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE
                                if (landscape) LandscapePlayer(shown, onClose = { sheet = Sheet.None })
                                else PlayerScreen(
                                    shown,
                                    onClose = { sheet = Sheet.None },
                                    onLyrics = { sheet = Sheet.Lyrics },
                                )
                            }
                        }
                    }
                    if (which == Sheet.Player && liquidSheet) PlayerGlassOverlays(sheetGlass)
                }
            }
        }

        // fenêtres et menus : plaques de verre qui tordent la page dessous
        // lecteur ouvert : les fenêtres tordent le lecteur ; sinon la page en dessous
        androidx.compose.runtime.CompositionLocalProvider(LocalMainGlass provides (if (sheet != Sheet.None) sheetGlass else backdrop)) {
        // soirée / réglages / outils
        PanelHost()

        // menu d'un son (appui long)
        TrackMenuSheet(LocalMainGlass.current)
        // docteur de playlist (par-dessus la barre du bas et le mini-lecteur)
        PlaylistDoctorHost()
        // ordre parfait d'une playlist
        FlowHost()
        // cartes de sons : une carte en grand, et l'annonce quand une carte monte
        CardsHost()
        InstantPlaylistHost()
        ImportListHost()
        // pas de connexion : on le dit en haut
        val offCtx = androidx.compose.ui.platform.LocalContext.current
        LaunchedEffect(Unit) { Net.init(offCtx) }
        if (com.theo.remote.Features.flags.collectAsState().value.clearStates) Box(Modifier.fillMaxSize()) { Box(Modifier.align(Alignment.TopCenter)) { OfflineBanner() } }
        // vérification au premier lancement (et tant que l'indispensable manque)
        CleanupHost()
        WhatsNewHost()
        CrashPromptHost()
        SetupScreen()

        // ajout à une playlist (par-dessus tout)
        PlaylistPicker()
        FolderDialog()
        SharedLinkSheet()
        CapsuleWriteDialog()
        CapsuleRevealDialog()
        RateDialog()
        }
        PlaylistCoverDialog()
        WhereIsItDialog()
        // un son vient de passer en diamant : explosion d'éclats (par-dessus tout)
        DiamondMomentHost()

        // écoute d'album sans distraction (par-dessus tout)
        FocusAlbumHost(s)

        // mode voiture
        val car by CarMode.shown.collectAsState()
        AnimatedVisibility(
            visible = car,
            enter = fadeIn(tween(170)) + scaleIn(tween(210), initialScale = 1.03f),
            exit = fadeOut(tween(200)),
        ) {
            CarModeScreen(s)
        }

        // mode muscu
        val gym by com.theo.remote.GymMode.shown.collectAsState()
        AnimatedVisibility(
            visible = gym,
            enter = fadeIn(tween(170)) + scaleIn(tween(210), initialScale = 1.03f),
            exit = fadeOut(tween(200)),
        ) {
            GymScreen(s)
        }
    }
    }
}

private val SoftSpringInt = spring<androidx.compose.ui.unit.IntOffset>(dampingRatio = 0.82f, stiffness = 380f)

/** Position de lecture mise à jour 2× par seconde. */
@Composable
fun rememberLivePosition(s: Player.State, intervalMs: Long = 250): Long {
    var now by remember { mutableLongStateOf(SystemClock.elapsedRealtime()) }
    LaunchedEffect(s.advancing, s.positionUpdatedAt, intervalMs) {
        now = SystemClock.elapsedRealtime()
        if (s.advancing) while (true) {
            delay(intervalMs)
            now = SystemClock.elapsedRealtime()
        }
    }
    return s.livePosition(now)
}

// ---------------------------------------------------------------- mini-lecteur

@Composable
private fun MiniPlayer(s: Player.State, backdrop: Backdrop, compact: Boolean = false, onOpen: () -> Unit) {
    val t = s.track ?: return
    val givre = com.theo.remote.Features.flags.collectAsState().value.miniStyle == "givre"
    val contour = com.theo.remote.Features.flags.collectAsState().value.miniStyle == "contour"
    val chord = com.theo.remote.Features.flags.collectAsState().value.miniStyle == "chord"
    val shape = if (contour || chord) RoundPill else Rounded(if (givre) 20 else 16)
    val cover = rememberCoverColors(t.art)
    val tintA by animateColorAsState(cover.a, SongChange.spec(), label = "miniA")
    val tintB by animateColorAsState(cover.b, SongChange.spec(), label = "miniB")

    val miniHaptic = rememberHaptic()
    val swipeHaptic = rememberHaptic(strong = true)
    // glisser à gauche / à droite : le contenu suit le doigt, puis le son suivant arrive de l'autre côté
    val slide = remember { androidx.compose.animation.core.Animatable(0f) }
    val miniScope = rememberCoroutineScope()
    var miniW by remember { androidx.compose.runtime.mutableIntStateOf(1) }
    // réponse immédiate : le son touché s'affiche tout de suite, sans attendre que Spotify le charge
    val pendingLaunch = s.launch?.takeIf { it.status == Player.LaunchStatus.Pending && com.theo.remote.Features.flags.value.instantUi }
    val shownTitle = pendingLaunch?.expected ?: t.title
    val (subtitle, subColor) = when (s.launch?.status) {
        Player.LaunchStatus.Pending -> (pendingLaunch?.artist?.takeIf { it.isNotBlank() }?.let { "$it · lancement…" } ?: "Lancement…") to Txt2
        Player.LaunchStatus.OtherVersion -> "Autre version lancée · touche pour réessayer" to Warn
        Player.LaunchStatus.NoChange -> "Spotify n'a pas changé de titre" to Ko
        else -> t.artist to Txt2
    }

    // réduit (barre rétractée) : un peu plus bas, sans le bouton suivant
    val miniH by androidx.compose.animation.core.animateDpAsState(if (chord) 54.dp else if (compact) 56.dp else 64.dp, spring(dampingRatio = 0.86f, stiffness = 420f), label = "miniH")
    Box(
        Modifier
            .padding(start = if (compact) 8.dp else if (chord) 19.dp else 12.dp, end = if (chord) 19.dp else 12.dp)
            .fillMaxWidth()
            .height(miniH)
            .studioShadow(18.dp, shape, ambientColor = if (givre || contour || chord) Color.Black else tintA, spotColor = if (givre || contour || chord) Color.Black else tintA)
            .clip(shape)
            .onSizeChanged { miniW = it.width.coerceAtLeast(1) }
            .pointerInput(Unit) {
                // glisser : gauche = suivant, droite = précédent, haut = grand lecteur
                var dx = 0f; var dy = 0f
                var horizontal: Boolean? = null
                var armed = false
                detectDragGestures(
                    onDragStart = { dx = 0f; dy = 0f; horizontal = null; armed = false },
                    onDragCancel = { miniScope.launch { slide.animateTo(0f, spring(dampingRatio = 0.7f, stiffness = 500f)) } },
                    onDragEnd = {
                        val w = miniW.toFloat()
                        when {
                            horizontal != true && dy < -60f && kotlin.math.abs(dy) > kotlin.math.abs(dx) -> onOpen()
                            horizontal == true && kotlin.math.abs(dx) > 90f -> miniScope.launch {
                                val toNext = dx < 0
                                // l'ordre part tout de suite (le son change sans attendre l'animation) ;
                                // l'écran, lui, laisse d'abord sortir l'ancien son puis montre le nouveau
                                val before = Player.state.value.track?.title
                                if (toNext) Player.next("glissé sur le mini-lecteur", showPreview = false) else Player.previous()
                                slide.animateTo(if (toNext) -w else w, tween(150))
                                if (toNext && Player.state.value.track?.title == before) com.theo.remote.NextPreview.show()
                                slide.snapTo(if (toNext) w * 0.5f else -w * 0.5f)
                                slide.animateTo(0f, spring(dampingRatio = 0.8f, stiffness = 320f))
                            }
                            else -> miniScope.launch { slide.animateTo(0f, spring(dampingRatio = 0.7f, stiffness = 500f)) }
                        }
                    },
                ) { change, drag ->
                    change.consume()
                    dx += drag.x; dy += drag.y
                    if (horizontal == null && (kotlin.math.abs(dx) > 12f || kotlin.math.abs(dy) > 12f)) horizontal = kotlin.math.abs(dx) > kotlin.math.abs(dy)
                    if (horizontal == true) {
                        miniScope.launch { slide.snapTo(dx * 0.85f) }
                        val a = kotlin.math.abs(dx) > 90f
                        if (a != armed) { armed = a; if (a) swipeHaptic() }
                    }
                }
            }
            .bounceClick(
                pressedScale = 0.98f,
                // appui long : le menu du son en cours (option)
                onLongClick = if (com.theo.remote.Features.flags.collectAsState().value.miniLongPress) ({ s.track?.let { t -> TrackMenu.open(TrackMenu.Target(t.title, t.artist, t.art, album = t.album)) } }) else null,
                onClick = onOpen,
            ),
    ) {
        // flou de ce qui passe dessous, déformé sur les coins
        val miniF = com.theo.remote.Features.flags.collectAsState().value
        val contourLiquid = contour && !miniF.eco
        if (chord) ChordGlass(backdrop, shape, miniH / 2, Modifier.matchParentSize())
        else if (contourLiquid) DockFrost(backdrop, shape, miniH / 2)
        else if (!contour) BackdropBlur(backdrop, shape, cornerRadius = if (givre) 20.dp else 16.dp, modifier = Modifier.matchParentSize())
        // teinte aux couleurs de la pochette (comme « En ce moment »)
        Box(
            Modifier
                .matchParentSize()
                .then(
                    // verre dépoli (refonte) : le flou dessous, assombri, puis un voile clair
                    // contour (look Dock) : gris foncé uni et fin liseré
                    if (contourLiquid || chord) Modifier
                    else if (contour) Modifier.background(DockCard).border(1.dp, DockLine, shape)
                    else if (com.theo.remote.Features.flags.collectAsState().value.miniStyle == "givre")
                        Modifier.background(Color.Black.copy(alpha = 0.30f)).background(Color.White.copy(alpha = 0.12f))
                    // mini-lecteur noir (Personnaliser)
                    else if (com.theo.remote.Features.flags.collectAsState().value.miniStyle == "noir")
                        Modifier.background(Color(0xFF101114)).border(1.dp, Color.White.copy(alpha = 0.08f), shape)
                    // mini-lecteur en verre clair, sans couleur
                    else if (com.theo.remote.Features.flags.collectAsState().value.miniStyle == "verre")
                        Modifier.background(Color.White.copy(alpha = 0.06f)).glass(shape, fill = 0.06f, edge = 0.18f)
                    else if (com.theo.remote.Features.flags.collectAsState().value.flatStyle)
                        // style Pochette : la couleur du son en aplat
                        Modifier.background(androidx.compose.ui.graphics.lerp(tintA, Color.Black, 0.32f))
                    // verre liquide : juste une touche de couleur, le verre reste clair
                    else if (com.theo.remote.Features.flags.collectAsState().value.liquidGlass && !com.theo.remote.Features.flags.collectAsState().value.eco && android.os.Build.VERSION.SDK_INT >= 33) Modifier
                        .background(Brush.linearGradient(listOf(tintA.copy(alpha = 0.16f), tintB.copy(alpha = 0.22f))))
                        .background(Color.Black.copy(alpha = 0.10f))
                    else Modifier
                        .background(Brush.linearGradient(listOf(tintA.copy(alpha = 0.55f), tintB.copy(alpha = 0.65f))))
                        .background(Color.Black.copy(alpha = 0.22f))
                        .glass(shape, fill = 0.05f, edge = 0.14f),
                ),
        )
        if (com.theo.remote.Features.flags.collectAsState().value.miniProgress) MiniProgress(s, t.durationMs, Modifier.align(Alignment.BottomCenter))
        Row(
            Modifier.fillMaxSize().padding(start = if (contour || chord) 10.dp else 8.dp, end = if (contour || chord) 12.dp else 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // seuls la pochette et le titre suivent le doigt ; les boutons restent en place
            Row(
                Modifier.weight(1f).clipToBounds().graphicsLayer {
                    translationX = slide.value
                },
                verticalAlignment = Alignment.CenterVertically,
            ) {
            // le son d'à côté arrive sous ton doigt pendant que tu glisses
            val slideDir by remember { androidx.compose.runtime.derivedStateOf { kotlin.math.sign(slide.value) } }
            val peek = remember(slideDir, t.title, s.queue, s.activeQueueId) {
                if (slideDir == 0f) null else Player.peekAdjacent(next = slideDir < 0)
            }
            Box(Modifier.weight(1f)) {
            Row(
                Modifier.fillMaxWidth().graphicsLayer {
                    alpha = 1f - (kotlin.math.abs(slide.value) / miniW.toFloat()).coerceIn(0f, if (peek != null) 0.85f else 0.7f)
                },
                verticalAlignment = Alignment.CenterVertically,
            ) {
            Cover(
                bitmap = t.art, radius = if (contour) 12.dp else 8.dp,
                // on retient où est la pochette du mini-lecteur : le lecteur part d'ici en s'ouvrant
                modifier = Modifier.size(if (chord) 36.dp else 48.dp).onGloballyPositioned { CoverAnchor.mini = it.boundsInWindow() }
                    .diamondFrame(t.title, t.artist, 8.dp, glint = true),
            )
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                AnimatedContent(
                    targetState = shownTitle,
                    transitionSpec = { (slideInVertically(tween(140)) { it / 2 } + fadeIn(tween(140))) togetherWith (slideOutVertically(tween(110)) { -it / 2 } + fadeOut(tween(110))) },
                    label = "miniTitle",
                ) { title ->
                    Text(title, color = Txt, fontSize = 15.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.diamondText(t.title, t.artist).marqueeIf(givre || com.theo.remote.Features.flags.collectAsState().value.miniMarquee))
                }
                // lisible sur toutes les pochettes : plus clair, avec une ombre douce derrière
                val readable = com.theo.remote.Features.flags.collectAsState().value.miniContrast && subColor == Txt2
                Text(
                    subtitle, color = if (readable) Txt.copy(alpha = 0.82f) else subColor, fontSize = 12.sp, fontWeight = if (readable) FontWeight.SemiBold else FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    style = if (readable) androidx.compose.material3.LocalTextStyle.current.copy(shadow = androidx.compose.ui.graphics.Shadow(Color.Black.copy(alpha = 0.55f), blurRadius = 8f)) else androidx.compose.material3.LocalTextStyle.current,
                    // mauvaise version : un tap relance la bonne
                    modifier = if (s.launch?.status == Player.LaunchStatus.OtherVersion) Modifier.bounceClick { Player.retryVersion() } else Modifier,
                )
            }
            
            }
            if (peek != null) Row(
                Modifier.fillMaxWidth().graphicsLayer {
                    val w = size.width + 8.dp.toPx()
                    translationX = if (slide.value < 0) w else -w
                    alpha = (kotlin.math.abs(slide.value) / miniW.toFloat() * 2.2f).coerceIn(0f, 1f)
                },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Cover(model = peek.cover, radius = 8.dp, modifier = Modifier.size(48.dp))
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(peek.title, color = Txt, fontSize = 15.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(peek.artist, color = Txt2, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            }
}
            Box(
                Modifier.size(48.dp).clip(PillShape).bounceClick(pressedScale = 0.8f) { miniHaptic(); Player.playPause() },
                contentAlignment = Alignment.Center,
            ) {
                Crossfade(s.isPlaying, label = "miniPlay") { playing ->
                    Icon(
                        if (playing) HI.Pause else HI.Play,
                        contentDescription = if (playing) "Pause" else "Lecture",
                        tint = Txt,
                        modifier = Modifier.size(28.dp),
                    )
                }
            }
            AnimatedVisibility(
                visible = !compact,
                enter = fadeIn(tween(180)) + expandHorizontally(),
                exit = fadeOut(tween(120)) + shrinkHorizontally(),
            ) {
                Box(
                    Modifier.size(44.dp).clip(PillShape).bounceClick(pressedScale = 0.8f) { miniHaptic(); Player.next() },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(HI.Next, contentDescription = "Suivant", tint = Txt, modifier = Modifier.size(26.dp))
                }
            }
        }
    }
}

/** La ligne fine en bas du mini-lecteur : à part, pour que seule elle se redessine pendant la lecture. */
@Composable
private fun MiniProgress(s: Player.State, duration: Long, modifier: Modifier) {
    if (duration <= 0) return
    val pos = rememberLivePosition(s, intervalMs = 500)
    val target = (pos.toFloat() / duration).coerceIn(0f, 1f)
    val frac by androidx.compose.animation.core.animateFloatAsState(target, tween(500, easing = androidx.compose.animation.core.LinearEasing), label = "miniProg")
    Box(modifier.fillMaxWidth().padding(horizontal = 14.dp).height(2.dp).clip(PillShape).background(Color.White.copy(alpha = 0.12f))) {
        Box(Modifier.fillMaxHeight().fillMaxWidth(frac).clip(PillShape).background(Txt.copy(alpha = 0.85f)))
    }
}

// ---------------------------------------------------------------- navigation

/** Barre rétractée : l'onglet en cours dans une pastille de verre (la toucher fait revenir la barre). */
@Composable
private fun TabBubble(tab: Tab, backdrop: Backdrop, onTap: () -> Unit) {
    val icon = when (tab) {
        Tab.Home -> HI.Home
        Tab.Search -> HI.Search
        Tab.Library -> LibraryIcon
        Tab.Cards -> HI.Cards
        Tab.Stats -> HI.Stats
    }
    val shape = PillShape
    Box(
        Modifier.padding(start = 12.dp).size(56.dp)
            .studioShadow(16.dp, shape, ambientColor = Color.Black, spotColor = Color.Black)
            .clip(shape)
            .bounceClick(pressedScale = 0.88f, onClick = onTap),
        contentAlignment = Alignment.Center,
    ) {
        BackdropBlur(backdrop, shape, cornerRadius = 28.dp, modifier = Modifier.matchParentSize())
        Box(Modifier.matchParentSize().background(Color.Black.copy(alpha = 0.30f)).background(Color.White.copy(alpha = 0.12f)))
        Icon(icon, contentDescription = "Afficher la barre", tint = CoverTint.current() ?: Txt, modifier = Modifier.size(25.dp))
    }
}

@Composable
private fun BottomNav(tab: Tab, backdrop: Backdrop, onLong: (Tab) -> Unit = {}, onTab: (Tab) -> Unit) {
    val haptic = rememberHaptic()
    val tabs = listOf(
        Tab.Home to (HI.Home to "Accueil"),
        Tab.Search to (HI.Search to "Recherche"),
        Tab.Library to (LibraryIcon to "Biblio"),
    ) + run {
        val nf = com.theo.remote.Features.flags.collectAsState().value
        // mode simple : 3 onglets seulement
        if (nf.simpleMode || nf.threeTabs) emptyList()
        else listOf(if (nf.songCards) Tab.Cards to (HI.Cards to "Cartes") else Tab.Stats to (HI.Stats to "Stats"))
    }
    val shape = RoundPill
    val tint = CoverTint.current()
    // récompense « 5e onglet » : un raccourci de plus au bout de la barre
    com.theo.remote.Rewards.equipped.collectAsState().value
    val navFlags by com.theo.remote.Features.flags.collectAsState()
    val fifth = navFlags.rewards && com.theo.remote.Rewards.isOn("tab:fifth")
    // barre « bulle » façon iOS : une loupe en verre qui déborde de la barre et glisse d'un onglet à l'autre
    if (navFlags.navStyle == "chord") {
        // la recherche en dernier, au bout de la barre
        val order = tabs.filter { it.first != Tab.Search } + tabs.filter { it.first == Tab.Search }
        ChordNav(order.map { (t, il) -> ChordTab(il.first, il.second, t == tab, { onLong(t) }, { onTab(t) }) }, backdrop)
        return
    }
    if (navFlags.navStyle == "dock") { DockNav(tabs, tab, backdrop, onLong, onTab); return }
    if (navFlags.navStyle == "bulle") { BubbleNav(tabs, tab, backdrop, tint, onLong, onTab); return }
    val slots = tabs.size + if (fifth) 1 else 0
    Box(
        Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(start = 22.dp, end = 22.dp, top = 4.dp, bottom = 10.dp),
    ) {
        // capsule en verre flottante
        BoxWithConstraints(
            Modifier
                .fillMaxWidth()
                .height(66.dp)
                .studioShadow(20.dp, shape, ambientColor = Color.Black, spotColor = Color.Black)
                .clip(shape),
        ) {
            // flou de ce qui passe dessous + légère déformation sur les bords arrondis
            BackdropBlur(backdrop, shape, cornerRadius = 33.dp, modifier = Modifier.matchParentSize())
            val liquid = navFlags.liquidGlass && !navFlags.eco && android.os.Build.VERSION.SDK_INT >= 33
            // verre liquide : juste un léger voile pour lire les icônes ; sinon le verre habituel
            if (liquid) Box(Modifier.matchParentSize().background(Color.Black.copy(alpha = 0.12f)))
            else Box(Modifier.matchParentSize().background(Ink.copy(alpha = 0.32f)).glass(shape, fill = 0.16f, edge = 0.14f))
            val fullW = maxWidth
            Box(Modifier.fillMaxSize().padding(6.dp)) {
            val itemW = (fullW - 12.dp) / slots
            val index = tabs.indexOfFirst { it.first == tab }.coerceAtLeast(0)
            val target = itemW * index
            if (liquid) {
                // verre liquide : la pastille est une goutte-loupe qui grossit ce qui est dessous,
                // s'étire pendant qu'elle glisse et rebondit un peu en arrivant
                val x by animateDpAsState(target, spring(dampingRatio = 0.62f, stiffness = 380f), label = "pill")
                val stretch = (kotlin.math.abs((target - x).value) / itemW.value).coerceIn(0f, 1f)
                val w = itemW * (1f + 0.45f * stretch)
                val hScale = 1f - 0.18f * stretch
                Box(
                    Modifier
                        .offset(x = x - (w - itemW) / 2)
                        .width(w)
                        .fillMaxHeight()
                        .graphicsLayer { scaleY = hScale },
                ) {
                    LiquidGlass(
                        backdrop, shape, cornerRadius = 27.dp, modifier = Modifier.matchParentSize(),
                        blur = 0.dp, depth = 14.dp, refraction = 9.dp, chroma = 0.3f, zoom = 1.22f, spec = 1.2f,
                    )
                    Box(Modifier.matchParentSize().clip(shape).background((tint ?: Color.White).copy(alpha = 0.10f)))
                }
            } else {
                // la pastille glisse simplement, sans rebond ni déformation
                val x by animateDpAsState(target, spring(dampingRatio = 1f, stiffness = 520f), label = "pill")
                Box(
                    Modifier
                        .offset(x = x)
                        .width(itemW)
                        .fillMaxHeight()
                        .clip(shape)
                        .background(tint?.copy(alpha = 0.22f) ?: Color.White.copy(alpha = 0.16f)),
                )
            }

            Row(Modifier.fillMaxSize()) {
                tabs.forEach { (t, iconLabel) ->
                    val active = t == tab
                    val c by animateColorAsState(if (active) (tint ?: Txt) else Txt2, tween(220), label = "navTint")
                    val sc by animateFloatAsState(if (active) 1.1f else 1f, SnappySpring, label = "navScale")
                    Box(
                        Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(shape)
                            .bounceClick(pressedScale = 0.85f, onLongClick = { onLong(t) }) { if (t != tab) haptic(); onTab(t) },
                        contentAlignment = Alignment.Center,
                    ) {
                        if (com.theo.remote.Features.flags.collectAsState().value.tabLabels) {
                            // noms sous les icônes (Personnaliser)
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(iconLabel.first, contentDescription = null, tint = c, modifier = Modifier.size(23.dp).graphicsLayer { scaleX = sc; scaleY = sc })
                                Text(iconLabel.second, color = c, fontSize = 10.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                            }
                        } else Icon(
                            iconLabel.first,
                            contentDescription = iconLabel.second,
                            tint = c,
                            modifier = Modifier.size(27.dp).graphicsLayer { scaleX = sc; scaleY = sc },
                        )
                    }
                }
                if (fifth) {
                    val (icon, label, kind) = when (com.theo.remote.Rewards.fifthTab()) {
                        "blind" -> Triple(Icons.Rounded.Quiz, "Blind test", Panels.Kind.BlindTest)
                        "tools" -> Triple(Icons.Rounded.Build, "Outils", Panels.Kind.Tools)
                        else -> Triple(HI.Folder, "Fichiers locaux", Panels.Kind.Local)
                    }
                    Box(
                        Modifier.weight(1f).fillMaxHeight().clip(shape)
                            .bounceClick(pressedScale = 0.85f) { haptic(); Panels.show(kind) },
                        contentAlignment = Alignment.Center,
                    ) { Icon(icon, contentDescription = label, tint = Txt2, modifier = Modifier.size(25.dp)) }
                }
            }
            } // fin de la zone intérieure (marge de 6 dp)
        }
    }
}

/** Verre dépoli du Dock (même recette que l'appli Photos) : flou de 28 dp, voile gris très sombre, liseré clair en dégradé. */
@Composable
private fun DockFrost(backdrop: Backdrop, shape: androidx.compose.ui.graphics.Shape, corner: androidx.compose.ui.unit.Dp) {
    Box(Modifier.fillMaxSize()) {
        BackdropBlur(backdrop, shape, cornerRadius = corner, modifier = Modifier.matchParentSize(), blur = 28.dp)
        Box(
            Modifier.matchParentSize().clip(shape).background(Color(0x9E18181C))
                .border(1.dp, Brush.verticalGradient(listOf(Color(0x47FFFFFF), Color(0x12FFFFFF))), shape),
        )
    }
}

/**
 * Barre « Dock » : une capsule gris foncé au fin liseré avec les onglets (l'onglet ouvert dans un galet plus clair,
 * icône verte), et la recherche à part dans un rond à droite.
 */
@Composable
private fun DockNav(
    tabs: List<Pair<Tab, Pair<androidx.compose.ui.graphics.vector.ImageVector, String>>>,
    tab: Tab,
    backdrop: Backdrop,
    onLong: (Tab) -> Unit,
    onTab: (Tab) -> Unit,
) {
    val haptic = rememberHaptic()
    val nf = com.theo.remote.Features.flags.collectAsState().value
    // verre dépoli comme la barre de l'appli Photos : gros flou, voile sombre, liseré clair en dégradé ; sinon gris foncé uni
    val liquid = !nf.eco
    val main = tabs.filter { it.first != Tab.Search }
    val search = tabs.firstOrNull { it.first == Tab.Search }
    val labels = com.theo.remote.Features.flags.collectAsState().value.tabLabels
    val barH = 64.dp
    Row(
        Modifier.fillMaxWidth().navigationBarsPadding().padding(start = 14.dp, end = 14.dp, top = 4.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // la barre (verre + onglets), et la loupe de verre qui suit le doigt quand on glisse dessus
        val navLayer = rememberBackdrop()
        val lens = rememberNavLens()
        val mainNow by androidx.compose.runtime.rememberUpdatedState(main)
        val tabNow by androidx.compose.runtime.rememberUpdatedState(tab)
        BoxWithConstraints(Modifier.weight(1f).height(barH)) {
            val dens = androidx.compose.ui.platform.LocalDensity.current
            val itemW = (maxWidth - 12.dp) / main.size.coerceAtLeast(1)
            val itemPx = with(dens) { itemW.toPx() }
            val itemPxNow by androidx.compose.runtime.rememberUpdatedState(itemPx)
            val padPx = with(dens) { 6.dp.toPx() }
            Box(
                Modifier.matchParentSize()
                    .studioShadow(16.dp, RoundPill, ambientColor = Color.Black, spotColor = Color.Black)
                    .pointerInput(Unit) {
                        navLensGestures(
                            lens = lens, slots = { mainNow.size }, slotPx = { itemPxNow }, startPx = { padPx },
                            onTick = { haptic() },
                            onLong = { i -> mainNow.getOrNull(i)?.let { onLong(it.first) } },
                            onPick = { i -> mainNow.getOrNull(i)?.let { if (it.first != tabNow) haptic(); onTab(it.first) } },
                        )
                    },
            ) {
            Box(Modifier.matchParentSize().clip(RoundPill)) {
            if (liquid) {
                DockFrost(backdrop, RoundPill, barH / 2)
            } else Box(Modifier.matchParentSize().background(DockCard).border(1.dp, DockLine, RoundPill))
            Box(Modifier.fillMaxSize().backdropSource(navLayer).padding(6.dp)) {
            val index = main.indexOfFirst { it.first == tab }
            val x by animateDpAsState(itemW * index.coerceAtLeast(0), spring(dampingRatio = 0.7f, stiffness = 320f), label = "dockPill")
            val pillA by animateFloatAsState(if (index >= 0) 1f else 0f, tween(180), label = "dockPillA")
            Box(Modifier.offset(x = x).width(itemW).fillMaxHeight().graphicsLayer { alpha = pillA * (1f - lens.shown.value.coerceIn(0f, 1f)) }.clip(RoundPill).background(if (liquid) Color(0x29FFFFFF) else DockCard2)
                .then(if (liquid) Modifier.border(1.dp, Brush.verticalGradient(listOf(Color(0x55FFFFFF), Color(0x08FFFFFF))), RoundPill) else Modifier))
            Row(Modifier.fillMaxSize()) {
                main.forEach { (t, iconLabel) ->
                    val active = t == tab
                    val c by animateColorAsState(if (active) Ok else Color(0xFFC9C9D0), tween(200), label = "dockTint")
                    Box(
                        Modifier.weight(1f).fillMaxHeight(),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (labels) Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(iconLabel.first, contentDescription = null, tint = c, modifier = Modifier.size(24.dp))
                            Text(iconLabel.second, color = c, fontSize = 10.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                        } else Icon(iconLabel.first, contentDescription = iconLabel.second, tint = c, modifier = Modifier.size(27.dp))
                    }
                }
            }
            }
            }
            }
            NavLensView(lens, backdrop, navLayer, barH, calm = false)
        }
        if (search != null) {
            Spacer(Modifier.width(12.dp))
            val active = tab == Tab.Search
            val c by animateColorAsState(if (active) Ok else Txt, tween(200), label = "dockSearch")
            Box(
                Modifier.size(barH)
                    .studioShadow(16.dp, androidx.compose.foundation.shape.CircleShape, ambientColor = Color.Black, spotColor = Color.Black)
                    .clip(androidx.compose.foundation.shape.CircleShape)
                    .bounceClick(pressedScale = 0.88f, onLongClick = { onLong(Tab.Search) }) { if (!active) haptic(); onTab(Tab.Search) },
                contentAlignment = Alignment.Center,
            ) {
                if (liquid) {
                    DockFrost(backdrop, androidx.compose.foundation.shape.CircleShape, barH / 2)
                } else Box(Modifier.matchParentSize().background(DockCard).border(1.dp, DockLine, androidx.compose.foundation.shape.CircleShape))
                Icon(search.second.first, contentDescription = search.second.second, tint = c, modifier = Modifier.size(27.dp))
            }
        }
    }
}

/**
 * Barre d'onglets « bulle » (inspirée d'iOS 26) : une capsule de verre, et par-dessus une loupe en verre
 * un peu plus haute que la barre. Elle glisse vers l'onglet touché en s'étirant, grossit et colore
 * les icônes qu'elle survole. On peut aussi la faire glisser au doigt d'un onglet à l'autre.
 */
@Composable
private fun BubbleNav(
    tabs: List<Pair<Tab, Pair<androidx.compose.ui.graphics.vector.ImageVector, String>>>,
    tab: Tab,
    backdrop: Backdrop,
    tint: Color?,
    onLong: (Tab) -> Unit,
    onTab: (Tab) -> Unit,
) {
    val haptic = rememberHaptic()
    val density = androidx.compose.ui.platform.LocalDensity.current
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val shape = RoundPill
    // capsule compacte et centrée : la largeur suit le nombre d'onglets
    val itemW = 62.dp
    val pad = 6.dp
    val barH = 60.dp
    val itemPx = with(density) { itemW.toPx() }
    val padPx = with(density) { pad.toPx() }
    val index = tabs.indexOfFirst { it.first == tab }.coerceAtLeast(0)
    val targetPx = itemPx * index
    val lensX = remember { androidx.compose.animation.core.Animatable(targetPx) }
    var dragging by remember { mutableStateOf(false) }
    LaunchedEffect(targetPx, dragging) {
        if (!dragging) lensX.animateTo(targetPx, spring(dampingRatio = 0.72f, stiffness = 420f))
    }
    val pressed by animateFloatAsState(if (dragging) 1f else 0f, spring(dampingRatio = 0.7f, stiffness = 500f), label = "lensPress")
    // la pastille s'allonge un peu pendant qu'elle glisse
    val stretch = (kotlin.math.abs(lensX.velocity) / (itemPx * 9f)).coerceIn(0f, 1f)

    Box(
        Modifier.fillMaxWidth().navigationBarsPadding().padding(top = 4.dp, bottom = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .width(itemW * tabs.size + pad * 2)
                .height(barH)
                .studioShadow(20.dp, shape, ambientColor = Color.Black, spotColor = Color.Black)
                .clip(shape),
        ) {
            // la barre : verre sombre, sans liseré
            BackdropBlur(backdrop, shape, cornerRadius = barH / 2, modifier = Modifier.matchParentSize())
            Box(
                if (com.theo.remote.Features.flags.collectAsState().value.refonte)
                    // verre dépoli : le flou dessous, assombri, puis un voile clair (pas de liseré)
                    Modifier.matchParentSize().background(Color.Black.copy(alpha = 0.30f)).background(Color.White.copy(alpha = 0.12f))
                else Modifier.matchParentSize().background(Color(0xFF15161A).copy(alpha = 0.72f)),
            )

            // la pastille de l'onglet actif : un galet clair, à l'intérieur de la barre
            val w = itemW * (1f + 0.30f * stretch + 0.06f * pressed)
            val xDp = with(density) { (lensX.value + padPx).toDp() }
            Box(
                Modifier
                    .align(Alignment.CenterStart)
                    .offset(x = xDp - (w - itemW) / 2)
                    .width(w)
                    .height(barH - pad * 2)
                    .clip(shape)
                    .background(Color.White.copy(alpha = 0.14f + 0.04f * pressed)),
            )

            // les icônes ; on peut aussi glisser le doigt d'un onglet à l'autre
            Row(
                Modifier
                    .fillMaxSize()
                    .padding(horizontal = pad)
                    .pointerInput(tabs.size, itemPx) {
                        detectHorizontalDragGestures(
                            onDragStart = { o ->
                                dragging = true
                                scope.launch { lensX.snapTo((o.x - itemPx / 2).coerceIn(0f, itemPx * (tabs.size - 1))) }
                            },
                            onDragEnd = {
                                val i = ((lensX.value + itemPx / 2) / itemPx).toInt().coerceIn(0, tabs.size - 1)
                                dragging = false
                                if (tabs[i].first != tab) { haptic(); onTab(tabs[i].first) }
                            },
                            onDragCancel = { dragging = false },
                        ) { change, dx ->
                            change.consume()
                            scope.launch { lensX.snapTo((lensX.value + dx).coerceIn(0f, itemPx * (tabs.size - 1))) }
                        }
                    },
            ) {
                tabs.forEachIndexed { i, (t, iconLabel) ->
                    val d = kotlin.math.abs(lensX.value - itemPx * i)
                    val p = (1f - d / itemPx).coerceIn(0f, 1f)
                    val c = androidx.compose.ui.graphics.lerp(Txt.copy(alpha = 0.78f), tint ?: Txt, p)
                    Box(
                        Modifier
                            .width(itemW)
                            .fillMaxHeight()
                            .bounceClick(pressedScale = 0.9f, onLongClick = { onLong(t) }) { if (t != tab) haptic(); onTab(t) },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(iconLabel.first, contentDescription = iconLabel.second, tint = c, modifier = Modifier.size(26.dp).graphicsLayer { val sc = 1f + 0.06f * p; scaleX = sc; scaleY = sc })
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------- états « pas prêt »

@Composable
fun SetupCard(s: Player.State) {
    val ctx = LocalContext.current
    if (s.hasPermission && s.connected) return
    val shape = Rounded(22)
    Column(Modifier.fillMaxWidth().glass(shape).padding(18.dp)) {
        if (!s.hasPermission) {
            Text("Une autorisation à donner", color = Txt, fontSize = 17.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(6.dp))
            Text(
                "Pour piloter Spotify, Android demande l'accès aux notifications. Active Hush dans la liste, puis reviens.",
                color = Txt2, fontSize = 13.sp, lineHeight = 20.sp,
            )
            Spacer(Modifier.height(16.dp))
            PillButton("Ouvrir les réglages") {
                ctx.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }
        } else {
            Text("Spotify ne joue rien", color = Txt, fontSize = 17.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(6.dp))
            Text(
                "Lance un son dans Spotify une fois (même en pause ensuite) : Hush s'y branche tout seul.",
                color = Txt2, fontSize = 13.sp, lineHeight = 20.sp,
            )
            Spacer(Modifier.height(16.dp))
            PillButton("Ouvrir Spotify") { Player.openSpotify(ctx) }
        }
    }
}

@Composable
fun PillButton(label: String, filled: Boolean = true, onClick: () -> Unit) {
    val shape = BtnShape
    val tint = CoverTint.current()
    Box(
        Modifier
            .clip(shape)
            .then(
                if (dockOn) { if (filled) Modifier.background(Ok) else Modifier.background(Color.Black).border(1.dp, DockLine, shape) }
                else Modifier.background(if (filled) (tint ?: Txt) else Color.White.copy(alpha = 0.08f))
            )
            .bounceClick(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 11.dp),
    ) {
        Text(label, color = if (filled) (if (dockOn) Color.Black else Ink) else Txt, fontSize = 15.sp, fontWeight = FontWeight.Bold)
    }
}


/** Lecture/pause « stabilisée » : ignore les micro-pauses de Spotify (chargement, changement de son). */
@Composable
fun rememberSteadyPlaying(playing: Boolean): Boolean {
    var shown by remember { mutableStateOf(playing) }
    LaunchedEffect(playing) {
        // le petit délai évite que l'icône clignote entre deux sons, mais pas quand c'est toi qui appuies
        if (!playing && !Player.justToggled()) delay(250)
        shown = playing
    }
    return shown
}


/** Icône Biblio au trait : deux tranches droites + une penchée (comme des disques rangés). */
private val LibraryIcon: ImageVector by lazy {
    ImageVector.Builder(
        name = "HushLibrary",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    ).apply {
        val stroke = androidx.compose.ui.graphics.SolidColor(Color.White)
        fun line(x1: Float, y1: Float, x2: Float, y2: Float) = addPath(
            pathData = androidx.compose.ui.graphics.vector.PathParser().parsePathString("M$x1,${y1}L$x2,$y2").toNodes(),
            stroke = stroke,
            strokeLineWidth = 2.2f,
            strokeLineCap = androidx.compose.ui.graphics.StrokeCap.Round,
        )
        line(5f, 4f, 5f, 20f)
        line(9.5f, 4f, 9.5f, 20f)
        line(14f, 4.6f, 19.2f, 19.4f)
    }.build()
}


/** Thème selon l'heure : un voile de couleur discret (aube rosée, soir doré, nuit bleutée). */
@Composable
fun TimeTint() {
    val f by com.theo.remote.Features.flags.collectAsState()
    var hour by remember { mutableStateOf(java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY)) }
    LaunchedEffect(Unit) {
        while (true) {
            kotlinx.coroutines.delay(60_000)
            hour = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY)
        }
    }
    val target = when {
        !f.timeTheme -> Color.Transparent
        hour in 6..8 -> Color(0xFFFF9A8B).copy(alpha = 0.08f)   // matin
        hour in 17..20 -> Color(0xFFFF8A3D).copy(alpha = 0.10f) // fin de journée
        hour >= 21 || hour < 6 -> Color(0xFF0A1440).copy(alpha = 0.32f) // nuit : plus sombre et bleuté
        else -> Color.Transparent
    }
    val c by androidx.compose.animation.animateColorAsState(target, tween(1500), label = "timeTint")
    if (c.alpha > 0.005f) Box(Modifier.fillMaxSize().background(c))
}

/** Où se trouve la pochette du mini-lecteur à l'écran (point de départ de l'ouverture du lecteur). */
object CoverAnchor {
    var mini: androidx.compose.ui.geometry.Rect? = null
}

/** Bandeau du bas (Annuler, mise à jour) : un texte et un bouton. */
@Composable
private fun BottomBar(text: String, action: String?, onClose: (() -> Unit)? = null, onAction: () -> Unit) {
    Row(
        Modifier
            .padding(horizontal = 16.dp, vertical = 6.dp)
            .clip(PillShape)
            .background(Txt)
            .padding(start = 16.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text, color = Ink, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
        if (action != null) {
            Spacer(Modifier.width(10.dp))
            Text(
                action, color = Txt, fontSize = 13.sp, fontWeight = Wt.ExtraBold,
                modifier = Modifier.clip(PillShape).background(Ink).clickable(onClick = onAction).padding(horizontal = 16.dp, vertical = 8.dp),
            )
        }
        if (onClose != null) {
            Spacer(Modifier.width(4.dp))
            Text(
                "Plus tard", color = Ink.copy(alpha = 0.7f), fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
                modifier = Modifier.clip(PillShape).clickable(onClick = onClose).padding(horizontal = 12.dp, vertical = 8.dp),
            )
        }
    }
}


/**
 * Un retour prédictif : suit le geste (progression 0 → 1), fait le retour si on lâche,
 * et remet la page en place en douceur si on annule.
 */
@Composable
private fun PredictiveBack(
    enabled: Boolean,
    which: String,
    prog: androidx.compose.animation.core.Animatable<Float, androidx.compose.animation.core.AnimationVector1D>,
    onEdge: (Int) -> Unit,
    onTarget: (String?) -> Unit,
    scope: kotlinx.coroutines.CoroutineScope,
    onBack: () -> Unit,
) {
    androidx.activity.compose.PredictiveBackHandler(enabled) { events ->
        onTarget(which)
        try {
            events.collect { e -> onEdge(e.swipeEdge); prog.snapTo(e.progress) }
            onBack()
            // la page part avec son animation de sortie, puis tout revient à zéro
            scope.launch { kotlinx.coroutines.delay(340); prog.snapTo(0f); onTarget(null) }
        } catch (c: kotlinx.coroutines.CancellationException) {
            scope.launch { prog.animateTo(0f, spring(dampingRatio = 0.8f, stiffness = 420f)); onTarget(null) }
            throw c
        }
    }
}
