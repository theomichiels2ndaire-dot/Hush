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
internal fun TidalRemote.sp(label: String, block: suspend () -> Unit) {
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

fun TidalRemote.spPlayTrack(id: String, label: String) = sp("« $label » lancé") { SpotifyApi.playTracks(listOf(id)) }

fun TidalRemote.spPlayTitle(title: String, artist: String) = sp("« $title » lancé") {
    val id = spFind(title, artist) ?: throw TidalApi.ApiException("« $title » introuvable sur Spotify")
    SpotifyApi.playTracks(listOf(id))
}

/** Une liste (titre, artiste) jouée à la suite par Spotify (on cherche chaque son, 30 au plus). */
fun TidalRemote.spPlayList(list: List<Pair<String, String>>) = sp("Liste lancée") {
    val ids = list.take(30).mapNotNull { (t, a) -> spFind(t, a) }
    if (ids.isEmpty()) throw TidalApi.ApiException("Aucun de ces sons sur Spotify")
    SpotifyApi.playTracks(ids)
}

fun TidalRemote.spPlayPlaylist(name: String, id: String?, startTrackId: String? = null, shuffle: Boolean? = null) = sp("Playlist « $name » lancée") {
    val pid = id ?: com.theo.remote.ui.PlaylistStore.list.value.orEmpty().firstOrNull { QueueLogic.norm(it.name) == QueueLogic.norm(name) }?.id
        ?: throw TidalApi.ApiException("Playlist « $name » introuvable sur Spotify")
    shuffle?.let { runCatching { SpotifyApi.shuffle(it) } }
    SpotifyApi.playContext("spotify:playlist:$pid", startTrackId)
    appContext?.getSharedPreferences("hush", android.content.Context.MODE_PRIVATE)?.edit()?.putString("lastPlaylistName", name)?.apply()
}

/** Ma musique = tes « Titres likés » Spotify, lus comme une playlist. */
fun TidalRemote.spPlayLiked(shuffle: Boolean, startTrackId: String? = null) = sp("Titres likés lancés") {
    runCatching { SpotifyApi.shuffle(shuffle && startTrackId == null) }
    SpotifyApi.playContext(SpotifyApi.likedContext(), startTrackId)
}

fun TidalRemote.spPlayAlbum(title: String, artist: String, id: String?) = sp("Album « $title » lancé") {
    val aid = id?.takeIf { Svc.isSpotifyId(it) } ?: SpotifyApi.findAlbum(title, artist)?.id
        ?: throw TidalApi.ApiException("Album introuvable sur Spotify")
    SpotifyApi.playContext("spotify:album:$aid")
}

fun TidalRemote.spPlayArtist(name: String) = sp("Artiste « $name » lancé") {
    val a = SpotifyApi.findArtist(name) ?: throw TidalApi.ApiException("$name introuvable sur Spotify")
    SpotifyApi.playContext("spotify:artist:${a.id}")
}

/** « À suivre » : directement dans la file de Spotify (plus de lancements un par un). */
fun TidalRemote.spQueue(list: List<TidalApi.Result>) {
    spScope.launch {
        var ok = 0
        for (r in list.take(20)) {
            val id = if (Svc.isSpotifyId(r.id)) r.id else spFind(r.title, r.artistLine)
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

fun TidalRemote.spShuffle(on: Boolean) {
    spScope.launch { runCatching { SpotifyApi.shuffle(on) }.onFailure { showToast(it.message ?: "Spotify ne répond pas") } }
}

/** J'aime / je n'aime plus le son en cours (dans tes « Titres likés »). */
fun TidalRemote.spToggleLike(): Boolean {
    val mid = controller?.metadata?.getString(android.media.MediaMetadata.METADATA_KEY_MEDIA_ID).orEmpty()
    val id = mid.substringAfterLast(":").takeIf { Svc.isSpotifyId(it) } ?: return false
    val on = _state.value.tidalFavorite != true
    _state.value = _state.value.copy(tidalFavorite = on)
    spScope.launch {
        runCatching { SpotifyApi.like(id, on) }.onFailure {
            _state.value = _state.value.copy(tidalFavorite = !on)
            showToast(it.message ?: "Spotify ne répond pas")
        }
    }
    return true
}
