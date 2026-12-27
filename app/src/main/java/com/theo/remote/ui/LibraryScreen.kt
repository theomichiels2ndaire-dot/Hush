package com.theo.remote.ui

import com.theo.remote.markShuffle
import com.theo.remote.play
import com.theo.remote.playPlaylist
import com.theo.remote.spPlayLiked
import com.theo.remote.spLikeTrack
import com.theo.remote.playPlaylistFrom
import com.theo.remote.playPlaylistShuffled
import com.theo.remote.setShuffle
import com.theo.remote.spQueue
import com.theo.remote.spPlayOrdered
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.ui.graphics.graphicsLayer

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.Style
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.RemoveCircleOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.rounded.Star
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.theo.remote.MusicApi
import com.theo.remote.SpotifyAuth
import com.theo.remote.Player

/** Tes playlists Spotify, partagées entre l'Accueil et la Biblio (chargées une fois). */
object PlaylistStore {
    private val _list = kotlinx.coroutines.flow.MutableStateFlow<List<MusicApi.Playlist>?>(null)
    val list: kotlinx.coroutines.flow.StateFlow<List<MusicApi.Playlist>?> = _list
    private val mutex = kotlinx.coroutines.sync.Mutex()

    suspend fun load(force: Boolean = false) {
        if (!force && _list.value != null) return
        // « Affichage instantané » : la liste gardée sur le téléphone s'affiche tout de suite, puis on la met à jour
        if (_list.value == null && com.theo.remote.Features.flags.value.homeCache) readDisk()?.let { _list.value = it }
        mutex.lock()
        try {
            // la playlist technique « Hush · en cours » n'apparaît pas dans ta liste
            // la copie Spotify de « Diamants » non plus : la playlist Diamants de Hush la remplace
            val fresh = MusicApi.myPlaylists().filterNot { com.theo.remote.DiamondSync.isMine(it.id) }
            _list.value = fresh
            writeDisk(fresh)
        } finally {
            mutex.unlock()
        }
    }

    private fun diskFile(): java.io.File? = com.theo.remote.Player.appContext?.let { java.io.File(it.filesDir, "playlists_cache_spotify.json") }

    private suspend fun readDisk(): List<MusicApi.Playlist>? = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
        runCatching {
            val a = org.json.JSONArray(diskFile()?.takeIf { it.exists() }?.readText() ?: return@runCatching null)
            (0 until a.length()).map { i ->
                val o = a.getJSONObject(i)
                MusicApi.Playlist(o.getString("id"), o.getString("name"), o.optInt("count"), o.optString("cover").ifBlank { null })
            }.filterNot { com.theo.remote.DiamondSync.isMine(it.id) }.ifEmpty { null }
        }.getOrNull()
    }

    private suspend fun writeDisk(list: List<MusicApi.Playlist>) = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
        runCatching {
            val a = org.json.JSONArray()
            list.forEach { p -> a.put(org.json.JSONObject().put("id", p.id).put("name", p.name).put("count", p.count).put("cover", p.coverUrl ?: "")) }
            diskFile()?.writeText(a.toString())
        }
    }

    fun clear() { _list.value = null }
}

// cache en mémoire pour ne pas tout recharger à chaque changement d'onglet
private var cachedPlaylists: List<MusicApi.Playlist>?
    get() = PlaylistStore.list.value
    set(v) { if (v == null) PlaylistStore.clear() }
internal val cachedTracks = HashMap<String, List<MusicApi.Result>>()

/** Copie des playlists sur le téléphone : elles s'affichent tout de suite, puis se mettent à jour. */
internal const val OFFLINE_MSG = "Pas de connexion. Ça s'affichera dès que tu seras reconnecté."

internal object PlaylistDisk {
    private fun file(ctx: android.content.Context, id: String) = java.io.File(ctx.cacheDir, "pl_" + id.replace(Regex("[^A-Za-z0-9_-]"), "_") + ".json")
    suspend fun get(ctx: android.content.Context, id: String): List<MusicApi.Result> = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
        runCatching { com.theo.remote.History.decodeResults(file(ctx, id).readText()) }.getOrDefault(emptyList())
    }
    fun put(ctx: android.content.Context, id: String, list: List<MusicApi.Result>, cap: Int = 600) {
        val f = file(ctx, id)
        kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.IO).launch {
            runCatching { f.writeText(com.theo.remote.History.encodeResults(list.take(cap))) }
        }
    }
}

/**
 * La playlist ENTIÈRE (toutes les pages), pour un vrai aléatoire.
 * Chargée en fond dès qu'on ouvre la playlist, gardée en mémoire et sur le téléphone :
 * le mélange tire dans tous les sons sans faire attendre.
 */
internal object PlaylistFull {
    private val mem = java.util.concurrent.ConcurrentHashMap<String, List<MusicApi.Result>>()
    private val inflight = java.util.concurrent.ConcurrentHashMap<String, kotlinx.coroutines.Deferred<List<MusicApi.Result>?>>()
    private val bg = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.SupervisorJob() + kotlinx.coroutines.Dispatchers.IO)

    fun key(id: String, fav: Boolean) = if (fav) "full_favorites_sp" else "full_$id"

    /** La playlist complète si elle est déjà en mémoire (sans rien charger). */
    // (avant : une playlist pas encore chargée renvoyait tes Titres likés à la place → « déjà dans la playlist » partout)
    fun inMemory(id: String): List<MusicApi.Result>? = mem[key(id, id == FAVORITES_ID)]

    /** Ce qu'on connaît déjà en entier (mémoire, sinon téléphone), sans réseau. */
    suspend fun known(ctx: android.content.Context, key: String): List<MusicApi.Result>? =
        mem[key] ?: PlaylistDisk.get(ctx, key).ifEmpty { null }?.also { mem[key] = it }

    /** Charge toutes les pages (une seule fois à la fois par playlist). */
    suspend fun fetch(ctx: android.content.Context, key: String, page: suspend (String?) -> MusicApi.TrackPage): List<MusicApi.Result>? {
        val app = ctx.applicationContext
        val d = inflight[key] ?: bg.async {
            try {
                var acc = ArrayList<MusicApi.Result>()
                var nn: String? = null
                var guard = 0
                var ok = true
                do {
                    val pg = runCatching { page(nn) }.getOrNull()
                    if (pg == null) { ok = false; break }
                    acc.addAll(pg.tracks); nn = pg.next; guard++
                } while (nn != null && guard < 120)
                val all = acc.distinctBy { it.id }
                if (ok && all.isNotEmpty()) { mem[key] = all; PlaylistDisk.put(app, key, all, cap = 5000) }
                all.ifEmpty { null }
            } finally { inflight.remove(key) }
        }.also { inflight[key] = it }
        return d.await()
    }
}
internal val cachedNext = HashMap<String, String?>()

