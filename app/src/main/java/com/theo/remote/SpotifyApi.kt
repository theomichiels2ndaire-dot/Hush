package com.theo.remote

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/**
 * L'API web officielle de Spotify (ton compte, connexion PKCE). Elle renvoie les mêmes objets que
 * MusicApi, pour que tout le reste de Hush marche pareil. Et elle pilote l'appli Spotify :
 * lancer une playlist au bon son, ajouter à la file d'attente, aléatoire, j'aime.
 */
object SpotifyApi {
    private const val API = "https://api.spotify.com/v1"

    val isConfigured get() = BuildConfig.SPOTIFY_CLIENT_ID.isNotBlank()

    /** Un identifiant de son Spotify (22 caractères). */
    fun isId(id: String) = id.length == 22 && id.all { it.isLetterOrDigit() }

    // ------------------------------------------------------------------ requêtes

    private fun enc(s: String) = URLEncoder.encode(s, "UTF-8")

    /** Requête sur ton compte ; renvoie le code HTTP et le JSON (ou null). */
    private suspend fun call(method: String, url: String, body: Any? = null, attempt: Int = 0, retry: Boolean = true): Pair<Int, JSONObject?> =
        withContext(Dispatchers.IO) {
            val token = SpotifyAuth.accessToken()
            val c = URL(if (url.startsWith("http")) url else API + url).openConnection() as HttpURLConnection
            c.requestMethod = method
            c.setRequestProperty("Authorization", "Bearer $token")
            c.setRequestProperty("Accept", "application/json")
            c.connectTimeout = 10_000
            c.readTimeout = 20_000
            if (body != null) {
                c.doOutput = true
                c.setRequestProperty("Content-Type", "application/json")
                c.outputStream.use { it.write(body.toString().toByteArray()) }
            } else if (method == "PUT" || method == "POST") {
                c.doOutput = true
                c.setRequestProperty("Content-Length", "0")
                c.outputStream.use { }
            }
            val code = c.responseCode
            if (code == 429 && attempt < 4) {
                val wait = c.getHeaderField("Retry-After")?.toLongOrNull()?.times(1000) ?: (1000L shl attempt)
                delay(wait.coerceIn(500, 10_000))
                return@withContext call(method, url, body, attempt + 1, retry)
            }
            if (code == 401 && retry) {
                SpotifyAuth.invalidate()
                return@withContext call(method, url, body, attempt, retry = false)
            }
            val text = runCatching { (if (code in 200..299) c.inputStream else c.errorStream)?.bufferedReader()?.readText() }.getOrNull().orEmpty()
            code to (if (text.isBlank()) null else runCatching { JSONObject(text) }.getOrNull())
        }

    private suspend fun get(url: String): JSONObject {
        val (code, j) = call("GET", url)
        if (code !in 200..299) throw MusicApi.ApiException(errorText(code, j))
        return j ?: JSONObject()
    }

    private suspend fun send(method: String, url: String, body: Any? = null): JSONObject? {
        val (code, j) = call(method, url, body)
        if (code !in 200..299) throw MusicApi.ApiException(errorText(code, j))
        return j
    }

    private fun errorText(code: Int, j: JSONObject?): String {
        val msg = j?.optJSONObject("error")?.optString("message").orEmpty()
        return when {
            code == 403 && msg.contains("premium", true) -> "Spotify demande un compte Premium"
            code == 403 -> "Spotify refuse ($msg) : reconnecte ton compte dans les Réglages"
            code == 404 && msg.contains("device", true) -> "Spotify n'est ouvert sur aucun appareil"
            else -> "Spotify a répondu $code ${msg.take(120)}"
        }
    }

    // ------------------------------------------------------------------ conversions

    private fun images(o: JSONObject?): String? = o?.optJSONArray("images")?.optJSONObject(0)?.optString("url")?.ifBlank { null }

    fun trackFrom(t: JSONObject, albumOverride: JSONObject? = null, addedAt: Long? = null): MusicApi.Result? {
        if (t.optString("type", "track") != "track") return null
        val id = t.optString("id").ifBlank { return null }
        val album = albumOverride ?: t.optJSONObject("album")
        val arts = t.optJSONArray("artists") ?: JSONArray()
        return MusicApi.Result(
            id = id,
            title = t.optString("name"),
            version = null,
            artists = (0 until arts.length()).map { arts.getJSONObject(it).optString("name") }.filter { it.isNotBlank() },
            album = album?.optString("name"),
            coverUrl = images(album),
            durationMs = t.optLong("duration_ms"),
            explicit = t.optBoolean("explicit"),
            artistIds = (0 until arts.length()).map { arts.getJSONObject(it).optString("id") },
            albumId = album?.optString("id")?.ifBlank { null },
            itemId = t.optString("uri").ifBlank { "spotify:track:$id" },
            addedAt = addedAt,
        )
    }

