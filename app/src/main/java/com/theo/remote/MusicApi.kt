package com.theo.remote

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Le catalogue et ta bibliothèque, vus par Hush. Les données viennent de l'API web officielle de
 * Spotify (voir SpotifyApi) ; ici on garde juste les objets communs et un petit cache.
 */
object MusicApi {

    @androidx.compose.runtime.Immutable

    data class Result(
        val id: String,
        val title: String,
        val version: String?,
        val artists: List<String>,
        val album: String?,
        val coverUrl: String?,
        val durationMs: Long,
        val explicit: Boolean,
        val mediaTags: List<String> = emptyList(),
        val artistIds: List<String> = emptyList(),
        val albumId: String? = null,
        /** Identifiant de la ligne dans une playlist (pour la retirer) : l'URI Spotify du son. */
        val itemId: String? = null,
        /** Tempo (battements par minute), quand il est connu. */
        val bpm: Float? = null,
        val keyScale: String? = null,
        val key: String? = null,
        /** Date d'ajout dans la playlist (ms). */
        val addedAt: Long? = null,
    ) {
        val fullTitle get() = if (version.isNullOrBlank()) title else "$title ($version)"
        val artistLine get() = artists.joinToString(", ")
        /** Recherche qui retrouve ce titre précis. */
        val playQuery get() = listOfNotNull(title, version?.ifBlank { null }, artists.firstOrNull()).joinToString(" ")
    }

    class ApiException(message: String) : Exception(message)

    data class SearchAll(
        val tracks: List<Result>,
        val artists: List<Artist>,
        val albums: List<Album> = emptyList(),
        val playlists: List<Playlist> = emptyList(),
    )

    @androidx.compose.runtime.Immutable

    data class Artist(val id: String, val name: String, val pictureUrl: String?)

    @androidx.compose.runtime.Immutable

    data class Album(
        val id: String,
        val title: String,
        val artist: String?,
        val coverUrl: String?,
        val year: String?,
        val count: Int,
        val type: String?,
        val releaseDate: String? = null,
    )

    /**
     * Page artiste complète : populaires, albums + singles/EP ([albums]), compilations,
     * « apparaît sur », playlists qui parlent de lui et ses genres.
     */
    @androidx.compose.runtime.Immutable
    data class ArtistPage(
        val artist: Artist,
        val topTracks: List<Result>,
        val albums: List<Album>,
        val compilations: List<Album> = emptyList(),
        val appearsOn: List<Album> = emptyList(),
        val playlists: List<Playlist> = emptyList(),
        val genres: List<String> = emptyList(),
    )
    @androidx.compose.runtime.Immutable
    data class AlbumPage(val album: Album, val tracks: List<Result>)
    @androidx.compose.runtime.Immutable
    data class Playlist(val id: String, val name: String, val count: Int, val coverUrl: String?)
    /** Une page de sons ; `next` = lien de la page suivante (null à la fin). */
    @androidx.compose.runtime.Immutable
    data class TrackPage(val tracks: List<Result>, val next: String?)

    val isConfigured get() = SpotifyApi.isConfigured

    /** Dossier de cache (donné au lancement de l'appli). */
    @Volatile var detailDir: java.io.File? = null

    private val artistCache = java.util.concurrent.ConcurrentHashMap<String, ArtistPage>()
    private val albumCache = java.util.concurrent.ConcurrentHashMap<String, AlbumPage>()

    private fun check() { if (!isConfigured) throw ApiException("Identifiant Spotify manquant") }

    suspend fun search(query: String): List<Result> = withContext(Dispatchers.IO) { check(); SpotifyApi.search(query) }
    suspend fun searchAll(query: String): SearchAll = withContext(Dispatchers.IO) { check(); SpotifyApi.searchAll(query) }
    suspend fun findArtist(name: String): Artist? = withContext(Dispatchers.IO) { SpotifyApi.findArtist(name) }
    suspend fun findAlbum(title: String, artist: String): Album? = withContext(Dispatchers.IO) { SpotifyApi.findAlbum(title, artist) }

    suspend fun artistPage(artist: Artist): ArtistPage = withContext(Dispatchers.IO) {
        artistCache[artist.id] ?: SpotifyApi.artistPage(artist).also { if (it.albums.isNotEmpty()) artistCache[artist.id] = it }
    }

    suspend fun albumPage(album: Album): AlbumPage = withContext(Dispatchers.IO) {
        albumCache[album.id] ?: SpotifyApi.albumPage(album).also { albumCache[album.id] = it }
    }

    suspend fun similarTracks(trackId: String): List<Result> = withContext(Dispatchers.IO) { SpotifyApi.similarTracks(trackId) }
    suspend fun recentReleases(artistName: String, days: Int = 120): List<Album> = withContext(Dispatchers.IO) { SpotifyApi.recentReleases(artistName, days) }

    suspend fun myPlaylists(): List<Playlist> = withContext(Dispatchers.IO) { SpotifyApi.myPlaylists() }
    suspend fun playlistPage(id: String, next: String? = null): TrackPage = withContext(Dispatchers.IO) { SpotifyApi.playlistPage(id, next) }
    suspend fun favoritesPage(next: String? = null): TrackPage = withContext(Dispatchers.IO) { SpotifyApi.favoritesPage(next) }

    suspend fun createPlaylist(name: String, description: String? = null): Playlist = withContext(Dispatchers.IO) { SpotifyApi.createPlaylist(name, description) }
    suspend fun renamePlaylist(id: String, name: String) = withContext(Dispatchers.IO) { SpotifyApi.renamePlaylist(id, name) }
    suspend fun deletePlaylist(id: String) = withContext(Dispatchers.IO) { SpotifyApi.deletePlaylist(id) }
    suspend fun addToPlaylist(id: String, trackIds: List<String>, checkExisting: Boolean = true) =
        withContext(Dispatchers.IO) { SpotifyApi.addToPlaylist(id, trackIds, checkExisting) }
    suspend fun clearPlaylist(id: String) = withContext(Dispatchers.IO) { SpotifyApi.clearPlaylist(id) }
    suspend fun ownerCheck(id: String) = withContext(Dispatchers.IO) { SpotifyApi.ownerCheck(id) }
    suspend fun insertTracks(id: String, trackIds: List<String>, position: Int?) = withContext(Dispatchers.IO) { SpotifyApi.insertTracks(id, trackIds, position) }
    suspend fun removeFromPlaylist(id: String, tracks: List<Result>) = withContext(Dispatchers.IO) { SpotifyApi.removeFromPlaylist(id, tracks) }

    /** Pochette en plus grand (Spotify donne déjà la grande en premier). */
    fun bigPicture(url: String?): String? = url

    // ---- ce que Spotify n'ouvre pas aux applis perso : rien plutôt qu'une erreur
    suspend fun qualityOf(title: String, artist: String): List<String> = emptyList()
    suspend fun playlistUnavailable(id: String): List<Result> = emptyList()
    suspend fun playlistRecommendations(tracks: List<Result>, count: Int = 10, exclude: Set<String> = emptySet()): List<Result> = emptyList()
    suspend fun upcomingReleases(artistName: String): List<Album> = emptyList()
    suspend fun similarArtistsFull(artistId: String, max: Int = 8): List<Artist> = emptyList()
    suspend fun videoCover(albumId: String): Pair<String?, String> = null to "pas de pochette animée"
}
