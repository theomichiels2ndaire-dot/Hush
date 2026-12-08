package com.theo.remote.ui

import com.theo.remote.addToQueue
import com.theo.remote.play
import com.theo.remote.playArtist
import com.theo.remote.playTitle

import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.horizontalScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.History as HistoryIcon
import androidx.compose.runtime.collectAsState
import com.theo.remote.History
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.theo.remote.MusicApi
import com.theo.remote.Player
import kotlinx.coroutines.launch

// gardés en mémoire quand on change d'onglet
private var lastResults: List<MusicApi.Result> = emptyList()
private var lastArtists: List<MusicApi.Artist> = emptyList()
private var lastAlbums: List<MusicApi.Album> = emptyList()
private var lastPlaylists: List<MusicApi.Playlist> = emptyList()
private var lastLyrics: List<com.theo.remote.Lyrics.Match> = emptyList()

/** Dernières recherches gardées en mémoire : revenir en arrière (effacer une lettre) est instantané. */
private val searchCache = object : LinkedHashMap<String, MusicApi.SearchAll>(32, 0.75f, true) {
    override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, MusicApi.SearchAll>?) = size > 30
}

/** Oublie la dernière recherche : en revenant sur l'onglet, on retombe sur l'historique. */
internal fun resetSearch() { lastResults = emptyList(); lastArtists = emptyList(); lastAlbums = emptyList(); lastPlaylists = emptyList(); lastLyrics = emptyList() }