    private fun artistFrom(a: JSONObject) = MusicApi.Artist(a.optString("id"), a.optString("name"), images(a))

    private fun albumFrom(a: JSONObject): MusicApi.Album {
        val arts = a.optJSONArray("artists")
        val date = a.optString("release_date").ifBlank { null }
        return MusicApi.Album(
            id = a.optString("id"),
            title = a.optString("name"),
            artist = arts?.optJSONObject(0)?.optString("name"),
            coverUrl = images(a),
            year = date?.take(4),
            count = a.optInt("total_tracks", 0),
            type = a.optString("album_type").uppercase().ifBlank { null },
            releaseDate = date,
        )
    }

    private fun playlistFrom(p: JSONObject): MusicApi.Playlist? {
        val id = p.optString("id").ifBlank { return null }
        // (Spotify a renommé « tracks » en « items » en 2026 : on lit les deux)
        val count = p.optJSONObject("items")?.optInt("total") ?: p.optJSONObject("tracks")?.optInt("total") ?: 0
        return MusicApi.Playlist(id, p.optString("name").ifBlank { "Sans titre" }, count, images(p))
    }

    private fun parseDate(s: String?): Long? = runCatching { java.time.Instant.parse(s).toEpochMilli() }.getOrNull()

    /** Une ligne de playlist ou de « Titres likés » : le son est dans « item » (2026) ou « track ». */
    private fun rowTrack(row: JSONObject): MusicApi.Result? {
        val t = row.optJSONObject("item") ?: row.optJSONObject("track") ?: return null
        return trackFrom(t, addedAt = parseDate(row.optString("added_at")))
    }

    // ------------------------------------------------------------------ recherche

    suspend fun search(query: String): List<MusicApi.Result> {
        val j = get("/search?q=${enc(query.trim())}&type=track&limit=10&market=from_token")
        val items = j.optJSONObject("tracks")?.optJSONArray("items") ?: return emptyList()
        return (0 until items.length()).mapNotNull { items.optJSONObject(it)?.let { o -> trackFrom(o) } }
    }

    suspend fun searchAll(query: String): MusicApi.SearchAll {
        val j = get("/search?q=${enc(query.trim())}&type=track,artist,album,playlist&limit=10&market=from_token")
        fun arr(k: String) = j.optJSONObject(k)?.optJSONArray("items") ?: JSONArray()
        val tracks = arr("tracks").let { a -> (0 until a.length()).mapNotNull { a.optJSONObject(it)?.let { o -> trackFrom(o) } } }
        val artists = arr("artists").let { a -> (0 until a.length()).mapNotNull { a.optJSONObject(it)?.let(::artistFrom) } }
        val albums = arr("albums").let { a -> (0 until a.length()).mapNotNull { a.optJSONObject(it)?.let(::albumFrom) } }
        val pls = arr("playlists").let { a -> (0 until a.length()).mapNotNull { a.optJSONObject(it)?.let(::playlistFrom) } }
        return MusicApi.SearchAll(tracks, artists, albums, pls)
    }

    suspend fun findArtist(name: String): MusicApi.Artist? {
        val a = get("/search?q=${enc(name)}&type=artist&limit=5").optJSONObject("artists")?.optJSONArray("items") ?: return null
        val all = (0 until a.length()).mapNotNull { a.optJSONObject(it)?.let(::artistFrom) }
        return all.firstOrNull { QueueLogic.norm(it.name) == QueueLogic.norm(name) } ?: all.firstOrNull()
    }

    suspend fun findAlbum(title: String, artist: String): MusicApi.Album? {
        val a = get("/search?q=${enc("$title $artist")}&type=album&limit=5").optJSONObject("albums")?.optJSONArray("items") ?: return null
        val all = (0 until a.length()).mapNotNull { a.optJSONObject(it)?.let(::albumFrom) }
        return all.firstOrNull { QueueLogic.norm(it.title) == QueueLogic.norm(title) } ?: all.firstOrNull()
    }

