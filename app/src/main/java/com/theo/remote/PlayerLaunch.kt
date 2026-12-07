package com.theo.remote

import com.theo.remote.Player.Launch
import kotlinx.coroutines.flow.update

// Lancer des sons, des playlists, des artistes et des albums dans Spotify.
// Tout passe par l'API de Spotify (voir SpotifyPlay) : la lecture démarre au son exact,
// et c'est Spotify qui enchaîne la suite.

/** Une liste (titre, artiste) jouée telle quelle. */
fun Player.playExact(list: List<Pair<String, String>>) = spPlayList(list)

fun Player.play(result: MusicApi.Result) {
    if (SpotifyApi.isId(result.id)) spPlayTrack(result.id, result.title) else spPlayTitle(result.title, result.artistLine)
}

/** Relancer un titre de l'historique (titre + artiste). */
fun Player.playTitle(title: String, artist: String) = spPlayTitle(title, artist)

/** Lance une playlist par son identifiant (ou son nom, retrouvé dans tes playlists). */
@Suppress("UNUSED_PARAMETER")
fun Player.playPlaylist(name: String, id: String? = null, woke: Boolean = false) = spPlayPlaylist(name, id)

/**
 * Lance une playlist directement au son touché. Sans identifiant de playlist : tes Titres likés.
 * Si le son n'a pas d'identifiant Spotify, [fallback] prend le relais.
 */
@Suppress("UNUSED_PARAMETER")
fun Player.playPlaylistFrom(name: String, fullTitle: String, title: String, occurrence: Int, id: String? = null, keepShuffle: Boolean = false, trackId: String? = null, fallback: () -> Unit) {
    if (trackId == null || !SpotifyApi.isId(trackId)) return fallback()
    if (id == null) spPlayLiked(false, trackId) else spPlayPlaylist(name, id, trackId, shuffle = if (keepShuffle) null else false)
}

/** Playlist en aléatoire. */
fun Player.playPlaylistShuffled(name: String, id: String? = null) = spPlayPlaylist(name, id, shuffle = true)

fun Player.playArtist(name: String) = spPlayArtist(name)

fun Player.playAlbum(title: String, artist: String, id: String? = null) = spPlayAlbum(title, artist, id)

fun Player.skipToQueueItem(id: Long) {
    clearContext()
    cancelLaunch()
    controls?.skipToQueueItem(id)
}

/** Lance un son précis (identifiant Spotify), sinon le retrouve par sa recherche. */
@Suppress("UNUSED_PARAMETER")
internal fun Player.launch(id: String, expected: String, query: String, artist: String = "") {
    if (SpotifyApi.isId(id)) spPlayTrack(id, expected) else spPlayTitle(expected, artist.ifBlank { query.removePrefix(expected).trim() })
}

/** Nouvel essai pour le bon son : on relance l'identifiant exact. */
internal fun Player.retryLaunch(prev: Launch) {
    val now = _state.value.launch
    if (now == null || now.sentAt != prev.sentAt) return
    _state.update { it.copy(launch = null) }
    launch(prev.trackId, prev.expected, prev.query, prev.artist)
}

/** Relancer à la main le bon son (bouton du mini-lecteur). */
fun Player.retryVersion() {
    val l = _state.value.launch ?: return
    retryLaunch(l)
}