@Composable
fun LibraryScreen(s: Player.State, onOpen: (MusicApi.Playlist) -> Unit) {
    val loggedIn by SpotifyAuth.loggedIn.collectAsState()
    val authError by SpotifyAuth.error.collectAsState()
    val playlists by PlaylistStore.list.collectAsState()
    val canWrite by SpotifyAuth.canWrite.collectAsState()
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var reload by remember { mutableIntStateOf(0) }
    val ctx = LocalContext.current
    val libFlags by com.theo.remote.Features.flags.collectAsState()
    remember { PlaylistFolders.init(ctx); true }
    val folderMap by PlaylistFolders.map.collectAsState()
    val folderSel by PlaylistFolders.selected.collectAsState()

    LaunchedEffect(loggedIn, reload) {
        if (!loggedIn) return@LaunchedEffect
        if (reload == 0 && playlists != null) return@LaunchedEffect
        loading = true
        error = null
        try {
            PlaylistStore.load(force = reload > 0)
            cachedTracks.clear()
            cachedNext.clear()
        } catch (e: Exception) {
            // hors connexion : on garde tes playlists telles que la dernière fois, sans message d'erreur
            error = when {
                !Net.online.value && playlists != null -> null
                !Net.online.value -> OFFLINE_MSG
                else -> e.message ?: "Erreur réseau"
            }
        }
        loading = false
    }

    val libList = rememberLazyListState()
    // nouvelle playlist (le « + » est en haut dans la refonte, à côté des dossiers sinon)
    var creating by remember { mutableStateOf(false) }
    val pinIds by com.theo.remote.PlaylistPins.ids.collectAsState()
    // nombre de sons en diamant (la playlist « Diamants » apparaît dès le premier)
    val ratingsLib by com.theo.remote.Ratings.items.collectAsState()
    val diaN = remember(ratingsLib) { com.theo.remote.DiamondList.count() }
    LaunchedEffect(Unit) { NavEvents.reselect.collect { if (it == "Library") libList.animateScrollToItem(0) } }
    val libScrolled by remember { androidx.compose.runtime.derivedStateOf { libList.firstVisibleItemIndex > 0 || libList.firstVisibleItemScrollOffset > 140 } }
    if (libFlags.refonte) CollapsingTitle("Bibliothèque", "Library", libScrolled)
    Box(Modifier.fillMaxSize()) {
    // tirer vers le bas : on recharge tes playlists
    HushRefresh(onRefresh = { runCatching { PlaylistStore.load(force = true) } }, modifier = Modifier.fillMaxSize()) {
    LazyColumn(
        Modifier.fillMaxSize().statusBarsPadding(),
        state = libList,
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 190.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        if (libFlags.refonte) item {
            // refonte : grand titre + « + », puis une ligne de raccourcis
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Bibliothèque", color = Txt, fontSize = 34.sp, lineHeight = 40.sp, fontWeight = Wt.ExtraBold, letterSpacing = (-0.7).sp, modifier = Modifier.weight(1f))
                if (loggedIn && canWrite) Box(
                    Modifier.size(44.dp).clip(PillShape).background(Color(0xFF1C1C21)).bounceClick(pressedScale = 0.9f) { creating = !creating },
                    contentAlignment = Alignment.Center,
                ) { Icon(if (creating) HI.Close else HI.Add, contentDescription = if (creating) "Annuler" else "Nouvelle playlist", tint = Txt, modifier = Modifier.size(22.dp)) }
            }
            if (creating) {
                Spacer(Modifier.height(12.dp))
                NewPlaylistRow(dashed = true) { name -> creating = false; PlaylistEdit.createWith(name, emptyList()) }
            }
            val chips = buildList<Triple<androidx.compose.ui.graphics.vector.ImageVector, String, () -> Unit>> {
                if (libFlags.songCards || libFlags.threeTabs) add(Triple(HI.Stats, "Stats", { Panels.show(Panels.Kind.Stats) }))
                if (libFlags.threeTabs && libFlags.songCards) add(Triple(HI.Cards, "Cartes", { Panels.show(Panels.Kind.Cards) }))
                if (libFlags.localFiles) add(Triple(HI.Library, "Fichiers", { Panels.show(Panels.Kind.Local) }))
                if (libFlags.instantPlaylist && loggedIn) add(Triple(HI.Sparkle, "Playlist d'une phrase", { InstantPlaylist.open = true }))
                if (loggedIn && canWrite) add(Triple(HI.PlaylistAdd, "Importer une liste", { ImportList.open = true }))
                if (libFlags.unifiedLibrary) add(Triple(HI.Queue, "Tous tes sons", { Panels.show(Panels.Kind.AllSongs) }))
            }
            // look BitChord : une liste de lignes au lieu des raccourcis
            if (libFlags.look == "bitchord") {
                Spacer(Modifier.height(8.dp))
                if (loggedIn) ChordLibRow(HI.HeartOutline, "Titres likés") { onOpen(FavoritesPlaylist) }
                if (libFlags.ratings) ChordLibRow(HI.StarOutline, "Mes notes") { Panels.show(Panels.Kind.Ratings) }
                chips.forEach { (icon, label, go) -> ChordLibRow(icon, label, go) }
            } else if (chips.isNotEmpty()) {
                Spacer(Modifier.height(16.dp))
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    chips.forEach { (icon, label, go) -> LibChip(icon, label, go) }
                }
            }
            if (libFlags.ratings && libFlags.look != "bitchord") {
                Spacer(Modifier.height(16.dp))
                RatingsLibRow()
            }
        } else item {
            // boutons en haut : Stats à gauche (l'onglet est devenu Cartes), réglages à droite
            Row(verticalAlignment = Alignment.CenterVertically) {
                // Stats (et Cartes si on n'a gardé que 3 onglets) en boutons ici
                if (libFlags.songCards || libFlags.threeTabs) GlassCircle(HI.Stats, "Stats") { Panels.show(Panels.Kind.Stats) }
                if (libFlags.threeTabs && libFlags.songCards) {
                    Spacer(Modifier.width(8.dp))
                    GlassCircle(HI.Cards, "Cartes") { Panels.show(Panels.Kind.Cards) }
                }
                Spacer(Modifier.weight(1f))
                GlassCircle(HI.Settings, "Réglages") { Panels.show(Panels.Kind.Settings) }
                if (loggedIn) {
                    Spacer(Modifier.width(8.dp))
                    GlassCircle(HI.Refresh, "Resynchroniser") { reload++ }
                }
            }
            Spacer(Modifier.height(16.dp))
            Text("Bibliothèque", color = Txt, fontSize = 34.sp, fontWeight = Wt.Black, letterSpacing = (-0.6).sp)
            Spacer(Modifier.height(16.dp))
            // raccourcis sur une seule ligne fine (au lieu de grandes barres empilées)
            val chips = buildList<Triple<androidx.compose.ui.graphics.vector.ImageVector, String, () -> Unit>> {
                if (libFlags.instantPlaylist && loggedIn) add(Triple(HI.Sparkle, "Playlist d'une phrase", { InstantPlaylist.open = true }))
                if (loggedIn && canWrite) add(Triple(HI.PlaylistAdd, "Importer une liste", { ImportList.open = true }))
                if (libFlags.unifiedLibrary) add(Triple(HI.Queue, "Tous tes sons", { Panels.show(Panels.Kind.AllSongs) }))
                if (libFlags.ratings) add(Triple(HI.Star, "Mes notes", { Panels.show(Panels.Kind.Ratings) }))
            }
            if (chips.isNotEmpty()) {
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    chips.forEach { (icon, label, go) -> LibChip(icon, label, go) }
                }
                Spacer(Modifier.height(12.dp))
            }
        }

        // playlists intelligentes (pas besoin d'être connecté : elles viennent de tes écoutes)
        if (com.theo.remote.Features.flags.value.smartLists) {
            item(key = "smart") {
                SmartListsRow()
                Spacer(Modifier.height(Space.s))
            }
        }

        if (!loggedIn) {
            item {
                val shape = Rounded(22)
                Column(Modifier.fillMaxWidth().glass(shape).padding(18.dp)) {
                    Text("Connecte ton compte Spotify", color = Txt, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "Pour retrouver tes playlists ici. Tu te connectes sur la page officielle de Spotify : Hush ne voit jamais ton mot de passe.",
                        color = Txt2, fontSize = 13.sp, lineHeight = 20.sp,
                    )
                    Spacer(Modifier.height(16.dp))
                    PillButton("Se connecter à Spotify") { SpotifyAuth.login(ctx) }
                    authError?.let {
                        Spacer(Modifier.height(12.dp))
                        Text(it, color = Ko, fontSize = 13.sp, lineHeight = 18.sp)
                    }
                }
            }
            return@LazyColumn
        }

        when {
            loading && playlists == null -> item { SkeletonList(5) }
            error != null -> item {
                Column {
                    Text(error!!, color = if (error == OFFLINE_MSG) Txt2 else Ko, fontSize = 13.sp, lineHeight = 18.sp)
                    Spacer(Modifier.height(12.dp))
                    if (error == OFFLINE_MSG) PillButton("Réessayer", filled = false) { reload++ }
                    else PillButton("Se reconnecter", filled = false) { SpotifyAuth.logout(); SpotifyAuth.login(ctx) }
                }
            }
            playlists?.isEmpty() == true -> item { EmptyState("Aucune playlist", "Crée ta première playlist juste en dessous.") }
        }

        if (!libFlags.refonte) item(key = "fav") {
            if (libFlags.localFiles) {
                val localTracks by com.theo.remote.LocalMusic.tracks.collectAsState()
                val localPls by com.theo.remote.LocalMusic.playlists.collectAsState()
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    LibTile(
                        "Ma musique", "Favoris Spotify", HI.Heart,
                        flatOr(listOf(Color(0xFF5B3CF0), Color(0xFFE0458B)), flat = androidx.compose.ui.graphics.lerp(Ok, Color.Black, 0.55f)),
                        Modifier.weight(1f).cascadeIn(0, "tileFav"),
                    ) { onOpen(FavoritesPlaylist) }
                    LibTile(
                        // « Fichiers locaux » était coupé dans la tuile : nom plus court
                        "Fichiers",
                        if (localTracks.isEmpty()) "Sons du téléphone" else "${localTracks.size} son${if (localTracks.size > 1) "s" else ""} · ${localPls.size} playlist${if (localPls.size > 1) "s" else ""}",
                        HI.Library,
                        flatOr(listOf(Color(0xFF2E7D6B).copy(alpha = 0.85f), Color(0xFF1B3A4B)), flat = Surface2),
                        Modifier.weight(1f).cascadeIn(1, "tileLocal"),
                    ) { Panels.show(Panels.Kind.Local) }
                }
            } else FavoritesCard { onOpen(FavoritesPlaylist) }
            Spacer(Modifier.height(6.dp))
        }
        if (!canWrite) item(key = "new") {
            val shape = Rounded(18)
            Column(Modifier.fillMaxWidth().glass(shape, fill = 0.06f, edge = 0.12f).padding(14.dp)) {
                Text("Créer et modifier tes playlists", color = Txt, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(4.dp))
                Text("Reconnecte ton compte une fois pour donner ce droit à Hush.", color = Txt2, fontSize = 13.sp, lineHeight = 18.sp)
                Spacer(Modifier.height(12.dp))
                PillButton("Reconnecter Spotify", filled = false) { SpotifyAuth.logout(); PlaylistStore.clear(); SpotifyAuth.login(ctx) }
            }
        }

        val all = playlists.orEmpty()
        val list = if (libFlags.folders && folderSel != null) all.filter { folderMap[it.id] == folderSel } else all
        if (all.isNotEmpty()) {
            item {
                val plus: @Composable () -> Unit = {
                    Box(
                        Modifier.size(40.dp).clip(BtnShape).glass(BtnShape, fill = 0.08f, edge = 0.14f)
                            .bounceClick { creating = !creating },
                        contentAlignment = Alignment.Center,
                    ) { Icon(if (creating) HI.Close else HI.Add, contentDescription = if (creating) "Annuler" else "Nouvelle playlist", tint = Txt, modifier = Modifier.size(20.dp)) }
                }
                if (libFlags.folders) FolderChips(trailing = if (canWrite && !libFlags.refonte) plus else null)
                else if (canWrite && !libFlags.refonte) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) { plus() }
                if (creating && !libFlags.refonte) {
                    Spacer(Modifier.height(8.dp))
                    NewPlaylistRow(dashed = true) { name -> creating = false; PlaylistEdit.createWith(name, emptyList()) }
                }
            }
            // grille 2 colonnes
            // refonte : « Titres likés » est la première tuile de la grille
            val sorted = list.distinctBy { it.id }.let { l -> l.filter { it.id in pinIds }.sortedBy { pinIds.indexOf(it.id) } + l.filter { it.id !in pinIds } }
            val top = folderSel == null || !libFlags.folders
            // « Diamants » juste après Titres likés, dès qu'un son est en diamant
            val dia = if (top && diaN > 0) listOf(diamondsPlaylist(diaN)) else emptyList()
            val grid = (if (libFlags.refonte && top) listOf(FavoritesPlaylist) else emptyList()) + dia + sorted
            itemsIndexed(grid.chunked(2), key = { _, row -> row.first().id }) { ri, row ->
                Row(Modifier.animateItem().cascadeIn(ri + 2, "plrow" + row.first().id), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    row.forEach { p ->
                        PlaylistCard(p, Modifier.weight(1f), onLong = if ((libFlags.folders || libFlags.refonte) && p.id != FAVORITES_ID && p.id != DIAMONDS_ID) ({ PlaylistFolders.editing.value = p }) else null) { onOpen(p) }
                    }
                    if (row.size == 1) Spacer(Modifier.weight(1f))
                }
            }
            item {
                Spacer(Modifier.height(12.dp))
                Text(
                    "Se déconnecter de Spotify",
                    color = Txt3, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.clip(RoundedCornerShape(8.dp)).bounceClick(pressedScale = 0.96f) {
                        SpotifyAuth.logout(); PlaylistStore.clear()
                    }.padding(vertical = 8.dp),
                )
            }
        }
    }
    }
    }
}

/** Raccourci fin de la Biblio (DJ Hush, Tous tes sons…). */
@Composable
private fun LibChip(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, onClick: () -> Unit) {
    Row(
        Modifier.height(44.dp).clip(PillShape).background(Color.White.copy(alpha = 0.08f))
            .bounceClick(pressedScale = 0.96f, onClick = onClick).padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = Txt, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Text(label, color = Txt, fontSize = 14.sp, fontWeight = FontWeight.Bold, maxLines = 1)
    }
}