    /** Les sons d'un artiste (les « top titres » ne sont plus ouverts aux applis perso : on passe par la recherche). */
    suspend fun artistTracks(name: String, exclude: String? = null): List<MusicApi.Result> =
        runCatching { search("artist:\"$name\"") }.getOrDefault(emptyList()).filter { it.id != exclude }

    /** Toute une partie de la discographie (album, single, compilation, appears_on), page après page. */
    private suspend fun artistAlbums(id: String, group: String, maxPages: Int = 8): List<MusicApi.Album> {
        val out = ArrayList<MusicApi.Album>()
        // Spotify a baissé certaines limites sans prévenir : on essaie 50, puis 20, puis 10 par page
        var limit = 0
        var first: JSONObject? = null
        for (l in intArrayOf(50, 20, 10)) {
            val r = runCatching { get("/artists/$id/albums?include_groups=$group&limit=$l") }
            if (r.isSuccess) { first = r.getOrNull(); limit = l; break }
            Player.log("Discographie ($group, $l par page) : ${r.exceptionOrNull()?.message}")
        }
        var j: JSONObject? = first
        var pages = 0
        while (j != null && pages < maxPages * (50 / limit.coerceAtLeast(10))) {
            val a = j.optJSONArray("items") ?: JSONArray()
            (0 until a.length()).mapNotNullTo(out) { a.optJSONObject(it)?.let(::albumFrom) }
            val next = j.optString("next").takeIf { it.isNotBlank() && it != "null" } ?: break
            pages++
            j = runCatching { get(next) }.onFailure { Player.log("Discographie ($group) : ${it.message}") }.getOrNull()
        }
        // mêmes sorties en double (versions explicites / propres) : on garde la plus récente
        return out.distinctBy { it.title.lowercase().trim() + "|" + it.type }.sortedByDescending { it.releaseDate ?: it.year ?: "" }
    }

    suspend fun artistPage(artist: MusicApi.Artist): MusicApi.ArtistPage = kotlinx.coroutines.coroutineScope {
        val id = artist.id
        val tracks = async { artistTracks(artist.name).filter { t -> t.artists.any { it.equals(artist.name, true) } }.ifEmpty { artistTracks(artist.name) } }
        val disc = async {
            val al = artistAlbums(id, "album")
            // Spotify range les EP avec les singles : 4 titres ou plus = EP
            val si = artistAlbums(id, "single").map { it.copy(type = if (it.count >= 4) "EP" else "SINGLE") }
            val co = artistAlbums(id, "compilation", maxPages = 2).map { it.copy(type = "COMPILATION") }
            val ap = artistAlbums(id, "appears_on", maxPages = 2)
            listOf(al, si, co, ap)
        }
        val info = async { runCatching { get("/artists/$id") }.getOrNull() }
        val pls = async {
            runCatching {
                val a = get("/search?q=${enc(artist.name)}&type=playlist&limit=10").optJSONObject("playlists")?.optJSONArray("items") ?: JSONArray()
                (0 until a.length()).mapNotNull { a.optJSONObject(it)?.let(::playlistFrom) }
                    .filter { it.name.contains(artist.name, ignoreCase = true) }
            }.getOrDefault(emptyList())
        }
        val genres = info.await()?.optJSONArray("genres")?.let { g -> (0 until g.length()).map { g.optString(it) }.filter { it.isNotBlank() } } ?: emptyList()
        val picture = info.await()?.let { images(it) }
        MusicApi.ArtistPage(
            artist = if (artist.pictureUrl == null && picture != null) artist.copy(pictureUrl = picture) else artist,
            topTracks = tracks.await(),
            albums = (disc.await()[0] + disc.await()[1]).sortedByDescending { it.releaseDate ?: it.year ?: "" },
            compilations = disc.await()[2],
            appearsOn = disc.await()[3],
            playlists = pls.await(),
            genres = genres,
        )
    }

    suspend fun albumPage(album: MusicApi.Album): MusicApi.AlbumPage {
        val j = get("/albums/${album.id}")
        val full = albumFrom(j)
        val items = j.optJSONObject("tracks")?.optJSONArray("items") ?: JSONArray()
        val tracks = (0 until items.length()).mapNotNull { items.optJSONObject(it)?.let { t -> trackFrom(t, albumOverride = j) } }
        return MusicApi.AlbumPage(full.copy(coverUrl = full.coverUrl ?: album.coverUrl), tracks)
    }

