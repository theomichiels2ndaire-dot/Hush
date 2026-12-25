package com.theo.remote

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Lecture avec Spotify : tout passe par Spotify lui-même (playlist au bon son, titres likés,
 * file d'attente…). Hush n'enchaîne rien : « suivant » est celui de Spotify, instantané.
 */
private val spScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

/** Lance une commande Spotify en arrière-plan ; en cas d'échec, un message clair. */
internal fun Player.sp(label: String, block: suspend () -> Unit) {
    clearContext()
    cancelLaunch()
    Speed.start("lancement")
    spScope.launch {
        try {
            block()
            log("$label (Spotify)")
        } catch (e: Exception) {
            log("Spotify : ${e.message}")
            showToast(e.message ?: "Spotify ne répond pas")
        }
    }
}

/** Trouve l'identifiant Spotify d'un son à partir de son titre et de son artiste. */
internal suspend fun spFind(title: String, artist: String): String? {
    val res = runCatching { SpotifyApi.search(listOf(title, artist).filter { it.isNotBlank() }.joinToString(" ")) }.getOrNull().orEmpty()
    return (res.firstOrNull { QueueLogic.isRightSong(it.title, it.artistLine, title, artist) } ?: res.firstOrNull())?.id
}

fun Player.spPlayTrack(id: String, label: String) = sp("$label lancé") { SpotifyApi.playTracks(listOf(id)) }

fun Player.spPlayTitle(title: String, artist: String) = sp("$title lancé") {
    val id = spFind(title, artist) ?: throw MusicApi.ApiException("$title introuvable sur Spotify")
    SpotifyApi.playTracks(listOf(id))
}

/** Une liste (titre, artiste) jouée à la suite par Spotify (on cherche chaque son, 30 au plus). */
fun Player.spPlayList(list: List<Pair<String, String>>) = sp("Liste lancée") {
    val ids = list.take(30).mapNotNull { (t, a) -> spFind(t, a) }
    if (ids.isEmpty()) throw MusicApi.ApiException("Aucun de ces sons sur Spotify")
    SpotifyApi.playTracks(ids)
}

/**
 * Une liste dans un ordre choisi par Hush (derniers ajoutés en haut, mélange de Hush…), lue par Spotify lui-même :
 * c'est lui qui enchaîne, sans blanc et même écran éteint (Hush n'a plus à guetter la fin de chaque son).
 * Spotify prend 100 sons d'un coup.
 */
fun Player.spPlayOrdered(list: List<MusicApi.Result>, start: Int, label: String) = sp("$label lancée") {
    val ids = list.drop(start.coerceAtLeast(0)).map { it.id }.filter { SpotifyApi.isId(it) }.distinct().take(100)
    if (ids.isEmpty()) throw MusicApi.ApiException("Aucun de ces sons sur Spotify")
    runCatching { SpotifyApi.shuffle(false) }
    SpotifyApi.playTracks(ids, 0)
}

/** Un bloc de la suite de Hush confié à Spotify (il enchaîne lui-même ; la suite de Hush le suit). */
internal fun Player.spPlayRun(list: List<MusicApi.Result>) {
    cancelLaunch()
    Speed.start("lancement")
    spScope.launch {
        try {
            SpotifyApi.playTracks(list.map { it.id }.filter { SpotifyApi.isId(it) }.take(100), 0)
        } catch (e: Exception) {
            log("Spotify : ${e.message}")
            showToast(e.message ?: "Spotify ne répond pas")
        }
    }
}

fun Player.spPlayPlaylist(name: String, id: String?, startTrackId: String? = null, shuffle: Boolean? = null) = sp("Playlist $name lancée") {
    val pid = id ?: com.theo.remote.ui.PlaylistStore.list.value.orEmpty().firstOrNull { QueueLogic.norm(it.name) == QueueLogic.norm(name) }?.id
        ?: throw MusicApi.ApiException("Playlist $name introuvable sur Spotify")
    shuffle?.let { runCatching { SpotifyApi.shuffle(it) } }
    SpotifyApi.playContext("spotify:playlist:$pid", startTrackId)
    appContext?.getSharedPreferences("hush", android.content.Context.MODE_PRIVATE)?.edit()?.putString("lastPlaylistName", name)?.apply()
}

/** Ma musique = tes « Titres likés » Spotify, lus comme une playlist. */
fun Player.spPlayLiked(shuffle: Boolean, startTrackId: String? = null) = sp("Titres likés lancés") {
    runCatching { SpotifyApi.shuffle(shuffle && startTrackId == null) }
    SpotifyApi.playContext(SpotifyApi.likedContext(), startTrackId)
}

fun Player.spPlayAlbum(title: String, artist: String, id: String?) = sp("Album $title lancé") {
    val aid = id?.takeIf { SpotifyApi.isId(it) } ?: SpotifyApi.findAlbum(title, artist)?.id
        ?: throw MusicApi.ApiException("Album introuvable sur Spotify")
    SpotifyApi.playContext("spotify:album:$aid")
}

fun Player.spPlayArtist(name: String) = sp("Artiste $name lancé") {
    val a = SpotifyApi.findArtist(name) ?: throw MusicApi.ApiException("$name introuvable sur Spotify")
    SpotifyApi.playContext("spotify:artist:${a.id}")
}

/** « À suivre » : directement dans la file de Spotify (plus de lancements un par un). */
fun Player.spQueue(list: List<MusicApi.Result>) {
    spScope.launch {
        var ok = 0
        for (r in list.take(20)) {
            val id = if (SpotifyApi.isId(r.id)) r.id else spFind(r.title, r.artistLine)
            if (id != null) PlaylistGuard.allow(id)
            if (id != null && runCatching { SpotifyApi.queue(id) }.isSuccess) ok++
        }
        showToast(
            when {
                ok == 0 -> "Spotify n'a pas pu ajouter à la file"
                list.size == 1 -> "Ajouté à la file : ${list[0].fullTitle}"
                else -> "$ok sons ajoutés à la file"
            },
        )
    }
}

/** En boucle : off → toute la liste → le son → off. Mémorisé ici car Android ne le donne pas. */
object RepeatState {
    val mode = kotlinx.coroutines.flow.MutableStateFlow("off")
}

fun Player.spCycleRepeat() {
    val next = when (RepeatState.mode.value) { "off" -> "context"; "context" -> "track"; else -> "off" }
    val before = RepeatState.mode.value
    RepeatState.mode.value = next
    showToast(when (next) { "context" -> "En boucle : toute la liste"; "track" -> "En boucle : ce son"; else -> "En boucle : coupé" })
    spScope.launch {
        runCatching { SpotifyApi.repeat(next) }.onFailure { RepeatState.mode.value = before; showToast(it.message ?: "Spotify ne répond pas") }
    }
}

/** Relit l'état en boucle de Spotify (à l'ouverture du lecteur). */
fun Player.spSyncRepeat() {
    spScope.launch { SpotifyApi.repeatState()?.let { RepeatState.mode.value = it } }
}

fun Player.spShuffle(on: Boolean) {
    spScope.launch { runCatching { SpotifyApi.shuffle(on) }.onFailure { showToast(it.message ?: "Spotify ne répond pas") } }
}

/**
 * Le vrai état « J'aime » de chaque son, demandé à Spotify (sa carte lecteur ne le dit pas toujours).
 * Sans lui, le cœur pouvait être vide pour un son déjà liké : le toucher le ré-enregistrait,
 * et pendant tes Titres likés Spotify sautait au son suivant.
 */
object LikeState {
    private val known = java.util.concurrent.ConcurrentHashMap<String, Boolean>()
    private val asking = java.util.concurrent.ConcurrentHashMap.newKeySet<String>()

    fun idOf(meta: android.media.MediaMetadata?): String? =
        meta?.getString(android.media.MediaMetadata.METADATA_KEY_MEDIA_ID).orEmpty().substringAfterLast(":").takeIf { SpotifyApi.isId(it) }

    fun get(id: String?): Boolean? = id?.let { known[it] }
    fun set(id: String, v: Boolean) { known[id] = v }

    /** L'état du son en cours s'il est connu ; sinon on le demande à Spotify (une fois) et on met à jour. */
    fun forCurrent(meta: android.media.MediaMetadata?): Boolean? {
        val id = idOf(meta) ?: return null
        known[id]?.let { return it }
        if (asking.add(id)) spScope.launch {
            try {
                val v = SpotifyApi.isSaved(id) ?: return@launch
                known[id] = v
                val now = idOf(Player.controller?.metadata)
                if (now == id) {
                    Player._state.value = Player._state.value.copy(appLiked = v)
                    Player._state.value.track?.let { History.setLike(it.title, it.artist, v) }
                }
            } finally { asking.remove(id) }
        }
        return null
    }
}

/**
 * Double-tap sur un son d'une liste : l'ajoute à tes Titres likés.
 * Comme sur Insta, un double-tap ne retire jamais un like.
 */
fun Player.spLikeTrack(id: String, title: String, artist: String) {
    if (!SpotifyApi.isId(id)) { showToast("Ce son n'est pas sur Spotify"); return }
    com.theo.remote.ui.LikePop.pop(id)
    if (LikeState.get(id) == true) return
    LikeState.set(id, true)
    if (LikeState.idOf(controller?.metadata) == id) _state.value = _state.value.copy(appLiked = true)
    spScope.launch {
        // déjà liké sur Spotify : on ne réenregistre pas (sinon Spotify peut sauter au son suivant)
        if (SpotifyApi.isSaved(id) == true) return@launch
        runCatching { SpotifyApi.like(id, true); History.setLike(title, artist, true) }.onFailure {
            LikeState.set(id, false)
            if (LikeState.idOf(controller?.metadata) == id) _state.value = _state.value.copy(appLiked = false)
            showToast(it.message ?: "Spotify ne répond pas")
        }
    }
}

/** J'aime / je n'aime plus le son en cours (dans tes « Titres likés »). [before] = ce que montre le cœur. */
fun Player.spToggleLike(before: Boolean? = null): Boolean {
    val id = LikeState.idOf(controller?.metadata) ?: return false
    val known = LikeState.get(id)
    val on = !(known ?: _state.value.appLiked ?: before ?: false)
    _state.value = _state.value.copy(appLiked = on)
    LikeState.set(id, on)
    spScope.launch {
        // état pas encore connu : on vérifie d'abord, pour ne jamais ré-enregistrer un son déjà liké
        // (pendant tes Titres likés, Spotify sautait alors au son suivant)
        if (known == null && SpotifyApi.isSaved(id) == on) return@launch
        runCatching { SpotifyApi.like(id, on) }.onFailure {
            LikeState.set(id, !on)
            _state.value = _state.value.copy(appLiked = !on)
            showToast(it.message ?: "Spotify ne répond pas")
        }
    }
    return true
}
