package com.theo.remote

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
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

/**
 * La copie de « Diamants » sur ton compte Spotify : une vraie playlist, créée une fois,
 * puis tenue à jour (le dernier diamant en haut). Rien n'est fait sans le droit de modifier tes playlists.
 */
@OptIn(kotlinx.coroutines.FlowPreview::class)
object DiamondSync {
    private const val PREFS = "diamond_sync"
    private val scope = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.SupervisorJob() + Dispatchers.IO)
    private var started = false
    @Volatile private var myId: String? = null
    private var loadedId = false

    private fun prefs(ctx: Context) = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    /** La playlist Spotify tenue par Hush (cachée dans Hush : la playlist Diamants de Hush la remplace). */
    fun isMine(id: String): Boolean {
        if (!loadedId) {
            Player.appContext?.let { myId = prefs(it).getString("pl", null); loadedId = true }
        }
        return id == myId
    }

    fun init(ctx: Context) {
        if (started) return
        started = true
        val app = ctx.applicationContext
        myId = prefs(app).getString("pl", null); loadedId = true
        scope.launch {
            kotlinx.coroutines.flow.combine(
                Ratings.items,
                Features.flags,
                com.theo.remote.SpotifyAuth.canWrite,
            ) { items, f, canWrite ->
                val keys = items.values.filter { it.kind == Ratings.Kind.Track && it.diamond }.sortedByDescending { it.at }.map { it.key }
                Triple(keys, f.diamondSync, canWrite)
            }
                .distinctUntilChanged()
                .debounce(2500)
                .collect { (keys, on, canWrite) ->
                    if (on && canWrite) runCatching { sync(app, keys) }.onFailure { Player.log("Diamants sur Spotify : ${it.message}") }
                }
        }
    }

    private suspend fun sync(ctx: Context, keys: List<String>) {
        val p = prefs(ctx)
        val sig = keys.joinToString("\n")
        var id = p.getString("pl", null)
        if (id != null && p.getString("sig", null) == sig && p.getString("name", null) == "MASTERCLASS") return
        // pas encore de diamant : on ne crée pas une playlist vide
        if (id == null && keys.isEmpty()) return
        val wanted = DiamondList.tracks(ctx).map { it.id }
        if (id == null) {
            id = MusicApi.createPlaylist("MASTERCLASS", "Tes sons MASTERCLASS, tenue à jour par Hush").id
            p.edit().putString("pl", id).putString("name", "MASTERCLASS").apply()
            myId = id
        }
        // l'ancienne « Diamants » est renommée une fois
        if (p.getString("name", null) != "MASTERCLASS") {
            runCatching { MusicApi.renamePlaylist(id, "MASTERCLASS") }.onSuccess { p.edit().putString("name", "MASTERCLASS").apply() }
        }
        // ce qu'il y a déjà dans la playlist Spotify
        val current = ArrayList<MusicApi.Result>()
        var next: String? = null
        do {
            val page = MusicApi.playlistPage(id, next)
            current += page.tracks
            next = page.next
        } while (next != null && current.size < 2000)
        val have = current.map { it.id }.toSet()
        val toAdd = wanted.filter { it !in have }
        val toRemove = current.filter { it.id !in wanted.toSet() }
        if (toAdd.isNotEmpty()) MusicApi.insertTracks(id, toAdd, 0)
        if (toRemove.isNotEmpty()) MusicApi.removeFromPlaylist(id, toRemove)
        p.edit().putString("sig", sig).apply()
        if (toAdd.isNotEmpty() || toRemove.isNotEmpty()) Player.log("Diamants sur Spotify : +${toAdd.size} −${toRemove.size}")
    }
}

/** Le « moment diamant » : un son vient de passer en diamant (l'écran le fête). */
object DiamondMoment {
    data class Shot(val title: String, val artist: String, val cover: String?, val at: Long = System.currentTimeMillis())
    private val _shot = kotlinx.coroutines.flow.MutableStateFlow<Shot?>(null)
    val shot: kotlinx.coroutines.flow.StateFlow<Shot?> = _shot
    fun fire(title: String, artist: String, cover: String?) {
        if (!Features.flags.value.diamondMoment) return
        _shot.value = Shot(title, artist, cover)
    }
    fun done() { _shot.value = null }
}