    internal suspend fun albumTrackIds(id: String): Set<String> {
        val items = get("/albums/$id").optJSONObject("tracks")?.optJSONArray("items") ?: JSONArray()
        return (0 until items.length()).mapNotNull { items.optJSONObject(it)?.optString("id")?.ifBlank { null } }.toSet()
    }

    /** « Sons similaires » : les recommandations ne sont plus ouvertes aux applis perso, on prend des sons du même artiste. */
    suspend fun similarTracks(trackId: String): List<MusicApi.Result> {
        val t = runCatching { get("/tracks/$trackId") }.getOrNull() ?: return emptyList()
        val artist = t.optJSONArray("artists")?.optJSONObject(0)?.optString("name")?.ifBlank { null } ?: return emptyList()
        return artistTracks(artist, exclude = trackId)
    }

    suspend fun recentReleases(artistName: String, days: Int): List<MusicApi.Album> {
        val a = findArtist(artistName) ?: return emptyList()
        val since = java.time.LocalDate.now().minusDays(days.toLong()).toString()
        return runCatching {
            val arr = get("/artists/${a.id}/albums?include_groups=album,single&limit=20").optJSONArray("items") ?: JSONArray()
            (0 until arr.length()).mapNotNull { arr.optJSONObject(it)?.let(::albumFrom) }
                .filter { (it.releaseDate ?: "") >= since }
                .sortedByDescending { it.releaseDate }
        }.getOrDefault(emptyList())
    }

    // ------------------------------------------------------------------ tes playlists et tes titres likés

    private var meId: String? = null

    /** À qui est cette playlist, et avec quel compte Hush est connecté (pour expliquer un refus). */
    suspend fun ownerCheck(id: String): Triple<String, String, Boolean>? = runCatching {
        val p = get("/playlists/$id?fields=owner(id,display_name),collaborative")
        val o = p.optJSONObject("owner")
        val ownerId = o?.optString("id").orEmpty()
        val ownerName = o?.optString("display_name").orEmpty().ifBlank { ownerId }
        val meJ = get("/me")
        val myName = meJ.optString("display_name").ifBlank { meJ.optString("id") }
        Triple(ownerName, myName, ownerId == meJ.optString("id"))
    }.getOrNull()

    suspend fun me(): String {
        meId?.let { return it }
        return get("/me").optString("id").also { meId = it }
    }

    suspend fun myPlaylists(): List<MusicApi.Playlist> {
        val out = ArrayList<MusicApi.Playlist>()
        var url: String? = "/me/playlists?limit=50"
        var pages = 0
        while (url != null && pages < 20) {
            val j = get(url)
            val a = j.optJSONArray("items") ?: JSONArray()
            for (i in 0 until a.length()) a.optJSONObject(i)?.let(::playlistFrom)?.let(out::add)
            url = j.optString("next").takeIf { it.startsWith("http") }
            pages++
        }
        return out.distinctBy { it.id }
    }

    suspend fun playlistPage(id: String, next: String?): MusicApi.TrackPage {
        val j = if (next != null) get(next) else {
            // nouvelle adresse (« items », 2026), sinon l'ancienne, sinon la playlist entière (ses 100 premiers sons + la suite)
            runCatching { get("/playlists/$id/items?limit=50&market=from_token") }.getOrNull()
                ?: runCatching { get("/playlists/$id/tracks?limit=50&market=from_token") }.getOrNull()
                ?: runCatching { get("/playlists/$id?market=from_token").let { it.optJSONObject("items") ?: it.optJSONObject("tracks") } }.getOrNull()
                ?: get("/playlists/$id/items?limit=50&market=from_token")
        }
        val a = j.optJSONArray("items") ?: JSONArray()
        val tracks = (0 until a.length()).mapNotNull { a.optJSONObject(it)?.let(::rowTrack) }
        return MusicApi.TrackPage(tracks, j.optString("next").takeIf { it.startsWith("http") })
    }

    suspend fun favoritesPage(next: String?): MusicApi.TrackPage {
        val j = get(next ?: "/me/tracks?limit=50&market=from_token")
        val a = j.optJSONArray("items") ?: JSONArray()
        val tracks = (0 until a.length()).mapNotNull { a.optJSONObject(it)?.let(::rowTrack) }
        return MusicApi.TrackPage(tracks, j.optString("next").takeIf { it.startsWith("http") })
    }

    suspend fun createPlaylist(name: String, description: String?): MusicApi.Playlist {
        val body = JSONObject().put("name", name).put("public", false)
        if (!description.isNullOrBlank()) body.put("description", description)
        val j = send("POST", "/me/playlists", body) ?: throw MusicApi.ApiException("Spotify n'a pas créé la playlist")
        return playlistFrom(j) ?: throw MusicApi.ApiException("Spotify n'a pas créé la playlist")
    }

