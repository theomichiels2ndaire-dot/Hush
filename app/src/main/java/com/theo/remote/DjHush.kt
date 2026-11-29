package com.theo.remote

import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

/**
 * DJ Hush : une radio infinie à ton goût. Elle passe par la file mixte de Hush
 * (les sons sont lancés dans Tidal comme d'habitude) et se rallonge toute seule.
 */
object DjHush {
    data class State(
        val on: Boolean = false,
        val busy: String? = null,
        val energy: DjLogic.Energy = DjLogic.Energy.Normal,
        val counts: Map<DjLogic.Src, Int> = emptyMap(),
    )

    private val _state = MutableStateFlow(State())
    val state: StateFlow<State> = _state

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var watcher: Job? = null
    private var ctx: Context? = null

    private var taste = DjLogic.Taste()
    private val strikes = HashMap<String, Int>()
    @Volatile private var pool: List<DjLogic.Cand> = emptyList()
    private val results = java.util.concurrent.ConcurrentHashMap<String, TidalApi.Result>()
    private val played = LinkedHashSet<String>()
    private val recentArtists = ArrayList<String>()
    private val picked = HashMap<String, DjLogic.Cand>()
    private var slot = 0

    // ---------------------------------------------------------------- goûts gardés

    private fun prefs(c: Context) = c.applicationContext.getSharedPreferences("hush_dj", Context.MODE_PRIVATE)

    private fun loadTaste(c: Context) {
        val raw = prefs(c).getString("taste", null) ?: return
        runCatching {
            val o = JSONObject(raw)
            val more = HashMap<String, Int>()
            o.optJSONObject("more")?.let { m -> m.keys().forEach { more[it] = m.optInt(it) } }
            fun set(n: String) = o.optJSONArray(n)?.let { a -> (0 until a.length()).map { a.getString(it) }.toSet() } ?: emptySet()
            taste = DjLogic.Taste(more, set("keys"), set("artists"))
            o.optJSONObject("strikes")?.let { m -> m.keys().forEach { strikes[it] = m.optInt(it) } }
        }
    }

    private fun saveTaste(c: Context) {
        val o = JSONObject()
        o.put("more", JSONObject(taste.more as Map<*, *>))
        o.put("keys", JSONArray(taste.bannedKeys.toList()))
        o.put("artists", JSONArray(taste.bannedArtists.toList()))
        o.put("strikes", JSONObject(strikes as Map<*, *>))
        prefs(c).edit().putString("taste", o.toString()).apply()
    }

    /** Remet à zéro les « plus de ça » et « jamais ça ». */
    fun resetTaste(c: Context) { taste = DjLogic.Taste(); strikes.clear(); saveTaste(c); TidalRemote.showToast("DJ Hush a tout oublié") }

    val bannedCount get() = taste.bannedKeys.size + taste.bannedArtists.size

    // ---------------------------------------------------------------- lancement

    fun setEnergy(e: DjLogic.Energy) { _state.value = _state.value.copy(energy = e) }

    fun start(c: Context) {
        if (_state.value.busy != null) return
        ctx = c.applicationContext
        loadTaste(c)
        scope.launch {
            _state.value = _state.value.copy(busy = "Je regarde tes favoris…")
            val ok = runCatching { buildPool(c) }.onFailure { TidalRemote.showToast(com.theo.remote.ui.netError(it)) }.isSuccess
            if (!ok || pool.isEmpty()) { _state.value = _state.value.copy(busy = null); if (ok) TidalRemote.showToast("Pas encore assez de favoris pour DJ Hush"); return@launch }
            played.clear(); recentArtists.clear(); picked.clear(); slot = 0
            val first = next(8)
            if (first.isEmpty()) { _state.value = _state.value.copy(busy = null); return@launch }
            _state.value = _state.value.copy(busy = null, on = true)
            MixQueue.play(c, first, viaTidal = false) // la radio se rallonge toute seule : Hush garde la main
            TidalRemote.note("DJ Hush lancé (${pool.size} sons en réserve)")
            watch()
        }
    }

    fun stop() {
        watcher?.cancel(); watcher = null
        _state.value = _state.value.copy(on = false)
    }

    /** Le son en cours, s'il vient de la radio. */
    private fun currentCand(): DjLogic.Cand? {
        val e = MixQueue.current() as? LocalMusic.Entry.T ?: return null
        return picked[e.r.id]
    }

