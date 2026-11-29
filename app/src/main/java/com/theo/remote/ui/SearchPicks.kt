package com.theo.remote.ui

import android.content.Context
import com.theo.remote.TidalApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.json.JSONArray
import org.json.JSONObject

/**
 * « Récents » de la recherche, façon Spotify : sons, artistes, albums et playlists ouverts
 * depuis la recherche, mélangés du plus récent au plus ancien.
 */
object SearchPicks {
    enum class Kind { Track, Artist, Album, Playlist }

    data class Pick(
        val kind: Kind,
        val id: String,
        val title: String,
        val sub: String,
        val cover: String?,
        val at: Long,
        /** Pour rouvrir un album ou une playlist sans le rechercher. */
        val count: Int = 0,
        val year: String? = null,
    ) {
        val key get() = kind.name + ":" + id
    }

    private const val MAX = 20
    private var prefs: android.content.SharedPreferences? = null
    private val _list = MutableStateFlow<List<Pick>>(emptyList())
    val list: StateFlow<List<Pick>> = _list

    fun init(ctx: Context) {
        if (prefs != null) return
        val p = ctx.applicationContext.getSharedPreferences("hush", Context.MODE_PRIVATE)
        prefs = p
        _list.value = runCatching {
            val a = JSONArray(p.getString("searchPicks", "[]"))
            (0 until a.length()).map { i ->
                val o = a.getJSONObject(i)
                Pick(
                    Kind.valueOf(o.getString("k")), o.getString("id"), o.optString("t"), o.optString("s"),
                    o.optString("c").ifBlank { null }, o.optLong("at"), o.optInt("n"), o.optString("y").ifBlank { null },
                )
            }
        }.getOrDefault(emptyList())
    }

    private fun save() {
        val a = JSONArray()
        _list.value.forEach { p ->
            a.put(JSONObject().put("k", p.kind.name).put("id", p.id).put("t", p.title).put("s", p.sub)
                .put("c", p.cover ?: "").put("at", p.at).put("n", p.count).put("y", p.year ?: ""))
        }
        prefs?.edit()?.putString("searchPicks", a.toString())?.apply()
    }

    private fun add(p: Pick) {
        _list.value = (listOf(p) + _list.value.filter { it.key != p.key }).take(MAX)
        save()
    }

    fun track(r: TidalApi.Result) = add(Pick(Kind.Track, r.id, r.fullTitle, r.artistLine, r.coverUrl, System.currentTimeMillis()))
    fun artist(a: TidalApi.Artist) = add(Pick(Kind.Artist, a.id, a.name, "Artiste", a.pictureUrl, System.currentTimeMillis()))
    fun album(a: TidalApi.Album) = add(Pick(Kind.Album, a.id, a.title, listOfNotNull("Album", a.artist).joinToString(" · "), a.coverUrl, System.currentTimeMillis(), a.count, a.year))
    fun playlist(p: TidalApi.Playlist) = add(Pick(Kind.Playlist, p.id, p.name, "Playlist", p.coverUrl, System.currentTimeMillis(), p.count))

    fun remove(p: Pick) { _list.value = _list.value.filter { it.key != p.key }; save() }
    fun clear() { _list.value = emptyList(); save() }

    fun asArtist(p: Pick) = TidalApi.Artist(p.id, p.title, p.cover)
    fun asAlbum(p: Pick) = TidalApi.Album(p.id, p.title, p.sub.removePrefix("Album").removePrefix(" · ").ifBlank { null }, p.cover, p.year, p.count, null)
    fun asPlaylist(p: Pick) = TidalApi.Playlist(p.id, p.title, p.count, p.cover)
}