    suspend fun renamePlaylist(id: String, name: String) { send("PUT", "/playlists/$id", JSONObject().put("name", name)) }

    /** Sur Spotify, « supprimer » une playlist = ne plus la suivre. */
    suspend fun deletePlaylist(id: String) { send("DELETE", "/playlists/$id/followers") }

    internal suspend fun playlistTrackIds(id: String): Set<String> {
        val ids = HashSet<String>()
        var next: String? = null
        var pages = 0
        do {
            val p = playlistPage(id, next)
            p.tracks.forEach { ids += it.id }
            next = p.next; pages++
        } while (next != null && pages < 100)
        return ids
    }

    suspend fun addToPlaylist(id: String, trackIds: List<String>, checkExisting: Boolean) {
        val wanted = trackIds.distinct()
        val existing = if (checkExisting && Features.flags.value.noDuplicates) runCatching { playlistTrackIds(id) }.getOrNull() else null
        val toAdd = if (existing == null) wanted else wanted.filter { it !in existing }
        val skipped = wanted.size - toAdd.size
        if (toAdd.isEmpty()) {
            Player.showToast(if (wanted.size == 1) "Déjà dans cette playlist" else "Ces sons sont déjà dans cette playlist")
            return
        }
        toAdd.chunked(100).forEach { chunk ->
            val body = JSONObject().put("uris", JSONArray(chunk.map { "spotify:track:$it" }))
            val (code, _) = call("POST", "/playlists/$id/items", body)
            if (code !in 200..299) send("POST", "/playlists/$id/tracks", body)
        }
        if (skipped > 0) Player.showToast("$skipped déjà dans la playlist, ignoré${if (skipped > 1) "s" else ""}")
    }

    suspend fun clearPlaylist(id: String) {
        val body = JSONObject().put("uris", JSONArray())
        val (code, _) = call("PUT", "/playlists/$id/items", body)
        if (code !in 200..299) send("PUT", "/playlists/$id/tracks", body)
    }

    /** Ajoute des sons à une position précise (0 = en haut), sans message (synchronisation en fond). */
    suspend fun insertTracks(id: String, trackIds: List<String>, position: Int?) {
        trackIds.chunked(100).forEachIndexed { i, chunk ->
            val body = JSONObject().put("uris", JSONArray(chunk.map { "spotify:track:$it" }))
            if (position != null) body.put("position", position + i * 100)
            val (code, _) = call("POST", "/playlists/$id/items", body)
            if (code !in 200..299) send("POST", "/playlists/$id/tracks", body)
        }
    }

    suspend fun removeFromPlaylist(id: String, tracks: List<MusicApi.Result>) {
        val list = JSONArray(tracks.map { JSONObject().put("uri", it.itemId ?: "spotify:track:${it.id}") })
        val (code, _) = call("DELETE", "/playlists/$id/items", JSONObject().put("items", list))
        if (code !in 200..299) send("DELETE", "/playlists/$id/tracks", JSONObject().put("tracks", list))
    }

    // ------------------------------------------------------------------ piloter l'appli Spotify

    /** L'appareil où jouer : celui en cours, sinon ce téléphone. */
    /** Les appareils Spotify : celui qui joue déjà, ce téléphone, ou n'importe lequel. */
    private class Devices(val active: String?, val phone: String?, val any: String?)

    private suspend fun devices(): Devices {
        val a = runCatching { get("/me/player/devices").optJSONArray("devices") }.getOrNull() ?: return Devices(null, null, null)
        val all = (0 until a.length()).mapNotNull { a.optJSONObject(it) }
        fun id(o: JSONObject?) = o?.optString("id")?.ifBlank { null }
        val model = android.os.Build.MODEL.orEmpty().lowercase()
        val phones = all.filter { it.optString("type").equals("Smartphone", true) }
        val mine = phones.firstOrNull { model.isNotBlank() && it.optString("name").lowercase().let { n -> n.contains(model) || model.contains(n) } }
            ?: phones.singleOrNull()
        return Devices(id(all.firstOrNull { it.optBoolean("is_active") }), id(mine), id(all.firstOrNull()))
    }