    /** « Plus de ça » : plus de cet artiste, et des sons proches ajoutés à la réserve. */
    fun moreOfThis() {
        val c = ctx ?: return
        val cur = currentCand() ?: run { TidalRemote.showToast("Lance DJ Hush d'abord"); return }
        taste = DjLogic.moreOf(taste, cur.artist)
        saveTaste(c)
        TidalRemote.showToast("Plus de ${cur.artist}")
        scope.launch { runCatching { addSimilar(cur.id) } }
    }

    /** « Jamais ça » : le son ne repasse plus et on passe au suivant. */
    fun neverThis() {
        val c = ctx ?: return
        val cur = currentCand() ?: run { TidalRemote.showToast("Lance DJ Hush d'abord"); return }
        val k = cur.artistKey
        strikes[k] = (strikes[k] ?: 0) + 1
        taste = DjLogic.never(taste, cur, strikes[k] ?: 1)
        saveTaste(c)
        TidalRemote.showToast(if (cur.artistKey in taste.bannedArtists) "Plus jamais ${cur.artist}" else "Ce son ne repassera plus")
        TidalRemote.next("dj")
    }

    // ---------------------------------------------------------------- réserve

    private suspend fun buildPool(c: Context) = withContext(Dispatchers.IO) {
        val favs = com.theo.remote.ui.InstantPlaylist.favorites { p -> _state.value = _state.value.copy(busy = p) }
        val now = System.currentTimeMillis()
        val last = HashMap<String, Long>()
        History.entries.value.forEach { e ->
            val k = QueueLogic.norm(e.title) + "|" + QueueLogic.norm(QueueLogic.mainArtist(e.artist))
            last[k] = maxOf(last[k] ?: 0L, e.lastPlayed)
        }
        val out = ArrayList<DjLogic.Cand>()
        favs.forEach { r ->
            results[r.id] = r
            val k = QueueLogic.norm(r.title) + "|" + QueueLogic.norm(QueueLogic.mainArtist(r.artistLine))
            val src = if (DjLogic.isForgotten(last[k] ?: 0L, now)) DjLogic.Src.Forgotten else DjLogic.Src.Fav
            out += DjLogic.Cand(r.id, r.title, r.artistLine, src, r.bpm)
        }
        pool = out
        // découvertes : des sons proches de quelques favoris au hasard (jamais d'API privée : catalogue public de Tidal)
        _state.value = _state.value.copy(busy = "Je cherche des découvertes…")
        favs.shuffled().take(4).forEach { runCatching { addSimilar(it.id) } }
        publishCounts()
    }

    private suspend fun addSimilar(trackId: String) = withContext(Dispatchers.IO) {
        val favIds = pool.filter { it.src != DjLogic.Src.Discovery }.map { it.id }.toSet()
        val sim = TidalApi.similarTracks(trackId).filter { it.id !in favIds && !results.containsKey(it.id) }
        sim.forEach { results[it.id] = it }
        pool = pool + sim.map { DjLogic.Cand(it.id, it.title, it.artistLine, DjLogic.Src.Discovery, it.bpm) }
        publishCounts()
    }

    private fun publishCounts() {
        _state.value = _state.value.copy(counts = pool.groupingBy { it.src }.eachCount())
    }

    private fun next(n: Int): List<LocalMusic.Entry> {
        val got = DjLogic.pick(pool, taste, played, recentArtists, n, _state.value.energy, slot)
        slot += got.size
        got.forEach { played += it.key; recentArtists += it.artist; picked[it.id] = it }
        while (recentArtists.size > 6) recentArtists.removeAt(0)
        return got.mapNotNull { results[it.id] }.map { LocalMusic.Entry.T(it) }
    }

    /** Rallonge la radio quand il reste peu de sons, et s'arrête si tu lances autre chose. */
    private fun watch() {
        watcher?.cancel()
        watcher = scope.launch {
            while (isActive) {
                delay(4_000)
                if (!MixQueue.active || MixQueue.current()?.let { it is LocalMusic.Entry.T && picked.containsKey(it.r.id) } == false) { stop(); break }
                if (MixQueue.remaining() < 4) {
                    // la réserve s'épuise : on la regarnit avec des sons proches du son en cours
                    if (pool.count { it.key !in played } < 10) currentCand()?.let { runCatching { addSimilar(it.id) } }
                    val more = next(8)
                    if (more.isEmpty()) { played.clear() } else MixQueue.extend(more, shuffle = false)
                }
            }
        }
    }
}
