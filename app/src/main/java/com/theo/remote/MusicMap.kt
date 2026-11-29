package com.theo.remote

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/**
 * La carte de ta musique (4.0) : d'où viennent les artistes que tu écoutes.
 * Le pays de chaque artiste vient de MusicBrainz (base musicale libre et publique),
 * une seule fois par artiste, puis il est gardé sur le téléphone.
 */
object MusicMap {
    data class Country(val code: String, val artists: List<Pair<String, Int>>) {
        val plays get() = artists.sumOf { it.second }
    }

    data class State(val loading: Boolean = false, val done: Int = 0, val total: Int = 0, val countries: List<Country> = emptyList(), val unknown: Int = 0)

    private val _state = MutableStateFlow(State())
    val state: StateFlow<State> = _state

    private fun prefs(c: Context) = c.applicationContext.getSharedPreferences("hush_map", Context.MODE_PRIVATE)

    /** Tes artistes et leur nombre d'écoutes (la base 4.0 si elle en a assez, sinon l'historique). */
    private fun myArtists(): List<Pair<String, Int>> {
        val counts = HashMap<String, Pair<String, Int>>()
        fun add(artist: String, n: Int) {
            val main = artist.split(",", "&", " feat", " ft.").first().trim()
            if (main.isBlank()) return
            val k = QueueLogic.norm(main)
            val cur = counts[k]
            counts[k] = (cur?.first ?: main) to ((cur?.second ?: 0) + n)
        }
        val db = HushDb.top(0L, 500)
        if (db.sumOf { it.count } >= 50) db.forEach { add(it.artist, it.count) }
        else History.entries.value.forEach { add(it.artist, it.plays.size.coerceAtLeast(1)) }
        return counts.values.sortedByDescending { it.second }.take(120)
    }

    suspend fun load(ctx: Context) = withContext(Dispatchers.IO) {
        if (_state.value.loading) return@withContext
        val p = prefs(ctx)
        val cache = runCatching { JSONObject(p.getString("countries", "{}") ?: "{}") }.getOrDefault(JSONObject())
        val artists = myArtists()
        _state.value = _state.value.copy(loading = true, done = 0, total = artists.size)
        var done = 0
        for ((name, _) in artists) {
            val k = QueueLogic.norm(name)
            if (!cache.has(k)) {
                cache.put(k, lookup(name) ?: "")
                p.edit().putString("countries", cache.toString()).apply()
                delay(1100) // MusicBrainz demande au plus une requête par seconde
            }
            done++
            if (done % 3 == 0) _state.value = _state.value.copy(done = done, countries = group(artists, cache))
        }
        _state.value = State(false, done, artists.size, group(artists, cache), artists.count { cache.optString(QueueLogic.norm(it.first)).isBlank() })
    }

    private fun group(artists: List<Pair<String, Int>>, cache: JSONObject): List<Country> =
        artists.mapNotNull { (n, c) -> cache.optString(QueueLogic.norm(n)).takeIf { it.length == 2 }?.let { it to (n to c) } }
            .groupBy({ it.first }, { it.second })
            .map { (code, l) -> Country(code, l.sortedByDescending { it.second }) }
            .sortedByDescending { it.plays }

    /** Le pays (code à 2 lettres) d'un artiste, d'après MusicBrainz. */
    private fun lookup(name: String): String? = runCatching {
        val q = URLEncoder.encode("artist:\"$name\"", "UTF-8")
        val c = URL("https://musicbrainz.org/ws/2/artist/?query=$q&fmt=json&limit=3").openConnection() as HttpURLConnection
        c.setRequestProperty("User-Agent", "Hush/${BuildConfig.VERSION_NAME} ( tmichiels78@gmail.com )")
        c.connectTimeout = 8000; c.readTimeout = 8000
        val body = c.inputStream.bufferedReader().use { it.readText() }
        val arr = JSONObject(body).optJSONArray("artists") ?: return@runCatching null
        val target = QueueLogic.norm(name)
        val best = (0 until arr.length()).map { arr.getJSONObject(it) }
            .firstOrNull { QueueLogic.norm(it.optString("name")) == target && it.optInt("score") >= 80 }
            ?: return@runCatching null
        best.optString("country").takeIf { it.length == 2 }
            ?: best.optJSONObject("area")?.optJSONArray("iso-3166-1-codes")?.optString(0)?.takeIf { it.length == 2 }
    }.getOrNull()