    /**
     * Lance la lecture dans l'appli Spotify.
     * - Un appareil joue déjà (PC, enceinte…) : on joue dessus.
     * - Sinon on vise ce téléphone. S'il n'apparaît pas, Spotify dort : on le réveille en fond
     *   (service média + lien direct, à chaque essai) et on attend qu'il se montre, ~8 s au plus.
     * - Toujours rien : on prend n'importe quel appareil, puis on abandonne avec un message clair.
     */
    suspend fun play(body: JSONObject): Boolean {
        repeat(8) { attempt ->
            val d = devices()
            val dev = d.active ?: d.phone ?: if (attempt >= 6) d.any else null
            if (dev == null) {
                Player.appContext?.let { withContext(Dispatchers.Main) { Player.wakeSpotify(it, force = attempt == 0) } }
                delay(600L + attempt * 250L)
                return@repeat
            }
            val (code, j) = call("PUT", "/me/player/play?device_id=${enc(dev)}", body)
            if (code in 200..299) return true
            if (code == 403) throw MusicApi.ApiException(errorText(code, j))
            Player.appContext?.let { withContext(Dispatchers.Main) { Player.wakeSpotify(it) } }
            delay(600L + attempt * 250L)
        }
        throw MusicApi.ApiException("Spotify ne répond pas : ouvre l'appli Spotify une fois")
    }

    suspend fun playTracks(ids: List<String>, offset: Int = 0) =
        play(JSONObject().put("uris", JSONArray(ids.take(100).map { "spotify:track:$it" })).put("offset", JSONObject().put("position", offset)))

    /** Une playlist, un album, un artiste ou tes titres likés, éventuellement à partir d'un son précis. */
    suspend fun playContext(contextUri: String, startTrackId: String? = null): Boolean {
        val body = JSONObject().put("context_uri", contextUri)
        if (startTrackId != null) body.put("offset", JSONObject().put("uri", "spotify:track:$startTrackId"))
        return play(body)
    }

    /** Tes « Titres likés » (= Ma musique) comme une playlist : Spotify enchaîne lui-même. */
    suspend fun likedContext(): String = "spotify:user:${me()}:collection"

    /** Ce qui joue d'après Spotify : id du son, contexte (playlist, album…), aléatoire intelligent. */
    data class Now(val trackId: String?, val contextUri: String?, val smartShuffle: Boolean)
    suspend fun now(): Now? = runCatching {
        val j = get("/me/player")
        Now(
            j.optJSONObject("item")?.optString("id")?.ifBlank { null },
            j.optJSONObject("context")?.optString("uri")?.ifBlank { null },
            j.optBoolean("smart_shuffle", false),
        )
    }.getOrNull()

    suspend fun queue(trackId: String) { send("POST", "/me/player/queue?uri=${enc("spotify:track:$trackId")}") }

    suspend fun shuffle(on: Boolean) { send("PUT", "/me/player/shuffle?state=$on") }

    /** Lecture en boucle : "off", "context" (toute la playlist / l'album) ou "track" (le son). */
    suspend fun repeat(state: String) { send("PUT", "/me/player/repeat?state=$state") }

    /** État en boucle actuel de Spotify (null si inconnu). */
    suspend fun repeatState(): String? = runCatching { get("/me/player").optString("repeat_state").ifBlank { null } }.getOrNull()

    suspend fun like(trackId: String, on: Boolean) {
        val uri = enc("spotify:track:$trackId")
        val (code, _) = call(if (on) "PUT" else "DELETE", "/me/library?uris=$uri")
        if (code !in 200..299) send(if (on) "PUT" else "DELETE", "/me/tracks", JSONObject().put("ids", JSONArray(listOf(trackId))))
    }

    /** Ce son est-il dans tes Titres likés ? (null si Spotify ne répond pas) */
    suspend fun isSaved(trackId: String): Boolean? = withContext(Dispatchers.IO) {
        val token = runCatching { SpotifyAuth.accessToken() }.getOrNull() ?: return@withContext null
        fun ask(url: String): Boolean? = runCatching {
            val c = URL(API + url).openConnection() as HttpURLConnection
            c.setRequestProperty("Authorization", "Bearer $token")
            c.setRequestProperty("Accept", "application/json")
            c.connectTimeout = 8_000; c.readTimeout = 10_000
            if (c.responseCode !in 200..299) return@runCatching null
            JSONArray(c.inputStream.bufferedReader().readText()).optBoolean(0)
        }.getOrNull()
        ask("/me/library/contains?uris=" + enc("spotify:track:$trackId")) ?: ask("/me/tracks/contains?ids=$trackId")
    }
}