@Composable
fun SearchScreen(s: Player.State) {
    var query by rememberSaveable { mutableStateOf("") }
    var results by remember { mutableStateOf(lastResults) }
    var artists by remember { mutableStateOf(lastArtists) }
    var albums by remember { mutableStateOf(lastAlbums) }
    var foundPls by remember { mutableStateOf(lastPlaylists) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var searched by remember { mutableStateOf(lastResults.isNotEmpty()) }
    var lyricHits by remember { mutableStateOf(lastLyrics) }
    var lyricLoading by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val keyboard = LocalSoftwareKeyboardController.current
    val pastSearches by History.searches.collectAsState()
    val pastTracks by History.searchTracks.collectAsState()

    val sctx = LocalContext.current
    LaunchedEffect(Unit) { SearchPicks.init(sctx) }
    val picks by SearchPicks.list.collectAsState()
    fun playFromSearch(r: MusicApi.Result) {
        History.addSearchTrack(r)
        SearchPicks.track(r)
        Player.play(r)
    }

    var autoPlay by remember { mutableStateOf(false) }
    var filterKind by rememberSaveable { mutableStateOf(0) } // 0 tout, 1 sons, 2 local
    val localAll by com.theo.remote.LocalMusic.tracks.collectAsState()
    val localHits = remember(localAll, query, searched) {
        val q = query.trim()
        if (q.length < 2 || !searched) emptyList()
        else if (com.theo.remote.Features.flags.value.unifiedLibrary)
            // bibliothèque unifiée : tes fichiers sont cherchés comme Spotify, fautes de frappe comprises
            localAll.asSequence().map { it to com.theo.remote.Fuzzy.score(q, it.title + " " + it.artist + " " + it.album) }
                .filter { it.second > 0 }.sortedByDescending { it.second }.map { it.first }.take(20).toList()
        else localAll.filter { it.title.contains(q, true) || it.artist.contains(q, true) || it.album.contains(q, true) }.take(20)
    }
    val nowLocal by com.theo.remote.LocalPlayer.now.collectAsState()
    val smart = com.theo.remote.Features.flags.collectAsState().value.smartSearch
    val heard by History.entries.collectAsState()
    // tes sons déjà écoutés : affichés dès la première lettre, sans attendre Internet (fautes tolérées)
    val instant = remember(query, heard, smart) {
        val q = query.trim()
        if (!smart || q.isEmpty()) emptyList()
        else heard.asSequence()
            .map { it to com.theo.remote.Fuzzy.score(q, it.title + " " + it.artist) }
            .filter { it.second > 0 }
            .sortedWith(compareByDescending<Pair<History.Entry, Int>> { it.second }.thenByDescending { it.first.plays.size })
            .take(4).map { it.first }.toList()
    }
    /** « drak » → on a cherché « drake » à la place (et on le dit). */
    var correctedFrom by remember { mutableStateOf<String?>(null) }
    var correctedTo by remember { mutableStateOf<String?>(null) }

    var searchJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }
    var lastRun by remember { mutableStateOf("") }
    /** live = lancée toute seule pendant la frappe : on garde le clavier et on n'encombre pas l'historique. */
    fun run(live: Boolean = false) {
        val q = query.trim()
        if (q.isEmpty() || (loading && !live)) return
        if (live && q == lastRun) return
        lastRun = q
        if (!live) {
            keyboard?.hide()
            History.addSearch(q)
        }
        // pendant la frappe on laisse les anciens résultats affichés (pas de clignotement)
        loading = !live || results.isEmpty()
        error = null
        lyricHits = emptyList()
        lastLyrics = emptyList()
        // une phrase (3 mots ou plus) : on cherche aussi dans les paroles (seulement quand tu valides)
        if (!live && q.split(Regex("\\s+")).size >= 3) {
            lyricLoading = true
            scope.launch {
                lyricHits = runCatching { com.theo.remote.Lyrics.searchByLyrics(q) }.getOrDefault(emptyList())
                lastLyrics = lyricHits
                lyricLoading = false
            }
        }
        searchJob?.cancel()
        correctedFrom = null; correctedTo = null
        searchCache[q.lowercase()]?.let { hit ->
            results = hit.tracks; artists = hit.artists; albums = hit.albums; foundPls = hit.playlists
            lastResults = results; lastArtists = artists; lastAlbums = albums; lastPlaylists = foundPls
            searched = true; loading = false
            if (autoPlay) { results.firstOrNull()?.let { playFromSearch(it) }; autoPlay = false }
            return
        }
        searchJob = scope.launch {
            try {
                var all = MusicApi.searchAll(q)
                if (query.trim() != q) { loading = false; return@launch } // tu as continué à taper : résultat périmé
                // faute de frappe sur un nom que tu écoutes (« drak ») : on cherche le bon nom
                if (smart) {
                    val vocab = heard.asSequence().flatMap { sequenceOf(it.artist, it.title) }.take(4000).toList()
                    val fixed = com.theo.remote.Fuzzy.correct(q, vocab)
                    val exactArtist = all.artists.any { com.theo.remote.Fuzzy.norm(it.name) == com.theo.remote.Fuzzy.norm(q) }
                    // Spotify a déjà trouvé ce que tu as tapé (titre ou artiste qui correspond) : on ne corrige rien
                    val goodHit = all.tracks.take(5).any { com.theo.remote.Fuzzy.score(q, it.fullTitle + " " + it.artistLine) >= 80 } ||
                        all.artists.take(3).any { com.theo.remote.Fuzzy.score(q, it.name) >= 80 }
                    if (fixed != null && !exactArtist && !goodHit) {
                        val better = runCatching { MusicApi.searchAll(fixed) }.getOrNull()
                        if (query.trim() != q) { loading = false; return@launch }
                        if (better != null && (better.tracks.isNotEmpty() || better.artists.isNotEmpty())) {
                            all = better; correctedFrom = q; correctedTo = fixed
                        }
                    }
                }
                searchCache[q.lowercase()] = all
                results = all.tracks
                artists = all.artists
                albums = all.albums
                foundPls = all.playlists
                lastResults = results
                lastArtists = artists
                lastAlbums = albums
                lastPlaylists = foundPls
                // « mets du Jok'Air » à la voix : on lance directement le meilleur résultat
                if (autoPlay) results.firstOrNull()?.let { playFromSearch(it) }
                autoPlay = false
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                error = netError(e)
                results = emptyList()
                artists = emptyList()
            }
            searched = true
            loading = false
        }
    }

    // résultats pendant que tu tapes (option des Réglages) : on attend une petite pause dans la frappe
    val liveOn = com.theo.remote.Features.flags.collectAsState().value.liveSearch
    LaunchedEffect(query, liveOn) {
        if (!liveOn) return@LaunchedEffect
        if (query.trim().length < 2) return@LaunchedEffect
        kotlinx.coroutines.delay(150)
        run(live = true)
    }

    // recherche vocale (option activable dans les Réglages)
    val features by com.theo.remote.Features.flags.collectAsState()
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val voice = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.StartActivityForResult(),
    ) { res ->
        val said = res.data?.getStringArrayListExtra(android.speech.RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()?.trim().orEmpty()
        if (said.isNotBlank()) {
            val (q, play) = parseVoice(said)
            query = q
            autoPlay = play
            run()
        }
    }
    fun listen() {
        val i = android.content.Intent(android.speech.RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
            .putExtra(android.speech.RecognizerIntent.EXTRA_LANGUAGE_MODEL, android.speech.RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            .putExtra(android.speech.RecognizerIntent.EXTRA_LANGUAGE, "fr-FR")
            .putExtra(android.speech.RecognizerIntent.EXTRA_PROMPT, "Dis un son ou un artiste… (mets du Jok'Air)")
        runCatching { voice.launch(i) }.onFailure { Player.showToast("Pas de reconnaissance vocale sur ce téléphone") }
    }

    val searchList = androidx.compose.foundation.lazy.rememberLazyListState()
    val searchScrolled by remember { androidx.compose.runtime.derivedStateOf { searchList.firstVisibleItemIndex > 0 || searchList.firstVisibleItemScrollOffset > 140 } }
    if (com.theo.remote.Features.flags.collectAsState().value.refonte) CollapsingTitle("Recherche", "Search", searchScrolled)
    LaunchedEffect(Unit) { NavEvents.reselect.collect { if (it == "Search") searchList.animateScrollToItem(0) } }
    // appui long sur l'onglet Recherche : on écoute direct
    LaunchedEffect(Unit) { NavEvents.voice.collect { if (features.voice) listen() } }
    val scrolledPast by androidx.compose.runtime.remember { androidx.compose.runtime.derivedStateOf { searchList.firstVisibleItemIndex > 0 || searchList.firstVisibleItemScrollOffset > 140 } }
    Box(Modifier.fillMaxSize()) {
    LazyColumn(
        Modifier.fillMaxSize().statusBarsPadding(),
        state = searchList,
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 190.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        item {
            val refonte = com.theo.remote.Features.flags.collectAsState().value.refonte
            Text("Recherche", color = Txt, fontSize = 34.sp, lineHeight = 40.sp, fontWeight = if (refonte) FontWeight.ExtraBold else FontWeight.Black, letterSpacing = (-0.7).sp)
            Spacer(Modifier.height(if (refonte) 18.dp else 16.dp))
            SearchField(query, { query = it }, onSearch = { run() }, onMic = if (features.voice) ({ listen() }) else null, onClear = {
                query = ""
                results = emptyList()
                lastResults = emptyList()
                lyricHits = emptyList()
                lastLyrics = emptyList()
                searched = false
            })
            Spacer(Modifier.height(16.dp))
            if (searched && (results.isNotEmpty() || artists.isNotEmpty() || albums.isNotEmpty() || foundPls.isNotEmpty() || localHits.isNotEmpty())) {
                // filtres façon Spotify (les numéros restent ceux d'avant : 0 tout, 1 titres, 2 local)
                val chips = buildList {
                    add(0 to "Tout")
                    if (results.isNotEmpty()) add(1 to "Titres")
                    if (artists.isNotEmpty()) add(3 to "Artistes")
                    if (albums.isNotEmpty()) add(4 to "Albums")
                    if (foundPls.isNotEmpty()) add(5 to "Playlists")
                    if (localAll.isNotEmpty() && localHits.isNotEmpty()) add(2 to "Local")
                }
                Row(Modifier.horizontalScroll(androidx.compose.foundation.rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    chips.forEach { (i, label) ->
                        val on = filterKind == i
                        val shape = if (refonte) PillShape else BtnShape
                        Box(
                            Modifier.clip(shape).then(if (on) Modifier.background(Txt) else if (refonte) Modifier.background(R6.Field) else Modifier.glass(shape, fill = 0.08f, edge = 0.16f))
                                .bounceClick { filterKind = i }.padding(horizontal = if (refonte) 14.dp else 16.dp, vertical = 8.dp),
                        ) { Text(label, color = if (on) Ink else Txt, fontSize = 14.sp, fontWeight = if (refonte) (if (on) FontWeight.SemiBold else FontWeight.Medium) else FontWeight.ExtraBold) }
                    }
                }
                Spacer(Modifier.height(12.dp))
            }
        }

        // historique : visible tant qu'aucune recherche n'est affichée
        val showHistory = !loading && results.isEmpty() && !searched && error == null && instant.isEmpty()
        if (showHistory && (pastSearches.isNotEmpty() || pastTracks.isNotEmpty() || picks.isNotEmpty())) {
            item(key = "histHeader") {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Récents", color = Txt, fontSize = 17.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.weight(1f))
                    Text(
                        "Tout effacer",
                        color = Txt2, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.clip(RoundedCornerShape(8.dp)).bounceClick(pressedScale = 0.95f) { History.clearSearchHistory(); SearchPicks.clear() }
                            .padding(horizontal = 6.dp, vertical = 6.dp),
                    )
                }
                Spacer(Modifier.height(8.dp))
            }
            // récents façon Spotify : sons, artistes, albums et playlists mélangés (appui long = retirer)
            if (picks.isNotEmpty() || pastTracks.isNotEmpty()) {
                item(key = "histCovers") {
                    val openD = LocalOpenDetail.current
                    androidx.compose.foundation.lazy.LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        if (picks.isNotEmpty()) items(picks, key = { "pk-" + it.key }) { p ->
                            val tr = if (p.kind == SearchPicks.Kind.Track) pastTracks.firstOrNull { it.id == p.id } else null
                            if (tr != null) RecentCover(tr, playing = isCurrent(s, tr), modifier = Modifier.animateItem(), onRemove = { SearchPicks.remove(p) }) { playFromSearch(tr) }
                            else if (p.kind != SearchPicks.Kind.Track) RecentPick(p, Modifier.animateItem()) {
                                when (p.kind) {
                                    SearchPicks.Kind.Artist -> openD(Detail.ArtistRef(SearchPicks.asArtist(p)))
                                    SearchPicks.Kind.Album -> openD(Detail.AlbumRef(SearchPicks.asAlbum(p)))
                                    SearchPicks.Kind.Playlist -> NavEvents.openPlaylist(SearchPicks.asPlaylist(p))
                                    else -> {}
                                }
                            }
                        } else items(pastTracks, key = { "hc-" + it.id }) { r ->
                            RecentCover(r, playing = isCurrent(s, r), modifier = Modifier.animateItem()) { playFromSearch(r) }
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                }
            } else if (pastSearches.isNotEmpty()) {
                // pas encore de son lancé depuis la recherche : on garde tes derniers mots tapés
                item(key = "histQueries") {
                    androidx.compose.foundation.lazy.LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(pastSearches, key = { it }) { q ->
                            Row(
                                Modifier
                                    .animateItem()
                                    .glass(PillShape, fill = 0.08f, edge = 0.14f)
                                    .bounceClick(pressedScale = 0.95f) { query = q; run() }
                                    .padding(start = 14.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(Icons.Rounded.HistoryIcon, contentDescription = null, tint = Txt2, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(q, color = Txt, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                                Box(
                                    Modifier.size(36.dp).clip(PillShape).bounceClick(pressedScale = 0.8f) { History.removeSearch(q) },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(HI.Close, contentDescription = "Retirer $q", tint = Txt2, modifier = Modifier.size(14.dp))
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                }
            }
        }

        // recherche corrigée
        if (correctedTo != null && !loading) item(key = "corrected") {
            val from = correctedFrom
            Column(Modifier.padding(bottom = 8.dp)) {
                Text("Résultats pour $correctedTo", color = Txt2, fontSize = 13.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (from != null) {
                    Text(
                        "Chercher $from à la place", color = Txt, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.clip(RoundedCornerShape(8.dp)).bounceClick(pressedScale = 0.95f) {
                            correctedTo = null; correctedFrom = null
                            searchJob?.cancel()
                            loading = true
                            searchJob = scope.launch {
                                runCatching { MusicApi.searchAll(from) }.onSuccess { r ->
                                    results = r.tracks; artists = r.artists; albums = r.albums; foundPls = r.playlists; lastResults = results; lastArtists = artists; lastAlbums = albums; lastPlaylists = foundPls
                                }
                                loading = false
                            }
                        }.padding(horizontal = 4.dp, vertical = 4.dp),
                    )
                }
            }
        }
        when {
            loading && instant.isEmpty() -> item { SkeletonList(7) }
            loading -> item { SkeletonList(3) }
            error != null -> item { Text(error!!, color = Ko, fontSize = 13.sp, lineHeight = 18.sp) }
            searched && results.isEmpty() && artists.isEmpty() && lyricHits.isEmpty() && localHits.isEmpty() && !lyricLoading -> item {
                EmptyState("Aucun résultat", "Essaie un autre titre, un artiste, ou une phrase des paroles.")
            }
        }

        // trouvé grâce aux paroles
        // tes fichiers locaux qui correspondent
        if (!loading && localHits.isNotEmpty() && (filterKind == 0 || filterKind == 2)) {
            item(key = "localHead") { SearchLabel("Sur ton téléphone") }
            itemsIndexed(localHits, key = { _, t -> "loc-" + t.id }) { i, t ->
                AttachedLocalRow(t, playing = nowLocal == t.id, onClick = { com.theo.remote.LocalPlayer.play(ctx, localHits, i) }) {
                    Text(fmt(t.durationMs), color = Txt2, fontSize = 12.sp)
                }
            }
            item(key = "localGap") { Spacer(Modifier.height(12.dp)) }
        }

        if ((filterKind == 0 || filterKind == 1) && !loading && (lyricHits.isNotEmpty() || lyricLoading)) {
            item(key = "lyricsHeader") {
                Spacer(Modifier.height(if (results.isEmpty()) 0.dp else 4.dp))
                Text("Dans les paroles", color = Txt, fontSize = 17.sp, fontWeight = FontWeight.ExtraBold)
                Spacer(Modifier.height(6.dp))
                if (lyricLoading) SkeletonList(2)
            }
            items(lyricHits, key = { "ly-" + it.title + it.artist }) { m ->
                LyricHit(m, Modifier.animateItem()) { Player.playTitle(m.title, m.artist) }
            }
            item(key = "lyricsGap") { Spacer(Modifier.height(16.dp)) }
        }

        // une seule catégorie : artistes, albums ou playlists en liste
        if (!loading && filterKind in 3..5) {
            when (filterKind) {
                3 -> items(artists, key = { "ar-" + it.id }) { a -> ArtistRow(a) }
                4 -> items(albums, key = { "al-" + it.id }) { a -> AlbumRow(a) }
                else -> items(foundPls, key = { "pl-" + it.id }) { p -> PlaylistRow(p) }
            }
        }
        if ((filterKind == 0 || filterKind == 1) && !loading && (results.isNotEmpty() || artists.isNotEmpty())) {
            // meilleur résultat : l'artiste si c'est lui que tu as tapé, sinon le premier titre
            val q = query.trim()
            fun nz(x: String) = x.lowercase().replace(Regex("[^\\p{L}\\p{N}]"), "")
            val topArtist = artists.firstOrNull()
            val artistFirst = topArtist != null && (nz(topArtist.name) == nz(q) || results.isEmpty() ||
                (nz(q).contains(nz(topArtist.name)) && results.none { nz(q).contains(nz(it.title)) }))
            val best = results.firstOrNull()
            item {
                if (filterKind == 0) {
                    SearchLabel("Meilleur résultat")
                    if (artistFirst && topArtist != null) BestArtistCard(topArtist)
                    else if (best != null) SwipeToQueue(best) { BestTrackCard(best, playing = isCurrent(s, best)) { playFromSearch(best) } }
                    Spacer(Modifier.height(20.dp))
                    val more = if (artistFirst) artists.drop(1) else artists
                    if (more.isNotEmpty()) {
                        SearchLabel("Artistes")
                        ArtistCards(more)
                        Spacer(Modifier.height(20.dp))
                    }
                    if (albums.isNotEmpty()) {
                        SearchLabel("Albums")
                        AlbumCards(albums.take(10))
                        Spacer(Modifier.height(20.dp))
                    }
                    if (foundPls.isNotEmpty()) {
                        SearchLabel("Playlists")
                        PlaylistCards(foundPls.take(10))
                        Spacer(Modifier.height(20.dp))
                    }
                }
                if (results.isNotEmpty()) SearchLabel("Titres")
                if (results.isNotEmpty()) HintBubble("longPressSong", "Appui long sur un son pour plus d'options. Glisse-le vers la gauche pour l'ajouter à la file.")
            }
            itemsIndexed((if (filterKind == 0 && !artistFirst) results.drop(1) else results).distinctBy { it.id }, key = { _, r -> r.id }) { i, r ->
                TrackRow(r, playing = isCurrent(s, r), modifier = Modifier.animateItem().cascadeIn(i, "sr" + r.id)) { playFromSearch(r) }
            }
        }
    }
    }
}

/** Un son de ton historique, dans les résultats. */
@Composable
private fun HeardRow(e: History.Entry, modifier: Modifier = Modifier) {
    Row(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .bounceClick(onLongClick = { TrackMenu.open(TrackMenu.Target(e.title, e.artist, e.coverUrl ?: e.artPath?.let { java.io.File(it) }, album = e.album)) }) {
                Player.playTitle(e.title, e.artist)
            }
            .padding(horizontal = 6.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Cover(model = e.coverUrl ?: e.artPath?.let { java.io.File(it) }, radius = 10.dp, modifier = Modifier.size(50.dp))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(e.title, color = Txt, fontSize = 15.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(2.dp))
            Text(e.artist, color = Txt2, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (e.plays.size > 1) Text("${e.plays.size} écoutes", color = Txt2, fontSize = 12.sp)
    }
}

@Composable
private fun SearchLabel(text: String) {
    Text(text, color = Txt, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.padding(top = 4.dp, bottom = 8.dp))
}

/** « mets du Jok'Air » → ("Jok'Air", lancer direct) ; « Jok'Air » → ("Jok'Air", juste chercher). */
private fun parseVoice(said: String): Pair<String, Boolean> {
    val prefixes = listOf(
        "mets-moi ", "mets moi ", "met moi ", "mets ", "met ", "lance ", "joue ", "fais-moi écouter ", "fais moi écouter ",
        "je veux écouter ", "j'ai envie d'écouter ", "écouter ",
    )
    val low = said.lowercase()
    val p = prefixes.firstOrNull { low.startsWith(it) } ?: return said to false
    var rest = said.substring(p.length).trim()
    // « du », « de la », « le son »… ne servent à rien pour la recherche
    listOf("du son ", "le son ", "la chanson ", "du ", "de la ", "des ", "de ", "le ", "la ", "les ").firstOrNull { rest.lowercase().startsWith(it) }
        ?.let { rest = rest.substring(it.length) }
    return rest.trim().ifBlank { said } to true
}

private fun isCurrent(s: Player.State, r: MusicApi.Result) =
    s.launch?.trackId == r.id && s.launch.status != Player.LaunchStatus.NoChange

@Composable
private fun SearchField(value: String, onChange: (String) -> Unit, onSearch: () -> Unit, onMic: (() -> Unit)? = null, onClear: () -> Unit) {
    // refonte : champ gris uni aux coins doux, sans ombre ni verre
    val refonte = com.theo.remote.Features.flags.collectAsState().value.refonte
    val shape = if (refonte) RoundedCornerShape(14.dp) else PillShape
    Row(
        Modifier.fillMaxWidth().height(if (refonte) 48.dp else 54.dp)
            .then(if (refonte) Modifier.clip(shape).background(R6.Field) else Modifier.shadow(14.dp, shape).glass(shape, fill = 0.11f, edge = 0.22f))
            .padding(start = if (refonte) 14.dp else 16.dp, end = if (refonte) 4.dp else 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(HI.Search, contentDescription = null, tint = if (refonte) R6.Txt3 else Txt, modifier = Modifier.size(if (refonte) 20.dp else 22.dp))
        Spacer(Modifier.width(10.dp))
        Box(Modifier.weight(1f)) {
            if (value.isEmpty()) Text(if (refonte) "Artistes, titres, playlists" else "Recherche", color = if (refonte) R6.Txt3 else Color(0xFF8B93A3), fontSize = if (refonte) 16.sp else 17.sp, fontWeight = if (refonte) FontWeight.Medium else FontWeight.SemiBold, maxLines = 1)
            BasicTextField(
                value = value,
                onValueChange = onChange,
                singleLine = true,
                textStyle = TextStyle(color = Txt, fontSize = 17.sp, fontWeight = FontWeight.SemiBold),
                cursorBrush = SolidColor(Txt),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { onSearch() }),
                modifier = Modifier.fillMaxWidth(),
            )
        }
        if (value.isEmpty() && onMic != null) {
            Box(
                Modifier.size(44.dp).clip(PillShape).bounceClick(pressedScale = 0.85f, onClick = onMic),
                contentAlignment = Alignment.Center,
            ) {
                Icon(HI.Mic, contentDescription = "Recherche vocale", tint = Txt, modifier = Modifier.size(22.dp))
            }
        }
        if (value.isNotEmpty()) {
            Box(
                Modifier.size(32.dp).clip(PillShape).background(Color.White.copy(alpha = 0.14f)).bounceClick(onClick = onClear),
                contentAlignment = Alignment.Center,
            ) {
                Icon(HI.Close, contentDescription = "Effacer", tint = Txt, modifier = Modifier.size(16.dp))
            }
        }
    }
}

@Composable
private fun BestResult(r: MusicApi.Result, playing: Boolean, onClick: () -> Unit) {
    val shape = Rounded(24)
    Row(
        Modifier.fillMaxWidth().shadow(16.dp, shape).clip(shape)
            .background(flatOr(listOf(androidx.compose.ui.graphics.lerp(Ok, Color.Black, 0.45f).copy(alpha = 0.85f), Color.White.copy(alpha = 0.05f))))
            .glare().glass(shape, fill = 0.04f, edge = 0.18f)
            .bounceClick(pressedScale = 0.98f, onClick = onClick).padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(84.dp).shadow(14.dp, Rounded(16)).clip(Rounded(16))) {
            Cover(model = r.coverUrl, radius = 16.dp, modifier = Modifier.fillMaxSize().glare())
            if (playing) PlayingOverlay(true, Modifier.fillMaxSize())
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(r.fullTitle, color = Txt, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold, maxLines = 2, overflow = TextOverflow.Ellipsis, lineHeight = 24.sp)
            Spacer(Modifier.height(2.dp))
            Text("Titre · ${r.artistLine}", color = Txt.copy(alpha = 0.75f), fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        AddToQueueButton(r)
        Spacer(Modifier.width(2.dp))
        Box(
            Modifier.size(50.dp).shadow(10.dp, PillShape).clip(PillShape).background(Txt),
            contentAlignment = Alignment.Center,
        ) {
            Icon(HI.Play, contentDescription = "Lire", tint = Ink, modifier = Modifier.size(28.dp))
        }
    }
}

@Composable
fun TrackRow(r: MusicApi.Result, playing: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val openDetail = LocalOpenDetail.current
    SwipeToQueue(r, modifier) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(if (playing) Color.White.copy(alpha = 0.08f) else Color.Transparent)
            .diamondFrame(r.title, r.artistLine, 12.dp, row = true)
            .bounceClick(onLongClick = { TrackMenu.open(r) }, onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(50.dp).shadow(8.dp, RoundedCornerShape(12.dp)).clip(RoundedCornerShape(12.dp))) {
            Cover(model = r.coverUrl, radius = 10.dp, modifier = Modifier.fillMaxSize())
            if (playing) PlayingOverlay(true, Modifier.fillMaxSize())
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                r.fullTitle,
                color = Txt, fontSize = 15.sp, fontWeight = if (playing) FontWeight.ExtraBold else FontWeight.Bold,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.diamondText(r.title, r.artistLine),
            )
            Spacer(Modifier.height(2.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (r.explicit) {
                    Box(Modifier.clip(RoundedCornerShape(4.dp)).background(Txt2).padding(horizontal = 4.dp)) {
                        Text("E", color = Ink, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold)
                    }
                    Spacer(Modifier.width(6.dp))
                }
                // toucher l'artiste ouvre sa page
                Text(
                    listOfNotNull(r.artistLine.ifBlank { null }, r.album).joinToString(" · "),
                    color = Txt2, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.clip(RoundedCornerShape(4.dp)).bounceClick(pressedScale = 0.97f) {
                        Detail.artistOf(r)?.let(openDetail)
                    },
                )
            }
        }
        Spacer(Modifier.width(8.dp))
        RatingBadge(r.title, r.artistLine)
        Text(fmt(r.durationMs), color = Txt2, fontSize = 12.sp)
        AddToQueueButton(r)
    }
    }
}

/** Glisser un son vers la gauche l'ajoute à la file « À suivre ». */
@Composable
fun SwipeToQueue(r: MusicApi.Result, modifier: Modifier = Modifier, enabled: Boolean = true, content: @Composable () -> Unit) {
    if (!enabled) {
        Box(modifier) { content() }
        return
    }
    val offset = remember { androidx.compose.animation.core.Animatable(0f) }
    var width by remember { androidx.compose.runtime.mutableIntStateOf(1) }
    var armed by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val haptic = rememberHaptic(strong = true)
    val threshold = width * 0.25f
    val reveal = (-offset.value / threshold).coerceIn(0f, 1f)
    Box(modifier.fillMaxWidth().onSizeChanged { width = it.width.coerceAtLeast(1) }) {
        if (offset.value < -1f) {
            Row(
                Modifier.matchParentSize().clip(RoundedCornerShape(12.dp)).background(Ok.copy(alpha = 0.15f + 0.65f * reveal)).padding(end = 18.dp),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    if (armed) HI.Check else HI.PlaylistAdd, contentDescription = null,
                    tint = if (armed) Ink else Txt, modifier = Modifier.size(22.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text("À suivre", color = if (armed) Ink else Txt, fontSize = 15.sp, fontWeight = FontWeight.ExtraBold)
            }
        }
        Box(
            Modifier
                .graphicsLayer { translationX = offset.value }
                .pointerInput(r.id) {
                    detectHorizontalDragGestures(
                        onDragEnd = {
                            scope.launch {
                                if (-offset.value > threshold) Player.addToQueue(r)
                                armed = false
                                offset.animateTo(0f, androidx.compose.animation.core.spring(dampingRatio = 0.7f, stiffness = 500f))
                            }
                        },
                        onDragCancel = { armed = false; scope.launch { offset.animateTo(0f) } },
                    ) { ch, d ->
                        val nv = (offset.value + d).coerceIn(-width * 0.45f, 0f)
                        if (nv != offset.value) ch.consume()
                        scope.launch { offset.snapTo(nv) }
                        val a = -nv > threshold
                        if (a != armed) { armed = a; if (a) haptic() }
                    }
                },
        ) { content() }
    }
}

/** Petit bouton « ajouter à la file » à côté d'un son. */
@Composable
fun AddToQueueButton(r: MusicApi.Result) {
    var added by remember { mutableStateOf(false) }
    val haptic = rememberHaptic(strong = true)
    androidx.compose.runtime.LaunchedEffect(added) {
        if (added) { kotlinx.coroutines.delay(1400); added = false }
    }
    Box(
        Modifier.size(44.dp).clip(PillShape).bounceClick(
            pressedScale = 0.8f,
            // appui long : ajouter à une playlist Spotify
            onLongClick = { haptic(); PlaylistEdit.pick(listOf(r)) },
        ) {
            haptic()
            Player.addToQueue(r)
            added = true
        },
        contentAlignment = Alignment.Center,
    ) {
        androidx.compose.animation.Crossfade(added, label = "queued") { done ->
            Icon(
                if (done) HI.Check else HI.PlaylistAdd,
                contentDescription = "Ajouter à la file d'attente",
                tint = if (done) Ok else Txt2,
                modifier = Modifier.size(22.dp),
            )
        }
    }
}

/** Un son retrouvé par ses paroles, avec la ligne qui correspond. */
@Composable
private fun LyricHit(m: com.theo.remote.Lyrics.Match, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val shape = Rounded(16)
    Column(
        modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp)
            .glass(shape, fill = 0.06f, edge = 0.10f)
            .bounceClick(pressedScale = 0.97f, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        Text("${m.line}", color = Txt, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis, lineHeight = 20.sp)
        Spacer(Modifier.height(6.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(HI.Play, contentDescription = null, tint = Txt2, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(4.dp))
            Text("${m.title} · ${m.artist}", color = Txt2, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}


// ---------------------------------------------------------------- meilleur résultat en carte

/** Le titre le plus pertinent, en grande carte. */
@Composable
private fun BestTrackCard(r: MusicApi.Result, playing: Boolean, onClick: () -> Unit) {
    val shape = Rounded(24)
    val cc = rememberUrlCoverColors(r.coverUrl)
    Box(
        Modifier.fillMaxWidth().shadow(20.dp, shape, ambientColor = cc.a, spotColor = cc.a).clip(shape)
            .background(Brush.linearGradient(listOf(androidx.compose.ui.graphics.lerp(cc.a, Color.Black, 0.35f), androidx.compose.ui.graphics.lerp(cc.b, Color.Black, 0.6f))))
            .bounceClick(pressedScale = 0.98f, onLongClick = { TrackMenu.open(r) }, onClick = onClick).padding(18.dp),
    ) {
        Column {
            Box(Modifier.size(132.dp).shadow(18.dp, Rounded(14)).clip(Rounded(14))) {
                Cover(model = r.coverUrl, radius = 12.dp, modifier = Modifier.fillMaxSize())
                if (playing) PlayingOverlay(true, Modifier.fillMaxSize())
            }
            Spacer(Modifier.height(16.dp))
            Text(r.fullTitle, color = Txt, fontSize = 26.sp, fontWeight = FontWeight.ExtraBold, maxLines = 2, overflow = TextOverflow.Ellipsis, lineHeight = 30.sp, modifier = Modifier.padding(end = 64.dp))
            Spacer(Modifier.height(4.dp))
            Text("Titre · ${r.artistLine}", color = Color.White.copy(alpha = 0.72f), fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(end = 64.dp))
        }
        Row(Modifier.align(Alignment.BottomEnd), verticalAlignment = Alignment.CenterVertically) {
            AddToQueueButton(r)
            Spacer(Modifier.width(4.dp))
            Box(
                Modifier.size(52.dp).shadow(10.dp, PillShape).clip(PillShape).background(Color.White),
                contentAlignment = Alignment.Center,
            ) { Icon(HI.Play, contentDescription = "Lire", tint = Color.Black, modifier = Modifier.size(28.dp)) }
        }
    }
}

/** L'artiste le plus pertinent, en grande carte : photo ronde, toucher = sa page, bouton = lancer ses sons. */
@Composable
private fun BestArtistCard(a: MusicApi.Artist) {
    val open = LocalOpenDetail.current
    val shape = Rounded(24)
    val cc = rememberUrlCoverColors(a.pictureUrl)
    Box(
        Modifier.fillMaxWidth().shadow(20.dp, shape, ambientColor = cc.a, spotColor = cc.a).clip(shape)
            .background(Brush.linearGradient(listOf(androidx.compose.ui.graphics.lerp(cc.a, Color.Black, 0.35f), androidx.compose.ui.graphics.lerp(cc.b, Color.Black, 0.6f))))
            .bounceClick(pressedScale = 0.98f) { SearchPicks.artist(a); open(Detail.ArtistRef(a)) }.padding(18.dp),
    ) {
        Column {
            Cover(model = a.pictureUrl, radius = 66.dp, modifier = Modifier.size(132.dp).shadow(18.dp, RoundedCornerShape(66.dp)))
            Spacer(Modifier.height(16.dp))
            Text(a.name, color = Txt, fontSize = 26.sp, fontWeight = FontWeight.ExtraBold, maxLines = 2, overflow = TextOverflow.Ellipsis, lineHeight = 30.sp, modifier = Modifier.padding(end = 64.dp))
            Spacer(Modifier.height(4.dp))
            Text("Artiste", color = Color.White.copy(alpha = 0.72f), fontSize = 15.sp)
        }
        Box(
            Modifier.align(Alignment.BottomEnd).size(52.dp).shadow(10.dp, PillShape).clip(PillShape).background(Color.White)
                .bounceClick { Player.playArtist(a.name) },
            contentAlignment = Alignment.Center,
        ) { Icon(HI.Play, contentDescription = "Lancer ${a.name}", tint = Color.Black, modifier = Modifier.size(28.dp)) }
    }
}

/** Les autres artistes trouvés, en cartes qui défilent. */
@Composable
private fun ArtistCards(list: List<MusicApi.Artist>) {
    val open = LocalOpenDetail.current
    androidx.compose.foundation.lazy.LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        items(list.size) { i ->
            val a = list[i]
            Column(
                Modifier.width(118.dp).clip(Rounded(16))
                    .bounceClick(pressedScale = 0.96f) { SearchPicks.artist(a); open(Detail.ArtistRef(a)) }.padding(vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Cover(model = a.pictureUrl, radius = 50.dp, modifier = Modifier.size(100.dp).shadow(14.dp, Rounded(50)))
                Spacer(Modifier.height(12.dp))
                Text(a.name, color = Txt, fontSize = 15.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("Artiste", color = Txt2, fontSize = 12.sp)
            }
        }
    }
}

/** Un son cherché récemment : grande pochette en relief + titre. Appui long : le retirer de l'historique. */
@Composable
private fun RecentCover(r: MusicApi.Result, playing: Boolean, modifier: Modifier = Modifier, onRemove: (() -> Unit)? = null, onClick: () -> Unit) {
    val glow = rememberUrlCoverColors(r.coverUrl).a
    val haptic = rememberHaptic(strong = true)
    Column(
        modifier.width(120.dp).bounceClick(pressedScale = 0.94f, onLongClick = { haptic(); History.removeSearchTrack(r.id); onRemove?.invoke() }, onClick = onClick),
    ) {
        Box(Modifier.size(120.dp).shadow(14.dp, Rounded(16), ambientColor = glow, spotColor = glow).clip(Rounded(16))) {
            Cover(model = r.coverUrl, radius = 16.dp, modifier = Modifier.fillMaxSize())
            if (playing) PlayingOverlay(true, Modifier.fillMaxSize())
        }
        Spacer(Modifier.height(8.dp))
        Text(r.fullTitle, color = Txt, fontSize = 15.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(r.artistLine, color = Txt2, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}


// ---------------------------------------------------------------- albums, playlists et récents (3.0)

/** Un artiste, album ou playlist ouvert récemment depuis la recherche. */
@Composable
private fun RecentPick(p: SearchPicks.Pick, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val haptic = rememberHaptic(strong = true)
    val round = p.kind == SearchPicks.Kind.Artist
    Column(modifier.width(120.dp).bounceClick(pressedScale = 0.94f, onLongClick = { haptic(); SearchPicks.remove(p) }, onClick = onClick)) {
        Cover(model = p.cover, radius = if (round) 60.dp else 16.dp, modifier = Modifier.size(120.dp))
        Spacer(Modifier.height(8.dp))
        Text(p.title, color = Txt, fontSize = 15.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(p.sub, color = Txt2, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun AlbumCards(list: List<MusicApi.Album>) {
    val open = LocalOpenDetail.current
    androidx.compose.foundation.lazy.LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        items(list.size) { i ->
            val a = list[i]
            Column(Modifier.width(140.dp).bounceClick(pressedScale = 0.96f) { SearchPicks.album(a); open(Detail.AlbumRef(a)) }) {
                Cover(model = a.coverUrl, radius = 12.dp, modifier = Modifier.size(140.dp))
                Spacer(Modifier.height(8.dp))
                Text(a.title, color = Txt, fontSize = 15.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(listOfNotNull(a.year, a.artist).joinToString(" · ").ifBlank { "Album" }, color = Txt2, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
private fun PlaylistCards(list: List<MusicApi.Playlist>) {
    androidx.compose.foundation.lazy.LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        items(list.size) { i ->
            val p = list[i]
            Column(Modifier.width(140.dp).bounceClick(pressedScale = 0.96f) { SearchPicks.playlist(p); NavEvents.openPlaylist(p) }) {
                Cover(model = p.coverUrl, radius = 12.dp, modifier = Modifier.size(140.dp))
                Spacer(Modifier.height(8.dp))
                Text(p.name, color = Txt, fontSize = 15.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(if (p.count > 0) "${p.count} titres" else "Playlist", color = Txt2, fontSize = 12.sp, maxLines = 1)
            }
        }
    }
}

/** Ligne de liste (filtres Artistes, Albums, Playlists). */
@Composable
private fun PickRow(cover: Any?, round: Boolean, title: String, sub: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).bounceClick(pressedScale = 0.98f, onClick = onClick).padding(horizontal = 6.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Cover(model = cover, radius = if (round) 28.dp else 8.dp, modifier = Modifier.size(56.dp))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, color = Txt, fontSize = 16.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(sub, color = Txt2, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun ArtistRow(a: MusicApi.Artist) {
    val open = LocalOpenDetail.current
    PickRow(a.pictureUrl, true, a.name, "Artiste") { SearchPicks.artist(a); open(Detail.ArtistRef(a)) }
}

@Composable
private fun AlbumRow(a: MusicApi.Album) {
    val open = LocalOpenDetail.current
    PickRow(a.coverUrl, false, a.title, listOfNotNull("Album", a.year, a.artist).joinToString(" · ")) { SearchPicks.album(a); open(Detail.AlbumRef(a)) }
}

@Composable
private fun PlaylistRow(p: MusicApi.Playlist) {
    PickRow(p.coverUrl, false, p.name, "Playlist" + if (p.count > 0) " · ${p.count} titres" else "") { SearchPicks.playlist(p); NavEvents.openPlaylist(p) }
}