    /** Drapeau à partir du code pays. */
    fun flag(code: String): String = code.uppercase().map { Character.toChars(0x1F1E6 + (it - 'A')).concatToString() }.joinToString("")

    fun countryName(code: String): String = java.util.Locale("", code).getDisplayCountry(java.util.Locale.FRANCE).ifBlank { code }

    /** Position approximative (latitude, longitude) des pays, pour placer les points sur la carte. */
    val centers: Map<String, Pair<Float, Float>> = mapOf(
        "FR" to (46.6f to 2.4f), "BE" to (50.6f to 4.6f), "CH" to (46.8f to 8.2f), "LU" to (49.8f to 6.1f), "MC" to (43.7f to 7.4f),
        "GB" to (54f to -2f), "IE" to (53.2f to -8f), "DE" to (51f to 10f), "NL" to (52.2f to 5.5f), "IT" to (42.8f to 12.5f),
        "ES" to (40f to -3.7f), "PT" to (39.6f to -8f), "AT" to (47.6f to 14f), "SE" to (62f to 15f), "NO" to (61f to 9f),
        "DK" to (56f to 10f), "FI" to (63f to 26f), "IS" to (65f to -18f), "PL" to (52f to 19f), "CZ" to (49.8f to 15.5f),
        "HU" to (47.2f to 19.5f), "RO" to (46f to 25f), "BG" to (42.7f to 25.3f), "GR" to (39f to 22f), "RS" to (44f to 21f),
        "HR" to (45.1f to 15.2f), "UA" to (49f to 32f), "RU" to (58f to 45f), "TR" to (39f to 35f), "IL" to (31.4f to 35f),
        "LB" to (33.9f to 35.9f), "SA" to (24f to 45f), "AE" to (24f to 54f), "IR" to (32f to 53f), "PK" to (30f to 70f),
        "IN" to (22f to 79f), "CN" to (35f to 104f), "JP" to (36f to 138f), "KR" to (36.5f to 127.8f), "TW" to (23.7f to 121f),
        "HK" to (22.3f to 114.2f), "TH" to (15f to 101f), "VN" to (16f to 107f), "PH" to (12f to 122f), "ID" to (-2f to 118f),
        "MY" to (4f to 102f), "SG" to (1.35f to 103.8f), "AU" to (-25f to 134f), "NZ" to (-41f to 174f),
        "US" to (39f to -98f), "CA" to (56f to -106f), "MX" to (23f to -102f), "CU" to (21.5f to -79f), "JM" to (18.1f to -77.3f),
        "HT" to (19f to -72.3f), "DO" to (18.7f to -70.2f), "PR" to (18.2f to -66.5f), "TT" to (10.7f to -61.2f),
        "CO" to (4f to -73f), "VE" to (7f to -66f), "BR" to (-10f to -52f), "AR" to (-34f to -64f), "CL" to (-33f to -71f),
        "PE" to (-9f to -75f), "MA" to (32f to -6f), "DZ" to (28f to 3f), "TN" to (34f to 9f), "EG" to (27f to 30f),
        "SN" to (14.5f to -14.5f), "ML" to (17f to -4f), "CI" to (7.5f to -5.5f), "GH" to (8f to -1f), "NG" to (9f to 8f),
        "CM" to (6f to 12f), "CD" to (-3f to 23f), "CG" to (-1f to 15f), "GA" to (-0.8f to 11.6f), "AO" to (-12f to 18f),
        "ZA" to (-29f to 24f), "KE" to (0f to 38f), "ET" to (9f to 40f), "TZ" to (-6f to 35f), "GN" to (10f to -11f),
        "BF" to (12f to -1.5f), "TG" to (8.6f to 0.8f), "BJ" to (9.3f to 2.3f), "MG" to (-19f to 47f), "RE" to (-21.1f to 55.5f),
        "GP" to (16.2f to -61.5f), "MQ" to (14.6f to -61f), "GF" to (4f to -53f), "KM" to (-11.9f to 43.9f),
    )
}
