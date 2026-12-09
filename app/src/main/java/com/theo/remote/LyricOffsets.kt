package com.theo.remote

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.json.JSONObject

/**
 * Paroles en avance ou en retard sur un son : le décalage choisi est gardé pour ce son.
 * Positif = les paroles arrivent plus tôt (elles étaient en retard sur la voix).
 */
object LyricOffsets {
    private const val PREFS = "lyric_offsets"
    private val _all = MutableStateFlow<Map<String, Int>>(emptyMap())
    val all: StateFlow<Map<String, Int>> = _all
    private var loaded = false

    private fun prefs() = Player.appContext?.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    private fun load() {
        if (loaded) return
        val p = prefs() ?: return
        loaded = true
        _all.value = runCatching {
            val o = JSONObject(p.getString("o", "{}") ?: "{}")
            o.keys().asSequence().associateWith { o.getInt(it) }
        }.getOrDefault(emptyMap())
    }

    fun key(title: String, artist: String) = History.keyOf(title, artist)

    fun get(title: String?, artist: String?): Int {
        if (title == null) return 0
        load()
        return _all.value[key(title, artist.orEmpty())] ?: 0
    }

    fun shift(title: String, artist: String, deltaMs: Int) = set(title, artist, get(title, artist) + deltaMs)

    fun set(title: String, artist: String, ms: Int) {
        load()
        val k = key(title, artist)
        val v = ms.coerceIn(-10_000, 10_000)
        _all.value = if (v == 0) _all.value - k else _all.value + (k to v)
        prefs()?.edit()?.putString("o", JSONObject(_all.value as Map<*, *>).toString())?.apply()
    }
}