/** Tuile de la Biblio (Ma musique, Fichiers locaux). */
@Composable
private fun LibTile(title: String, sub: String, icon: androidx.compose.ui.graphics.vector.ImageVector, brush: androidx.compose.ui.graphics.Brush, modifier: Modifier, onClick: () -> Unit) {
    val shape = Rounded(20)
    Column(
        modifier.height(104.dp).studioShadow(14.dp, shape).clip(shape).background(brush).glare()
            .glass(shape, fill = 0.02f, edge = 0.16f)
            .bounceClick(pressedScale = 0.96f, onClick = onClick).padding(14.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Icon(icon, contentDescription = null, tint = Txt, modifier = Modifier.size(26.dp))
        Column {
            Text(title, color = Txt, fontSize = 17.sp, fontWeight = Wt.ExtraBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(sub, color = Txt.copy(alpha = 0.82f), fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

/** Grande carte « Ma musique » (tes favoris Spotify). */
@Composable
private fun FavoritesCard(onClick: () -> Unit) {
    val shape = Rounded(18)
    Row(
        Modifier.fillMaxWidth().clip(shape)
            .background(flatOr(listOf(Color(0xFF5B3CF0).copy(alpha = 0.85f), Color(0xFFE0458B).copy(alpha = 0.85f)), flat = androidx.compose.ui.graphics.lerp(Ok, Color.Black, 0.55f)))
            .glass(shape, fill = 0.04f, edge = 0.16f)
            .bounceClick(pressedScale = 0.97f, onClick = onClick)
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(52.dp).clip(RoundedCornerShape(12.dp)).background(Color.White.copy(alpha = 0.18f)), contentAlignment = Alignment.Center) {
            Icon(HI.Heart, contentDescription = null, tint = Txt, modifier = Modifier.size(28.dp))
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text("Ma musique", color = Txt, fontSize = 17.sp, fontWeight = Wt.ExtraBold)
            Text("Tes titres favoris sur Spotify", color = Txt.copy(alpha = 0.8f), fontSize = 13.sp)
        }
    }
}

@Composable
private fun PlaylistCard(p: MusicApi.Playlist, modifier: Modifier, onLong: (() -> Unit)? = null, onClick: () -> Unit) {
    val ctx = LocalContext.current
    val nowId by NowPlaylist.id.collectAsState()
    val st by Player.state.collectAsState()
    val isNow = nowId == p.id
    var mosaic by remember(p.id) { mutableStateOf<List<String>>(emptyList()) }
    val art = rememberPlaylistArt(p)
    if (art == null && p.id != FAVORITES_ID && p.id != DIAMONDS_ID) LaunchedEffect(p.id) { mosaic = MosaicCache.get(ctx, p.id) }
    // ombre aux couleurs de la pochette, comme dans Apple Music
    val refonte = com.theo.remote.Features.flags.collectAsState().value.refonte
    val glow = if (refonte) Color.Transparent else rememberUrlCoverColors((art as? String) ?: p.coverUrl ?: mosaic.firstOrNull()).a
    var coverAt by remember { mutableStateOf(androidx.compose.ui.geometry.Rect.Zero) }
    Column(modifier.bounceClick(pressedScale = 0.95f, onLongClick = onLong) { PlaylistAnchor.set(p.id, coverAt); onClick() }.padding(bottom = 6.dp)) {
        Box(Modifier.fillMaxWidth().aspectRatio(1f).onGloballyPositioned { coverAt = it.boundsInWindow() }.studioShadow(20.dp, Rounded(18), ambientColor = glow, spotColor = glow).clip(Rounded(18))) {
            if (p.id == FAVORITES_ID) LikedArt(14.dp, Modifier.fillMaxSize())
            else if (p.id == DIAMONDS_ID) DiamondArt(16.dp, Modifier.fillMaxSize())
            else if (art != null) Cover(model = art, radius = 16.dp, modifier = Modifier.fillMaxSize().then(if (refonte) Modifier else Modifier.glare()))
            else Mosaic(mosaic, 16.dp, Modifier.fillMaxSize())
            if (isNow) Box(
                Modifier.align(Alignment.BottomEnd).padding(8.dp).size(30.dp).clip(PillShape).background(Color(0x99000000)),
                contentAlignment = Alignment.Center,
            ) { EqBars(playing = st.isPlaying, height = 12.dp) }
        }
        Spacer(Modifier.height(8.dp))
        Text(p.name, color = Txt, fontSize = 15.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(
            (if (p.id == FAVORITES_ID) "Tes likes Spotify" else if (p.id == DIAMONDS_ID) "${p.count} masterclass" else "${p.count} titre${if (p.count > 1) "s" else ""}") + if (isNow) " · en cours" else "",
            color = Txt2, fontSize = if (refonte) 13.sp else 12.sp,
        )
    }
}

// ---------------------------------------------------------------- une playlist

/** Identifiant spécial : « Ma musique » (tes favoris Spotify) s'ouvre comme une playlist. */
const val FAVORITES_ID = "__favorites"
val FavoritesPlaylist = MusicApi.Playlist(FAVORITES_ID, "Titres likés", 0, null)

/** Titres likés et MASTERCLASS : déjà rangés du plus récent au plus ancien. */
private fun isVirtId(id: String) = id == FAVORITES_ID || id == DIAMONDS_ID

/** Identifiant spécial : la playlist « Diamants » (tous tes sons notés en diamant). */
const val DIAMONDS_ID = "__diamonds"
fun diamondsPlaylist(count: Int) = MusicApi.Playlist(DIAMONDS_ID, "MASTERCLASS", count, null)

private enum class Sort(val label: String) { Recent("Ordre"), Newest("Derniers ajoutés"), Oldest("Premiers ajoutés"), EnergyUp("Calme → énervé"), EnergyDown("Énervé → calme"), Title("Titre"), Artist("Artiste"), Album("Album"), Duration("Durée"), Rating("Ta note") }

/**
 * Énergie d'un son, estimée d'après ce que Spotify donne : le tempo surtout, un peu plus pour une tonalité
 * majeure, un peu plus pour un son explicite. null = Spotify ne connaît pas son tempo (rangé à la fin).
 */
private fun energyOf(r: MusicApi.Result): Float? {
    val b = r.bpm ?: return null
    var e = b
    if (r.keyScale == "MAJOR") e += 4f
    if (r.explicit) e += 3f
    return e
}

/** Tri par énergie (les sons sans tempo connu restent à la fin, dans leur ordre). */
private fun byEnergy(list: List<MusicApi.Result>, up: Boolean): List<MusicApi.Result> {
    val (known, unknown) = list.partition { energyOf(it) != null }
    val sorted = if (up) known.sortedBy { energyOf(it) } else known.sortedByDescending { energyOf(it) }
    return sorted + unknown
}

@Composable
fun PlaylistScreen(p: MusicApi.Playlist, s: Player.State, onBack: () -> Unit) {
    val isFav = p.id == FAVORITES_ID
    // « Diamants » : playlist propre à Hush, en lecture seule (comme Titres likés)
    val isDia = p.id == DIAMONDS_ID
    val isVirt = isFav || isDia
    var tracks by remember(p.id) { mutableStateOf(cachedTracks[p.id] ?: emptyList()) }
    var next by remember(p.id) { mutableStateOf(cachedNext[p.id]) }
    var started by remember(p.id) { mutableStateOf(cachedTracks.containsKey(p.id)) }
    var loading by remember(p.id) { mutableStateOf(false) }
    var error by remember(p.id) { mutableStateOf<String?>(null) }
    // depuis 2026, Spotify ne donne les sons que des playlists qui t'appartiennent (les autres se lancent quand même)
    var notMine by remember(p.id) { mutableStateOf(false) }
    // (propriétaire de la playlist, compte connecté à Hush, est-ce le même)
    var ownerInfo by remember(p.id) { mutableStateOf<Triple<String, String, Boolean>?>(null) }
    LaunchedEffect(notMine) {
        if (notMine) {
            ownerInfo = MusicApi.ownerCheck(p.id)
            ownerInfo?.let { com.theo.remote.Player.log("Playlist ${p.name} : propriétaire « ${it.first} », connecté « ${it.second} », même compte = ${it.third}") }
        }
    }
    /** Affichée depuis la copie gardée sur le téléphone (pas de réseau). */
    var offlineCopy by remember(p.id) { mutableStateOf(false) }
    val online by Net.online.collectAsState()

    var name by remember(p.id) { mutableStateOf(p.name) }
    var editing by remember(p.id) { mutableStateOf(false) }
    // sélection multiple : appui long sur un son, puis on coche les autres
    var selection by remember(p.id) { mutableStateOf<Set<MusicApi.Result>>(emptySet()) }
    val selecting = selection.isNotEmpty()
    LaunchedEffect(selecting) { SelectionMode.active.value = selecting }
    androidx.compose.runtime.DisposableEffect(p.id) { onDispose { SelectionMode.active.value = false } }
    androidx.activity.compose.BackHandler(enabled = selecting) { selection = emptySet() }
    val selHaptic = rememberHaptic()
    var confirmDelete by remember(p.id) { mutableStateOf(false) }
    var filter by remember(p.id) { mutableStateOf("") }
    val sortPrefs = LocalContext.current.getSharedPreferences("playlist_sort", android.content.Context.MODE_PRIVATE)
    var sort by remember(p.id) {
        val saved = sortPrefs.getString(p.id, null)?.let { n -> Sort.entries.firstOrNull { it.name == n } }
        val def = if (com.theo.remote.Features.flags.value.newestFirst && !isVirtId(p.id)) Sort.Newest else Sort.Recent
        mutableStateOf(saved ?: def)
    }
    LaunchedEffect(sort) { sortPrefs.edit().putString(p.id, sort.name).apply() }
    val canWrite by SpotifyAuth.canWrite.collectAsState()
    val flags by com.theo.remote.Features.flags.collectAsState()
    val pctx = LocalContext.current
    var preview by remember(p.id) { mutableStateOf<List<MusicApi.Result>>(emptyList()) }
    // tes fichiers locaux rangés dans cette playlist (visibles seulement dans Hush)
    val attachedMap by com.theo.remote.LocalMusic.attached.collectAsState()
    val locals = if (isVirt) emptyList() else attachedMap[p.id].orEmpty().mapNotNull { com.theo.remote.LocalMusic.byId(it) }
    val nowLocal by com.theo.remote.LocalPlayer.now.collectAsState()
    LaunchedEffect(p.id) { if (tracks.isEmpty()) preview = PlaylistDisk.get(pctx, p.id) }
    val list = rememberLazyListState()
    DismissWhenAtTop(list)
    val scope = rememberCoroutineScope()

    fun loadMore() {
        if (loading || (started && next == null)) return
        loading = true
        error = null
        scope.launch {
            try {
                val page = if (isFav) MusicApi.favoritesPage(if (started) next else null)
                else if (isDia) MusicApi.TrackPage(com.theo.remote.DiamondList.tracks(pctx), null)
                else MusicApi.playlistPage(p.id, if (started) next else null)
                tracks = tracks + page.tracks
                next = page.next
                started = true
                cachedTracks[p.id] = tracks
                cachedNext[p.id] = next
                if (next == null || tracks.size <= 100) PlaylistDisk.put(pctx, p.id, tracks)
                offlineCopy = false
            } catch (e: Exception) {
                // pas de réseau : on affiche la dernière version gardée sur le téléphone
                val saved = if (!started) PlaylistFull.known(pctx, PlaylistFull.key(p.id, isFav)) ?: PlaylistDisk.get(pctx, p.id).ifEmpty { null } else null
                if (saved != null) {
                    tracks = saved; next = null; started = true; offlineCopy = true
                } else if (Net.online.value && !isVirt && (e.message.orEmpty().contains("Forbidden", true) || e.message.orEmpty().contains("403"))) {
                    notMine = true; started = true; next = null
                    com.theo.remote.Player.log("Playlist ${p.name} : sons refusés par Spotify (${e.message})")
                } else error = if (!Net.online.value) OFFLINE_MSG else netError(e)
            }
            loading = false
        }
    }

    LaunchedEffect(p.id) { if (!started) loadMore() }
    // le réseau revient : on recharge la vraie version
    LaunchedEffect(online) { if (online && offlineCopy) { tracks = emptyList(); started = false; next = null; error = null; loadMore() } }
    // on charge toute la playlist en fond, pour que l'aléatoire tire dans tous les sons sans attendre
    // Diamants : un son mis en diamant (ou retiré) met la playlist à jour tout de suite
    if (isDia) {
        val ratingsLive by com.theo.remote.Ratings.items.collectAsState()
        val diaKeys = remember(ratingsLive) { com.theo.remote.DiamondList.entries().map { it.key } }
        LaunchedEffect(diaKeys) {
            if (started) { tracks = com.theo.remote.DiamondList.tracks(pctx); cachedTracks[p.id] = tracks }
        }
    }
    // la playlist entière (gardée sur le téléphone, puis rafraîchie) : un tri par date d'ajout est juste tout de suite,
    // sans attendre que toutes les pages soient chargées
    var fullList by remember(p.id) { mutableStateOf<List<MusicApi.Result>?>(null) }
    LaunchedEffect(p.id) {
        if (isDia) return@LaunchedEffect
        val key = PlaylistFull.key(p.id, isFav)
        fullList = PlaylistFull.known(pctx, key)
        kotlinx.coroutines.delay(500)
        PlaylistFull.fetch(pctx, key) { n -> if (isFav) MusicApi.favoritesPage(n) else MusicApi.playlistPage(p.id, n) }?.let { fullList = it }
    }

    /** Playlist + fichiers locaux : on charge tout puis Hush enchaîne Spotify et local. */
    fun playMixed(shuffle: Boolean, startLocal: Int = -1, startTrack: String? = null, viaSpotify: Boolean = true) {
        // Spotify : Ma musique = tes Titres likés, lus par Spotify comme une playlist (suivant instantané)
        if (isFav && startLocal < 0 && locals.isEmpty()) {
            NowPlaylist.set(null)
            Player.spPlayLiked(shuffle, startTrack?.takeIf { com.theo.remote.SpotifyApi.isId(it) })
            return
        }
        fun T(r: MusicApi.Result) = com.theo.remote.LocalMusic.Entry.T(r)
        fun L(t: com.theo.remote.LocalMusic.Track) = com.theo.remote.LocalMusic.Entry.L(t)
        fun mix(l: List<com.theo.remote.LocalMusic.Entry>) = com.theo.remote.SmartShuffle.order(l,
            { e -> when (e) { is com.theo.remote.LocalMusic.Entry.L -> e.t.title; is com.theo.remote.LocalMusic.Entry.T -> e.r.title } },
            { e -> when (e) { is com.theo.remote.LocalMusic.Entry.L -> e.t.artist; is com.theo.remote.LocalMusic.Entry.T -> e.r.artistLine } })
        // on lance tout de suite avec ce qui est déjà chargé, le reste arrive en arrière-plan
        val loaded = tracks.ifEmpty { preview }
        val needAll = startLocal >= 0 || loaded.isEmpty()
        suspend fun page(n: String?) = if (isFav) MusicApi.favoritesPage(n)
            else if (isDia) MusicApi.TrackPage(com.theo.remote.DiamondList.tracks(pctx), null)
            else MusicApi.playlistPage(p.id, n)
        scope.launch {
            // Diamants : toute la liste est déjà là, Hush la mélange et l'enchaîne
            if (isDia && shuffle) {
                val all = loaded.ifEmpty { com.theo.remote.DiamondList.tracks(pctx) }
                if (all.isEmpty()) return@launch
                val entries = all.distinctBy { it.id }.map { T(it) }
                Player.setShuffle(false)
                NowPlaylist.set(p.id)
                com.theo.remote.MixQueue.play(pctx, mix(entries), 0, original = entries)
                Player.markShuffle(true)
                return@launch
            }
            // aléatoire : on tire dans TOUTE la playlist, pas seulement dans la première page chargée
            // (avant, le premier son sortait toujours des ~20 premiers, d'où les mêmes sons qui revenaient)
            if (shuffle && startLocal < 0 && locals.isEmpty() && !isFav) {
                val key = PlaylistFull.key(p.id, isFav)
                val all = PlaylistFull.known(pctx, key)
                    ?: (if (next == null && loaded.isNotEmpty()) loaded else null)
                    ?: run { Player.showToast("Mélange de toute la playlist…"); PlaylistFull.fetch(pctx, key) { page(it) } ?: loaded }
                if (all.isEmpty()) return@launch
                val entries = all.distinctBy { it.id }.map { T(it) }
                val mixed = mix(entries).mapNotNull { (it as? com.theo.remote.LocalMusic.Entry.T)?.r }
                Player.setShuffle(false)
                NowPlaylist.set(p.id)
                Player.spPlayOrdered(mixed, 0, "Playlist $name")
                Player.markShuffle(true)
                return@launch
            }
            if (shuffle && startLocal < 0) {
                val key = PlaylistFull.key(p.id, isFav)
                val known = PlaylistFull.known(pctx, key)
                // jamais vue en entier : on attend la liste complète (sinon le 1er son sortirait toujours du début)
                // pas encore en mémoire : le mélange de Hush démarre tout de suite avec ce qui est déjà chargé,
                // puis toute la playlist est mélangée dans la suite dès qu'elle arrive (pochettes dans la file, artistes espacés)
                if (known == null && loaded.isNotEmpty()) {
                    val first = loaded.distinctBy { it.id }.map { T(it) } + locals.map { L(it) }
                    Player.setShuffle(false)
                    NowPlaylist.set(p.id)
                    com.theo.remote.MixQueue.play(pctx, mix(first), 0, original = first)
                    Player.markShuffle(true)
                    val full = PlaylistFull.fetch(pctx, key) { page(it) } ?: return@launch
                    val ids = loaded.map { it.id }.toHashSet()
                    val added = full.filter { it.id !in ids }
                    if (added.isNotEmpty() && NowPlaylist.id.value == p.id) com.theo.remote.MixQueue.extend(added.map { T(it) }, true)
                    return@launch
                }
                val all = known ?: run {
                    Player.showToast("Mélange de toute la playlist…")
                    PlaylistFull.fetch(pctx, key) { page(it) } ?: loaded
                }
                if (all.isEmpty() && locals.isEmpty()) return@launch
                val entries = all.distinctBy { it.id }.map { T(it) } + locals.map { L(it) }
                Player.setShuffle(false)
                NowPlaylist.set(p.id)
                com.theo.remote.MixQueue.play(pctx, mix(entries), 0, original = entries)
                Player.markShuffle(true)
                // liste reprise de la mémoire : on vérifie en fond s'il y a de nouveaux sons et on les glisse dans la suite
                if (known != null) {
                    val fresh = PlaylistFull.fetch(pctx, key) { page(it) } ?: return@launch
                    val ids = all.map { it.id }.toHashSet()
                    val added = fresh.filter { it.id !in ids }
                    if (added.isNotEmpty() && NowPlaylist.id.value == p.id) com.theo.remote.MixQueue.extend(added.map { T(it) }, true)
                }
                return@launch
            }
            var first = loaded
            var n = if (tracks.isEmpty()) null else next
            if (needAll) {
                // il faut tout avoir pour savoir où se trouve un fichier local (il est à la fin)
                first = tracks
                n = next
                if (!started) { val pg = runCatching { page(null) }.getOrNull(); if (pg != null) { first = pg.tracks; n = pg.next } }
                var guard = 0
                while (startLocal >= 0 && n != null && guard < 40) {
                    val pg = runCatching { page(n) }.getOrNull() ?: break
                    first = first + pg.tracks; n = pg.next; guard++
                }
            }
            val tail = if (n == null) locals.map { L(it) } else emptyList()
            val entries = first.map { T(it) } + tail
            val list = if (shuffle) mix(entries) else entries
            val start = when {
                startLocal >= 0 -> first.size + startLocal
                // un son touché dans la liste : la playlist part de lui, dans son ordre
                startTrack != null -> first.indexOfFirst { it.id == startTrack }.coerceAtLeast(0)
                else -> 0
            }
            Player.setShuffle(false)
            NowPlaylist.set(p.id)
            com.theo.remote.MixQueue.play(pctx, list, if (shuffle) 0 else start, original = if (shuffle) entries else null)
            Player.markShuffle(shuffle)
            // la suite de la playlist (pages suivantes + tes fichiers locaux)
            if (n != null) {
                var more = emptyList<MusicApi.Result>()
                var guard = 0
                while (n != null && guard < 40) {
                    val pg = runCatching { page(n) }.getOrNull() ?: break
                    more = more + pg.tracks; n = pg.next; guard++
                }
                if (NowPlaylist.id.value == p.id) com.theo.remote.MixQueue.extend(more.map { T(it) } + locals.map { L(it) }, shuffle)
            }
        }
    }

    /** Lit une liste dans l'ordre affiché (ex. tri par énergie), à partir d'un son. Hush enchaîne lui-même. */
    fun playInOrder(list: List<MusicApi.Result>, start: Int) {
        if (list.isEmpty()) return
        // que des sons Spotify : c'est Spotify qui lit la liste dans cet ordre et enchaîne lui-même
        // (avant, Hush lançait chaque son un par un et devait guetter la fin : si l'appli dormait, la musique s'arrêtait)
        if (locals.isEmpty() || filter.isNotBlank()) {
            Player.setShuffle(false)
            NowPlaylist.set(p.id)
            Player.spPlayOrdered(list, start.coerceIn(0, list.lastIndex), "Playlist $name")
            Player.markShuffle(false)
            return
        }
        // tes fichiers du téléphone rangés dans cette playlist suivent, à la fin (comme dans la liste affichée)
        val entries = list.map { com.theo.remote.LocalMusic.Entry.T(it) as com.theo.remote.LocalMusic.Entry } +
            (if (filter.isBlank()) locals.map { com.theo.remote.LocalMusic.Entry.L(it) } else emptyList())
        Player.setShuffle(false)
        NowPlaylist.set(p.id)
        com.theo.remote.MixQueue.play(pctx, entries, start.coerceIn(0, entries.lastIndex))
        Player.markShuffle(false)
    }

    // favoris : on charge tout (pour trier et chercher) ; playlists : au fil du défilement
    val nearEnd by remember {
        derivedStateOf {
            val last = list.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            last >= list.layoutInfo.totalItemsCount - 20
        }
    }
    LaunchedEffect(nearEnd, started, next, loading) {
        // une recherche ou un tri dans la playlist : on charge tout
        if (started && next != null && !loading && (isFav || nearEnd || filter.isNotBlank() || sort != Sort.Recent)) {
            if (isFav) kotlinx.coroutines.delay(80)
            loadMore()
        }
    }

    val ratingsNow by com.theo.remote.Ratings.items.collectAsState()
    val shown = remember(tracks, preview, filter, sort, fullList, next, if (sort == Sort.Rating) ratingsNow else null) {
        val q = filter.trim().lowercase()
        val base0 = if (tracks.isEmpty() && !started) preview else tracks
        val fl = fullList
        val base = if ((sort == Sort.Newest || sort == Sort.Oldest) && next != null && fl != null && fl.size > base0.size) fl else base0
        val f = if (q.isEmpty()) base else base.filter {
            it.fullTitle.lowercase().contains(q) || it.artistLine.lowercase().contains(q) || (it.album?.lowercase()?.contains(q) == true)
        }
        when (sort) {
            Sort.Recent -> f
            // par date d'ajout ; sans date, l'ordre de la playlist (les ajouts arrivent à la fin)
            Sort.Newest -> f.withIndex().sortedWith(compareByDescending<IndexedValue<MusicApi.Result>> { it.value.addedAt ?: 0L }.thenByDescending { it.index }).map { it.value }
            Sort.Oldest -> f.withIndex().sortedWith(compareBy<IndexedValue<MusicApi.Result>> { it.value.addedAt ?: 0L }.thenBy { it.index }).map { it.value }
            Sort.Title -> f.sortedBy { it.title.lowercase() }
            Sort.Artist -> f.sortedBy { it.artistLine.lowercase() }
            Sort.Album -> f.sortedBy { (it.album ?: "").lowercase() }
            Sort.Duration -> f.sortedBy { it.durationMs }
            Sort.Rating -> f.sortedByDescending { com.theo.remote.Ratings.track(it.title, it.artistLine)?.stars ?: 0f }
            Sort.EnergyUp -> byEnergy(f, up = true)
            Sort.EnergyDown -> byEnergy(f, up = false)
        }
    }

    fun removeMany(rs: List<MusicApi.Result>) {
        if (rs.isEmpty()) return
        val before = tracks
        val gone = rs.toSet()
        tracks = tracks.filterNot { it in gone }
        cachedTracks[p.id] = tracks
        scope.launch {
            try {
                MusicApi.removeFromPlaylist(p.id, rs)
                PlaylistEdit.refreshLater(null)
                Player.offerUndo(if (rs.size == 1) "Retiré : ${rs[0].fullTitle}" else "${rs.size} sons retirés") {
                    tracks = before
                    cachedTracks[p.id] = before
                    scope.launch {
                        runCatching { MusicApi.addToPlaylist(p.id, rs.map { it.id }) }
                            .onFailure { Player.showToast("Impossible de les remettre") }
                        PlaylistEdit.refreshLater(null)
                    }
                }
            } catch (e: Exception) {
                tracks = before
                cachedTracks[p.id] = before
                Player.showToast(e.message ?: "Échec")
            }
        }
    }

    fun remove(r: MusicApi.Result) {
        val before = tracks
        tracks = tracks.filterNot { it === r }
        cachedTracks[p.id] = tracks
        scope.launch {
            try {
                MusicApi.removeFromPlaylist(p.id, listOf(r))
                PlaylistEdit.refreshLater(null)
                // « Annuler » : on remet le son dans la playlist (Spotify le range à la fin)
                Player.offerUndo("Retiré : ${r.fullTitle}") {
                    tracks = before
                    cachedTracks[p.id] = before
                    scope.launch {
                        runCatching { MusicApi.addToPlaylist(p.id, listOf(r.id)) }
                            .onFailure { Player.showToast("Impossible de le remettre") }
                        PlaylistEdit.refreshLater(null)
                    }
                }
            } catch (e: Exception) {
                tracks = before
                cachedTracks[p.id] = before
                Player.showToast(e.message ?: "Échec")
            }
        }
    }

    fun rename() {
        val n = name.trim()
        editing = false
        if (n.isEmpty() || n == p.name) { name = p.name; return }
        scope.launch {
            try {
                MusicApi.renamePlaylist(p.id, n)
                Player.showToast("Playlist renommée")
                PlaylistEdit.refreshLater(null)
            } catch (e: Exception) {
                name = p.name
                Player.showToast(e.message ?: "Échec")
            }
        }
    }

    // bouton lecture : juste le triangle, qui devient pause quand cette playlist joue
    val nowPl by NowPlaylist.id.collectAsState()
    val thisPlaying = nowPl == p.id && s.isPlaying
    val startPlaylist: () -> Unit = {
        // tri par énergie : on lit la playlist dans cet ordre-là (montée ou descente en puissance)
        if (sort != Sort.Recent) playInOrder(shown, 0)
        // favoris et playlists avec fichiers locaux : Hush enchaîne lui-même toute la liste
        // Hush enchaîne lui-même la playlist : ça démarre direct, et la file se réordonne au doigt
        else if (!notMine && (locals.isNotEmpty() || isVirt || com.theo.remote.Features.flags.value.hushChain)) playMixed(false)
        else {
            Player.setShuffle(false)
            NowPlaylist.set(p.id)
            Player.playPlaylist(p.name, p.id.takeIf { !isFav })
        }
    }
    val headColors = rememberUrlCoverColors(p.coverUrl)
    val flyFromRect = remember(p.id) { if (com.theo.remote.Features.flags.value.coverMorph) PlaylistAnchor.take(p.id) else null }
    val plGlass = rememberBackdrop()
    // look BitChord : la page prend la couleur de la pochette, et la pochette touche les bords
    val chordLook = flags.look == "bitchord"
    val hero = chordLook && flags.chord.pageArt && !editing
    val pageBg = if (chordLook && isFav) Color(0xFF2A0A10) else if (!chordLook || p.coverUrl == null) Ink else androidx.compose.ui.graphics.lerp(headColors.b, Color.Black, 0.66f)
    Box(Modifier.fillMaxSize().then(if (chordLook) Modifier.background(pageBg) else Modifier)) {
    LazyColumn(
        Modifier.fillMaxSize().backdropSource(plGlass).then(if (hero) Modifier else Modifier.statusBarsPadding()),
        state = list,
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 0.dp, bottom = 190.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        item(key = "header") {
            // place des boutons du haut (ils flottent au-dessus de la liste, voir plus bas)
            if (hero) {
                val heroMosaic = remember(tracks.size, preview.size) { (tracks.ifEmpty { preview }).mapNotNull { it.coverUrl }.distinct().take(4) }
                val heroArt = rememberPlaylistArt(p)
                val wide = Modifier.bleed(20.dp).aspectRatio(1f).fadeDown(0.58f)
                when {
                    isDia -> DiamondArt(0.dp, wide)
                    isFav -> LikedArt(0.dp, wide)
                    heroArt != null -> Cover(model = heroArt, radius = 0.dp, modifier = wide)
                    else -> Mosaic(heroMosaic, 0.dp, wide)
                }
            } else {
            Spacer(Modifier.height(50.dp))
            Spacer(Modifier.height(6.dp))
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                if (isDia) {
                    DiamondArt(18.dp, Modifier.flyFrom(flyFromRect).size(240.dp).studioShadow(34.dp, Rounded(18), ambientColor = DiaA, spotColor = DiaA))
                } else if (isFav && flags.refonte) {
                    LikedArt(16.dp, Modifier.size(240.dp).studioShadow(30.dp, RoundedCornerShape(16.dp)))
                } else if (isFav) {
                    Box(
                        Modifier.size(240.dp).studioShadow(30.dp, Rounded(14)).clip(Rounded(14))
                            .background(flatOr(listOf(Color(0xFF5B3CF0), Color(0xFFE0458B)), flat = androidx.compose.ui.graphics.lerp(Ok, Color.Black, 0.55f))),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(HI.Heart, contentDescription = null, tint = Txt, modifier = Modifier.size(88.dp))
                    }
                } else {
                    val headerMosaic = remember(tracks.size, preview.size) { (tracks.ifEmpty { preview }).mapNotNull { it.coverUrl }.distinct().take(4) }
                    val art = rememberPlaylistArt(p)
                    val canCover = flags.playlistCovers
                    val pick = { com.theo.remote.PlaylistCovers.editing.value = p.id to name }
                    Box(Modifier.clip(Rounded(18)).bounceClick(enabled = canCover, pressedScale = 0.98f, onLongClick = pick) { if (editing) pick() }) {
                        // ouverte depuis la grille : la pochette grandit depuis sa place dans la grille
                        val glow = if (flags.refonte) Color.Black else headColors.a
                        if (art != null) Cover(model = art, radius = 18.dp, modifier = Modifier.flyFrom(flyFromRect).size(240.dp).studioShadow(34.dp, Rounded(18), ambientColor = glow, spotColor = glow).clip(Rounded(18)).then(if (flags.refonte) Modifier else Modifier.glare()))
                        else Mosaic(headerMosaic, 18.dp, Modifier.flyFrom(flyFromRect).size(240.dp).studioShadow(34.dp, Rounded(18), ambientColor = glow, spotColor = glow))
                    }
                }
            }
            }
            if (editing && !isFav && flags.playlistCovers) {
                Box(Modifier.fillMaxWidth().padding(top = 10.dp), contentAlignment = Alignment.Center) {
                    Text(
                        "Changer la pochette", color = Txt2, fontSize = 15.sp, fontWeight = FontWeight.Bold,
                        modifier = Modifier.clip(RoundedCornerShape(8.dp))
                            .bounceClick(pressedScale = 0.96f) { com.theo.remote.PlaylistCovers.editing.value = p.id to name }.padding(6.dp),
                    )
                }
            }
            Spacer(Modifier.height(if (hero) 0.dp else 20.dp))
            if (editing) {
                val shape = Rounded(14)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(Modifier.weight(1f).height(50.dp).glass(shape, fill = 0.10f, edge = 0.18f).padding(horizontal = 16.dp), contentAlignment = Alignment.CenterStart) {
                        androidx.compose.foundation.text.BasicTextField(
                            value = name,
                            onValueChange = { name = it.take(80) },
                            singleLine = true,
                            textStyle = androidx.compose.ui.text.TextStyle(color = Txt, fontSize = 20.sp, fontWeight = Wt.ExtraBold),
                            cursorBrush = androidx.compose.ui.graphics.SolidColor(Txt),
                            keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(imeAction = androidx.compose.ui.text.input.ImeAction.Done),
                            keyboardActions = androidx.compose.foundation.text.KeyboardActions(onDone = { rename() }),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    PillButton("OK") { rename() }
                }
            } else {
                // titre centré sous la pochette
                Text(
                    name, color = Txt, fontSize = 26.sp, lineHeight = 32.sp, fontWeight = if (flags.refonte) Wt.ExtraBold else Wt.Black, maxLines = 2, overflow = TextOverflow.Ellipsis, letterSpacing = if (flags.refonte) (-0.5).sp else androidx.compose.ui.unit.TextUnit.Unspecified,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center, modifier = Modifier.fillMaxWidth(),
                )
            }
            val count = if (isVirt) tracks.size else p.count
            // durée totale : dès que toute la playlist est connue
            val totalMs = remember(fullList, tracks, next, locals) {
                val all = fullList ?: tracks.takeIf { next == null }
                all?.sumOf { it.durationMs }?.plus(locals.sumOf { it.durationMs })
            }
            val durTxt = if (flags.playlistDuration && totalMs != null && totalMs > 0 && !isDia) " · " + totalDuration(totalMs) else ""
            Text(
                textAlign = androidx.compose.ui.text.style.TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                text = 
                if (isDia) (if (started) "$count son${if (count > 1) "s" else ""} · tes masterclass" else "Tes masterclass")
                else if (isFav) "$count titre${if (count > 1) "s" else ""}" + if (next != null) " · chargement…" else "" else "${p.count} titre${if (p.count > 1) "s" else ""}" + (if (locals.isNotEmpty()) " + ${locals.size} fichier${if (locals.size > 1) "s" else ""} local${if (locals.size > 1) "aux" else ""}" else "") + durTxt,
                color = Txt2, fontSize = if (flags.refonte) 14.sp else 13.sp,
            )
            Spacer(Modifier.height(if (flags.refonte) 18.dp else 16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(if (flags.refonte) 12.dp else 10.dp), verticalAlignment = Alignment.CenterVertically) {
                val startShuffle: () -> Unit = {
                    // vrai aléatoire sur toute la playlist (pas une file d'attente) : Hush mélange tout, le bouton du lecteur reste actif
                    val all = tracks.ifEmpty { preview }
                    if (!notMine && (locals.isNotEmpty() || isVirt || (com.theo.remote.Features.flags.value.smartShuffle && all.size >= 3))) playMixed(true)
                    else {
                        NowPlaylist.set(p.id)
                        Player.playPlaylistShuffled(p.name, p.id.takeIf { !isFav })
                    }
                }
                if (chordLook) {
                    Spacer(Modifier.weight(1f))
                    ShuffleCircle(active = nowPl == p.id && s.shuffle) { startShuffle() }
                    Spacer(Modifier.width(6.dp))
                    PlayCircle(thisPlaying) { if (nowPl == p.id && s.track != null) Player.playPause() else startPlaylist() }
                    // de quoi garder le bouton lecture au milieu
                    Spacer(Modifier.width(68.dp))
                    Spacer(Modifier.weight(1f))
                } else if (flags.playIconOnly) {
                    // boutons ronds, calés à droite : aléatoire puis lecture
                    Spacer(Modifier.weight(1f))
                    ShuffleCircle(active = nowPl == p.id && s.shuffle) { startShuffle() }
                    PlayCircle(thisPlaying) {
                        // déjà lancée : pause / reprise ; sinon on la lance
                        if (nowPl == p.id && s.track != null) Player.playPause() else startPlaylist()
                    }
                } else {
                    ActionPill(HI.Play, if (flags.refonte) "Lecture" else "Lire", filled = true, modifier = Modifier.weight(1f)) { startPlaylist() }
                    ActionPill(HI.Shuffle, "Aléatoire", filled = false, modifier = Modifier.weight(1f)) { startShuffle() }
                }
            }
            if (editing) {
                Spacer(Modifier.height(12.dp))
                Text(
                    if (confirmDelete) "Touche encore pour supprimer définitivement" else "Supprimer la playlist",
                    color = Ko, fontSize = 15.sp, fontWeight = FontWeight.Bold,
                    modifier = Modifier.clip(RoundedCornerShape(8.dp)).bounceClick(pressedScale = 0.96f) {
                        if (!confirmDelete) confirmDelete = true else scope.launch {
                            try {
                                MusicApi.deletePlaylist(p.id)
                                Player.showToast("Playlist supprimée")
                                onBack()
                                PlaylistEdit.refreshLater(p.id)
                            } catch (e: Exception) {
                                Player.showToast(e.message ?: "Échec")
                            }
                        }
                    }.padding(vertical = 6.dp),
                )
            }
            // reprise exacte : là où tu t'étais arrêté
            val spots by com.theo.remote.PlaylistResume.spots.collectAsState()
            val spot = if (!isVirt && flags.resumePlaylist) spots[p.id] else null
            val spotIdx = remember(spot, tracks.size) { spot?.let { com.theo.remote.PlaylistResume.indexIn(it, tracks) } ?: -1 }
            if (spot != null && spotIdx >= 0) {
                Spacer(Modifier.height(12.dp))
                val shape = BtnShape
                Row(
                    Modifier.fillMaxWidth().clip(shape).glass(shape, fill = 0.08f, edge = 0.14f)
                        .bounceClick(pressedScale = 0.98f) { com.theo.remote.PlaylistResume.resume(pctx, p.id, tracks) }
                        .padding(horizontal = 16.dp, vertical = 11.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(HI.Play, contentDescription = null, tint = Txt, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        "Reprendre · ${spot.title} · ${spot.posMs / 60000}:${"%02d".format((spot.posMs / 1000) % 60)}",
                        color = Txt, fontSize = 15.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Text("Oublier", color = Txt2, fontSize = 13.sp, fontWeight = FontWeight.Bold,
                        modifier = Modifier.clip(RoundedCornerShape(8.dp)).bounceClick { com.theo.remote.PlaylistResume.forget(p.id) }.padding(4.dp))
                }
            }
            if (isFav || flags.playlistSort) {
                Spacer(Modifier.height(16.dp))
                val shape = Rounded(14)
                Row(
                    Modifier.fillMaxWidth().height(46.dp).glass(shape, fill = 0.08f, edge = 0.14f).padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(HI.Search, contentDescription = null, tint = Txt2, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Box(Modifier.weight(1f)) {
                        if (filter.isEmpty()) Text(if (isFav) "Chercher dans tes favoris" else "Chercher dans la playlist", color = Txt3, fontSize = 15.sp)
                        androidx.compose.foundation.text.BasicTextField(
                            value = filter,
                            onValueChange = { filter = it },
                            singleLine = true,
                            textStyle = androidx.compose.ui.text.TextStyle(color = Txt, fontSize = 15.sp, fontWeight = FontWeight.SemiBold),
                            cursorBrush = androidx.compose.ui.graphics.SolidColor(Txt),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
                androidx.compose.foundation.lazy.LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(Sort.entries.filter { it != Sort.EnergyUp && it != Sort.EnergyDown && it != Sort.Duration }) { o ->
                        val on = o == sort
                        val shape2 = PillShape
                        Box(
                            Modifier.clip(shape2)
                                .then(if (on) Modifier.background(Txt) else Modifier.glass(shape2, fill = 0.08f, edge = 0.14f))
                                .bounceClick { sort = o }
                                .padding(horizontal = 16.dp, vertical = 8.dp),
                        ) {
                            Text(o.label, color = if (on) Ink else Txt, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
        }

        itemsIndexed(shown, key = { i, r -> "$i-${r.id}-${r.itemId}" }) { idx, r ->
            val playing = s.launch?.trackId == r.id && s.launch.status != Player.LaunchStatus.NoChange
            val picked = r in selection
            val bg by animateColorAsState(
                when { picked -> Ok.copy(alpha = 0.16f); playing -> Color.White.copy(alpha = 0.08f); else -> Color.Transparent },
                tween(200), label = "rowBg",
            )
            SwipeToQueue(r, Modifier.animateItem().cascadeIn(idx, p.id + idx), enabled = !editing && !selecting) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(bg)
                    .diamondFrame(r.title, r.artistLine, 12.dp, row = true)
                    .bounceClick(pressedScale = 0.97f, onLongClick = {
                        // appui long : on commence (ou complète) une sélection ; le menu du son reste dans la barre « Plus »
                        if (flags.multiSelect && !editing) { selHaptic(); selection = selection + r } else TrackMenu.open(r)
                    }, onDoubleClick = if (flags.doubleTapRow && !selecting && !editing) ({ Player.spLikeTrack(r.id, r.title, r.artistLine) }) else null) {
                        // en sélection : toucher coche / décoche
                        if (selecting) { selection = if (picked) selection - r else selection + r; return@bounceClick }
                        // le son touché lance la playlist à partir de lui (la suite enchaîne)
                        val all = tracks.ifEmpty { preview }
                        val at = all.indexOfFirst { it.id == r.id }
                        when {
                            // tri par énergie : la suite suit l'ordre affiché
                            sort != Sort.Recent -> playInOrder(shown, idx)
                            at < 0 -> Player.play(r)
                            // playlist Spotify simple : Spotify la lit dans son ordre, on saute juste au son touché
                            !isVirt && locals.isEmpty() -> {
                                NowPlaylist.set(p.id)
                                val occ = all.take(at).count { it.title.equals(r.title, true) }
                                Player.playPlaylistFrom(p.name, r.fullTitle, r.title, occ, p.id.takeIf { !isFav }, trackId = r.id) { playMixed(false, startTrack = r.id) }
                            }
                            else -> playMixed(false, startTrack = r.id)
                        }
                    }
                    .padding(horizontal = 6.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // en sélection : une case ronde à gauche
                AnimatedVisibility(
                    visible = selecting,
                    enter = fadeIn(tween(160)) + expandHorizontally(),
                    exit = fadeOut(tween(120)) + shrinkHorizontally(),
                ) { SelectCheck(picked, Modifier.padding(end = 10.dp)) }
                Box(Modifier.size(48.dp).clip(RoundedCornerShape(12.dp))) {
                    Cover(model = r.coverUrl, radius = 10.dp, modifier = Modifier.fillMaxSize())
                    if (playing) PlayingOverlay(s.isPlaying, Modifier.fillMaxSize())
                    LikePopOverlay(r.id)
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(r.fullTitle, color = Txt, fontSize = 15.sp, fontWeight = if (playing) Wt.ExtraBold else FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.diamondText(r.title, r.artistLine))
                    val added = if (flags.addedDate && (sort == Sort.Newest || sort == Sort.Oldest)) r.addedAt?.let { " · " + addedAgo(it) }.orEmpty() else ""
                    Text(r.artistLine + added, color = Txt2, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Spacer(Modifier.width(8.dp))
                if (editing) {
                    Box(
                        Modifier.size(44.dp).clip(PillShape).bounceClick(pressedScale = 0.8f) { remove(r) },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(HI.Remove, contentDescription = "Retirer de la playlist", tint = Ko, modifier = Modifier.size(24.dp))
                    }
                } else {
                    RatingBadge(r.title, r.artistLine)
                    // tri par énergie : on montre le tempo à la place de la durée
                    if ((sort == Sort.EnergyUp || sort == Sort.EnergyDown) && r.bpm != null) Text("${r.bpm.toInt()} BPM", color = Txt2, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    else Text(fmt(r.durationMs), color = Txt2, fontSize = 12.sp)
                    if (!selecting) AddToQueueButton(r) else Spacer(Modifier.width(8.dp))
                }
            }
            }
        }

        if (locals.isNotEmpty() && (next == null || !started)) {
            item(key = "localsHead") {
                Text("Tes fichiers locaux · visibles seulement dans Hush", color = Txt2, fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 10.dp, bottom = 2.dp, start = 6.dp))
            }
            itemsIndexed(locals, key = { _, t -> "loc" + t.id }) { i, t ->
                AttachedLocalRow(t, playing = nowLocal == t.id, onClick = { playMixed(false, i) }) {
                    if (editing) Box(
                        Modifier.size(44.dp).clip(PillShape).bounceClick(pressedScale = 0.8f) { com.theo.remote.LocalMusic.detach(p.id, t.id) },
                        contentAlignment = Alignment.Center,
                    ) { Icon(HI.Remove, contentDescription = "Retirer de la playlist", tint = Ko, modifier = Modifier.size(24.dp)) }
                    else Text(fmt(t.durationMs), color = Txt2, fontSize = 12.sp)
                }
            }
        }

        item(key = "footer") {
            if (offlineCopy) Text("Hors connexion · version gardée sur ton téléphone", color = Txt2, fontSize = 12.sp, modifier = Modifier.padding(top = 8.dp))
            when {
                notMine && tracks.isEmpty() -> Column(
                    Modifier.padding(top = 8.dp).fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Color.White.copy(alpha = 0.07f)).padding(16.dp),
                ) {
                    Text("Liste des sons non disponible", color = Txt, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(4.dp))
                    val oi = ownerInfo
                    Text(
                        when {
                            oi != null && !oi.third -> "Spotify dit que cette playlist appartient au compte « ${oi.first} », alors que Hush est connecté avec « ${oi.second} ». Depuis 2026, il ne montre que les sons des playlists du compte connecté. Si c'est ton autre compte, reconnecte Hush avec lui dans les Réglages."
                            oi != null -> "Spotify confirme qu'elle est à toi (« ${oi.second} ») mais refuse quand même d'en donner les sons. Envoie-moi un rapport depuis les Réglages."
                            else -> "Depuis 2026, Spotify ne montre aux applis perso que les sons des playlists du compte connecté."
                        } + " Lecture et Aléatoire marchent quand même : c'est Spotify qui la joue.",
                        color = Txt2, fontSize = 13.sp, lineHeight = 18.sp,
                    )
                }
                error != null -> Column(Modifier.padding(top = 8.dp)) {
                    Text(error!!, color = if (error == OFFLINE_MSG) Txt2 else Ko, fontSize = 13.sp)
                    Spacer(Modifier.height(12.dp))
                    PillButton("Réessayer", filled = false) { loadMore() }
                }
                loading && tracks.isEmpty() && preview.isEmpty() -> SkeletonList(8)
                loading && !isFav -> SkeletonList(3)
                started && tracks.isEmpty() && locals.isEmpty() && isDia -> EmptyState(
                    "Pas encore de masterclass",
                    "Dans la note d'un son, touche le diamant après les 5 étoiles : il arrive ici.",
                )
                started && tracks.isEmpty() && locals.isEmpty() -> EmptyState(
                    if (isFav) "Aucun favori" else "Playlist vide",
                    if (isFav) "Touche le cœur dans le lecteur pour garder un son ici." else "Ajoute des sons depuis la recherche, ou avec ⋯ → Ajouter à une playlist.",
                )
                isFav && filter.isNotBlank() && shown.isEmpty() -> Text("Rien ne correspond.", color = Txt2, fontSize = 13.sp)
            }
        }

        if (!isVirt && flags.playlistRecs && started && next == null && tracks.isNotEmpty()) {
            item(key = "recs") {
                PlaylistRecs(p, tracks, canWrite, name) { r ->
                    tracks = tracks + r
                    cachedTracks.remove(p.id); cachedNext.remove(p.id)
                }
            }
        }
    }
    // défilement rapide sur les grosses playlists
    if (flags.fastScroll && !selecting && !editing) {
        val monthFmt = remember { java.text.SimpleDateFormat("MMMM yyyy", java.util.Locale.FRENCH) }
        FastScroller(
            list, shown.size,
            label = { i ->
                val r = shown.getOrNull(i) ?: return@FastScroller null
                when (sort) {
                    Sort.Newest, Sort.Oldest -> r.addedAt?.let { monthFmt.format(java.util.Date(it)).replaceFirstChar { c -> c.uppercase() } }
                    Sort.Title -> r.title.firstOrNull()?.uppercase()
                    Sort.Artist -> r.artistLine.firstOrNull()?.uppercase()
                    else -> "${i + 1} / ${shown.size}"
                }
            },
            modifier = Modifier.statusBarsPadding(),
            top = 64.dp, bottom = 170.dp,
        )
    }
    // le nom de la playlist reste en haut quand on descend dans la liste
    val scrolledPast by remember { androidx.compose.runtime.derivedStateOf { list.firstVisibleItemIndex > 0 || list.firstVisibleItemScrollOffset > 420 } }
    // en haut : fermer à gauche, Transitions, Docteur et Modifier à droite.
    // Ils restent en place quand on fait défiler, en verre liquide par-dessus la pochette et les sons.
    if (selecting) Row(
        Modifier.fillMaxWidth().statusBarsPadding().padding(start = 20.dp, end = 20.dp, top = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        GlassCircle(Icons.Rounded.Close, "Arrêter la sélection", backdrop = plGlass) { selection = emptySet() }
        Spacer(Modifier.width(12.dp))
        Text(
            "${selection.size} sélectionné${if (selection.size > 1) "s" else ""}",
            color = Txt, fontSize = 18.sp, fontWeight = Wt.ExtraBold, modifier = Modifier.weight(1f),
        )
        val allShown = shown.isNotEmpty() && selection.size >= shown.size
        Box(
            Modifier.clip(PillShape).background(Color.White.copy(alpha = 0.12f))
                .bounceClick { selection = if (allShown) emptySet() else shown.toSet() }
                .padding(horizontal = 16.dp, vertical = 10.dp),
        ) { Text(if (allShown) "Aucun" else "Tout", color = Txt, fontSize = 14.sp, fontWeight = FontWeight.Bold) }
    } else Row(
        Modifier.fillMaxWidth().statusBarsPadding().padding(start = 20.dp, end = 20.dp, top = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        GlassCircle(HI.Down, "Fermer la playlist", backdrop = plGlass) { onBack() }
        // en descendant : le nom de la playlist et un petit bouton lecture restent en haut
        Box(Modifier.weight(1f).padding(horizontal = 8.dp), contentAlignment = Alignment.Center) {
            androidx.compose.animation.AnimatedVisibility(
                visible = flags.stickyPlay && scrolledPast && !editing,
                enter = fadeIn(tween(160)) + androidx.compose.animation.scaleIn(tween(200), initialScale = 0.85f),
                exit = fadeOut(tween(120)) + androidx.compose.animation.scaleOut(tween(150), targetScale = 0.85f),
            ) {
                Row(
                    Modifier.height(44.dp).clip(PillShape).background(Color(0xFF1C1C21).copy(alpha = 0.92f))
                        .bounceClick(pressedScale = 0.97f) { scope.launch { list.animateScrollToItem(0) } }
                        .padding(start = 14.dp, end = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(name, color = Txt, fontSize = 14.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                    Spacer(Modifier.width(8.dp))
                    Box(
                        Modifier.size(36.dp).clip(PillShape).background(Ok)
                            .bounceClick(pressedScale = 0.85f) { if (nowPl == p.id && s.track != null) Player.playPause() else startPlaylist() },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(if (thisPlaying) HI.Pause else HI.Play, contentDescription = if (thisPlaying) "Pause" else "Lecture", tint = Color(0xFF0A0A0C), modifier = Modifier.size(20.dp))
                    }
                }
            }
        }
        if (!editing) {
            GlassCircle(HI.Swap, "Transitions", backdrop = plGlass) { TransitionEdit.forPlaylist(name, shown.ifEmpty { tracks }) }
            Spacer(Modifier.width(8.dp))
            GlassCircle(HI.Flow, "Ordre parfait", backdrop = plGlass) { FlowUi.open(name, shown.ifEmpty { tracks }, canWrite) }
            if (!isVirt && canWrite && flags.playlistDoctor) {
                Spacer(Modifier.width(8.dp))
                GlassCircle(HI.Broom, "Docteur de playlist", backdrop = plGlass) {
                    PlaylistDoctorState.open(p) {
                        // playlist nettoyée : on la recharge depuis Spotify
                        cachedTracks.remove(p.id); cachedNext.remove(p.id)
                        tracks = emptyList(); next = null; started = false
                        loadMore()
                    }
                }
            }
            if (!isVirt && canWrite) {
                Spacer(Modifier.width(8.dp))
                GlassCircle(HI.Edit, "Modifier", backdrop = plGlass) { editing = true; confirmDelete = false }
            }
        }
    }

    // sélection : les actions en bas (à la place du mini-lecteur et de la barre, qui se cachent)
    AnimatedVisibility(
        visible = selecting,
        enter = slideInVertically(spring(dampingRatio = 0.86f, stiffness = 420f)) { it } + fadeIn(tween(160)),
        exit = slideOutVertically(tween(220)) { it } + fadeOut(tween(160)),
        modifier = Modifier.align(Alignment.BottomCenter),
    ) {
        // dans l'ordre affiché
        val chosen = remember(selection, shown) { shown.filter { it in selection }.ifEmpty { selection.toList() } }
        SelectionActions(
            plGlass,
            count = chosen.size,
            canRemove = !isVirt && canWrite,
            onQueue = { Player.spQueue(chosen); selection = emptySet() },
            onAdd = { PlaylistEdit.pick(chosen); selection = emptySet() },
            onRemove = { removeMany(chosen); selection = emptySet() },
            onMore = if (chosen.size == 1) ({ TrackMenu.open(chosen[0]); selection = emptySet() }) else null,
        )
    }

    }
}

/** La sélection multiple en cours (le bas de l'écran laisse alors la place aux actions). */
object SelectionMode {
    val active = kotlinx.coroutines.flow.MutableStateFlow(false)
}

/** La case ronde d'une ligne en sélection. */
@Composable
private fun SelectCheck(on: Boolean, modifier: Modifier = Modifier) {
    val fill by animateColorAsState(if (on) Ok else Color.Transparent, tween(160), label = "selFill")
    val sc by animateFloatAsState(if (on) 1f else 0.9f, spring(dampingRatio = 0.5f, stiffness = 700f), label = "selScale")
    Box(
        modifier.size(24.dp).graphicsLayer { scaleX = sc; scaleY = sc }.clip(CircleShape).background(fill)
            .border(2.dp, if (on) Ok else Txt2, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        if (on) Icon(Icons.Rounded.Check, contentDescription = "Sélectionné", tint = Ink, modifier = Modifier.size(16.dp))
    }
}

/** Les actions de la sélection : à suivre, ajouter à une playlist, retirer, et le menu du son s'il n'y en a qu'un. */
@Composable
private fun SelectionActions(
    glass: Backdrop, count: Int, canRemove: Boolean,
    onQueue: () -> Unit, onAdd: () -> Unit, onRemove: () -> Unit, onMore: (() -> Unit)?,
) {
    val shape = Rounded(26)
    Box(
        Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 14.dp, vertical = 12.dp)
            .studioShadow(20.dp, shape, ambientColor = Color.Black, spotColor = Color.Black)
            .clip(shape),
    ) {
        BackdropBlur(glass, shape, cornerRadius = 26.dp, modifier = Modifier.matchParentSize())
        Box(Modifier.matchParentSize().background(Color.Black.copy(alpha = 0.34f)).background(Color.White.copy(alpha = 0.10f)))
        Row(Modifier.fillMaxWidth().padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
            SelAction(HI.Next, "À suivre", Modifier.weight(1f), onClick = onQueue)
            SelAction(Icons.Rounded.PlaylistAdd, "Ajouter à…", Modifier.weight(1f), onClick = onAdd)
            if (canRemove) SelAction(HI.Remove, if (count > 1) "Retirer ($count)" else "Retirer", Modifier.weight(1f), tint = Ko, onClick = onRemove)
            if (onMore != null) SelAction(Icons.Rounded.MoreHoriz, "Plus", Modifier.weight(1f), onClick = onMore)
        }
    }
}

@Composable
private fun SelAction(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, modifier: Modifier, tint: Color = Txt, onClick: () -> Unit) {
    Column(
        modifier.clip(Rounded(18)).bounceClick(pressedScale = 0.9f, onClick = onClick).padding(vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(24.dp))
        Spacer(Modifier.height(4.dp))
        Text(label, color = tint, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1)
    }
}

private val recsCache = HashMap<String, List<MusicApi.Result>>()
/** Ce qu'on a déjà proposé (pour ne pas reproposer la même chose). */
private val recsSeen = HashMap<String, MutableSet<String>>()

/** « Recommandés » en bas d'une playlist, avec un bouton + pour ajouter direct. */
@Composable
private fun PlaylistRecs(p: MusicApi.Playlist, tracks: List<MusicApi.Result>, canWrite: Boolean, name: String, onAdded: (MusicApi.Result) -> Unit) {
    var recs by remember(p.id) { mutableStateOf(recsCache[p.id]) }
    var round by remember(p.id) { mutableStateOf(0) }
    val adding = remember(p.id) { androidx.compose.runtime.mutableStateListOf<String>() }
    val scope = rememberCoroutineScope()
    LaunchedEffect(p.id, round) {
        if (round == 0 && recs != null) return@LaunchedEffect
        recs = null
        val seen = recsSeen.getOrPut(p.id) { HashSet() }
        val got = runCatching { MusicApi.playlistRecommendations(tracks, exclude = seen) }.getOrDefault(emptyList())
        seen += got.map { it.id }
        recsCache[p.id] = got
        recs = got
    }
    Column(Modifier.fillMaxWidth().padding(top = 28.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Recommandés", color = Txt, fontSize = 20.sp, fontWeight = Wt.ExtraBold)
                Text("D'après les sons de cette playlist", color = Txt2, fontSize = 13.sp)
            }
            GlassCircle(HI.Refresh, "Autres suggestions") { round++ }
        }
        Spacer(Modifier.height(12.dp))
        val l = recs
        when {
            l == null -> SkeletonList(4)
            l.isEmpty() -> Text("Pas de suggestion pour l'instant.", color = Txt2, fontSize = 13.sp)
            else -> l.forEach { r ->
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                        .bounceClick(pressedScale = 0.97f, onLongClick = { TrackMenu.open(r) }) { Player.play(r) }
                        .padding(horizontal = 6.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Cover(model = r.coverUrl, radius = 6.dp, modifier = Modifier.size(48.dp))
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(r.fullTitle, color = Txt, fontSize = 15.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(r.artistLine, color = Txt2, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Spacer(Modifier.width(8.dp))
                    val busy = r.id in adding
                    Box(
                        Modifier.size(38.dp).glass(PillShape, fill = 0.12f, edge = 0.2f).clip(PillShape)
                            .bounceClick(pressedScale = 0.8f) {
                                if (busy) return@bounceClick
                                if (!canWrite) { Player.showToast("Reconnecte ton compte Spotify pour modifier tes playlists"); return@bounceClick }
                                adding += r.id
                                scope.launch {
                                    try {
                                        MusicApi.addToPlaylist(p.id, listOf(r.id))
                                        recs = recs?.filterNot { it.id == r.id }
                                        recsCache[p.id] = recs.orEmpty()
                                        onAdded(r)
                                        Player.showToast("Ajouté à $name")
                                        PlaylistEdit.refreshLater(null)
                                    } catch (e: Exception) {
                                        Player.showToast(e.message ?: "Échec de l'ajout")
                                    }
                                    adding -= r.id
                                }
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(if (busy) HI.Check else HI.Add, contentDescription = "Ajouter à la playlist", tint = Txt, modifier = Modifier.size(22.dp))
                    }
                }
            }
        }
    }
}

/** Le bouton lecture rond : un triangle, qui se change en pause (et inversement) en tournant légèrement. */
@Composable
private fun PlayCircle(playing: Boolean, onClick: () -> Unit) {
    val refonte = com.theo.remote.Features.flags.collectAsState().value.refonte
    val haptic = rememberHaptic()
    Box(
        Modifier.size(if (chordOn) 66.dp else if (refonte) 50.dp else 56.dp).clip(PillShape)
            .background(if (refonte) Ok else (CoverTint.current() ?: Txt))
            .bounceClick(pressedScale = 0.88f) { haptic(); onClick() },
        contentAlignment = Alignment.Center,
    ) {
        AnimatedContent(
            targetState = playing,
            transitionSpec = {
                (scaleIn(tween(180), initialScale = 0.6f) + fadeIn(tween(140))) togetherWith (scaleOut(tween(140), targetScale = 0.6f) + fadeOut(tween(110)))
            },
            label = "playCircle",
        ) { on ->
            Icon(
                if (on) HI.Pause else HI.Play,
                contentDescription = if (on) "Pause" else "Lecture",
                tint = if (refonte) Color(0xFF0A0A0C) else Ink,
                modifier = Modifier.size(if (chordOn) 32.dp else if (refonte) 24.dp else 28.dp),
            )
        }
    }
}

/** Le bouton aléatoire rond ; il s'allume quand cette playlist joue en aléatoire. */
@Composable
private fun ShuffleCircle(active: Boolean, onClick: () -> Unit) {
    val refonte = com.theo.remote.Features.flags.collectAsState().value.refonte
    val haptic = rememberHaptic()
    val tint by animateColorAsState(if (active) Ok else Txt, tween(200), label = "shufTint")
    Box(
        Modifier.size(if (refonte) 50.dp else 56.dp).clip(PillShape)
            .then(if (refonte) Modifier.background(Color(0xFF1C1C21)) else Modifier.glass(PillShape, fill = 0.12f, edge = 0.16f))
            .bounceClick(pressedScale = 0.88f) { haptic(); onClick() },
        contentAlignment = Alignment.Center,
    ) {
        Icon(HI.Shuffle, contentDescription = "Aléatoire", tint = tint, modifier = Modifier.size(if (refonte) 22.dp else 26.dp))
    }
}

@Composable
private fun ActionPill(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, filled: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val refonte = com.theo.remote.Features.flags.collectAsState().value.refonte
    val shape = if (refonte) RoundedCornerShape(14.dp) else BtnShape
    Row(
        modifier
            .height(if (refonte) 50.dp else 56.dp)
            .then(
                if (refonte) Modifier.clip(shape).background(if (filled) Ok else Color(0xFF1C1C21))
                else if (filled) Modifier.clip(shape).background(CoverTint.current() ?: Txt) else Modifier.glass(shape, fill = 0.12f, edge = 0.16f),
            )
            .bounceClick(onClick = onClick),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val fg = if (filled) (if (refonte) Color(0xFF0A0A0C) else Ink) else Txt
        Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(if (refonte) 20.dp else 24.dp))
        Spacer(Modifier.width(8.dp))
        Text(label, color = fg, fontSize = if (refonte) 16.sp else 17.sp, fontWeight = if (refonte) FontWeight.Bold else Wt.ExtraBold, maxLines = 1)
    }
}

/** 784 titres · 52 h — 3 h 25 — 42 min */
internal fun totalDuration(ms: Long): String {
    val min = ms / 60_000
    val h = min / 60
    return when {
        h >= 10 -> "$h h"
        h >= 1 -> "$h h ${"%02d".format(min % 60)}"
        else -> "$min min"
    }
}

/** « ajouté hier », « ajouté il y a 3 sem »… */
internal fun addedAgo(at: Long, now: Long = System.currentTimeMillis()): String {
    val days = ((now - at) / 86_400_000L).coerceAtLeast(0)
    return when {
        days == 0L -> "ajouté aujourd'hui"
        days == 1L -> "ajouté hier"
        days < 7 -> "ajouté il y a $days j"
        days < 60 -> "ajouté il y a ${days / 7} sem"
        days < 730 -> "ajouté il y a ${days / 30} mois"
        else -> "ajouté il y a ${days / 365} ans"
    }
}
