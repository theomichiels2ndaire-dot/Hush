package com.theo.remote

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

/**
 * La playlist « Diamants » : tous les sons notés en diamant, du plus récent au plus ancien.
 * Une note ne garde que le titre et l'artiste : on retrouve chaque son dans le catalogue Spotify
 * une seule fois, puis on le garde sur le téléphone.
 */
object DiamondList {
    private const val FILE = "diamonds_resolved.json"
    private val mem = HashMap<String, MusicApi.Result>()
    private var loaded = false
    private val lock = Mutex()

    /** Les sons en diamant (notes), le dernier mis en diamant en premier. */
    fun entries(): List<Ratings.Entry> =
        Ratings.items.value.values.filter { it.kind == Ratings.Kind.Track && it.diamond }.sortedByDescending { it.at }

    fun count() = entries().size

    /** Les sons Spotify de la playlist (ceux qu'on n'a pas retrouvés sont simplement absents). */
    suspend fun tracks(ctx: Context): List<MusicApi.Result> = lock.withLock {
        withContext(Dispatchers.IO) {
            load(ctx)
            var changed = false
            val out = ArrayList<MusicApi.Result>()
            for (e in entries()) {
                val r = mem[e.key] ?: runCatching { resolve(e) }.getOrNull()?.also { mem[e.key] = it; changed = true }
                if (r != null) out += r
            }
            if (changed) save(ctx)
            out.distinctBy { it.id }
        }
    }

    private fun n(s: String) = s.lowercase().substringBefore(" (").substringBefore(" [").substringBefore(" - ").replace(Regex("[^\\p{L}\\p{N}]"), "")

    private suspend fun resolve(e: Ratings.Entry): MusicApi.Result? {
        val main = e.artist.split(",", "&", " feat", " ft.", " x ").first().trim()
        val res = MusicApi.search("${e.title} $main")
        val t = n(e.title); val a = n(main); val all = n(e.artist)
        fun artistOk(r: MusicApi.Result) = r.artists.any { x -> n(x) == a || (n(x).isNotEmpty() && all.contains(n(x))) }
        return res.firstOrNull { n(it.title) == t && artistOk(it) }
            ?: res.firstOrNull { n(it.title) == t }
            ?: res.firstOrNull { (n(it.title).startsWith(t) || t.startsWith(n(it.title))) && artistOk(it) }
    }

    private fun load(ctx: Context) {
        if (loaded) return
        loaded = true
        runCatching {
            val o = JSONObject(java.io.File(ctx.filesDir, FILE).readText())
            val keys = o.getJSONArray("k")
            val res = History.decodeResults(o.getString("r"))
            for (i in 0 until minOf(keys.length(), res.size)) mem[keys.getString(i)] = res[i]
        }
    }

    private fun save(ctx: Context) {
        runCatching {
            val ks = mem.keys.toList()
            val o = JSONObject().put("k", JSONArray(ks)).put("r", History.encodeResults(ks.map { mem.getValue(it) }))
            java.io.File(ctx.filesDir, FILE).writeText(o.toString())
        }
    }
}
