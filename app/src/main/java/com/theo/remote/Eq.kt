package com.theo.remote

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Handler
import android.os.Looper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.sqrt

/**
 * Égaliseur 10 bandes (avec ses préréglages) et correction des écouteurs.
 *
 * La correction vient d'AutoEQ : des milliers de casques et d'écouteurs mesurés en labo, avec pour chacun
 * la courbe qui le ramène à un son neutre et équilibré. On garde la liste des modèles dans l'appli
 * (assets/autoeq.tsv) et on télécharge la courbe du modèle choisi une seule fois.
 * Une correction est liée à un appareil : elle ne s'applique que quand CES écouteurs sont la sortie du son.
 *
 * Le calcul final (égaliseur + basses + correction) est fait par [AudioFx].
 */
object Eq {
    /** Les 10 bandes, en Hz. */
    val FREQS = floatArrayOf(31f, 62f, 125f, 250f, 500f, 1000f, 2000f, 4000f, 8000f, 16000f)
    val LABELS = listOf("31", "62", "125", "250", "500", "1k", "2k", "4k", "8k", "16k")
    const val MAX_DB = 12f

    class Preset(val id: String, val label: String, val gains: List<Float>)

    val PRESETS = listOf(
        Preset("flat", "Plat", listOf(0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f)),
        Preset("bass", "Basses", listOf(6f, 5.5f, 4f, 2f, 0f, 0f, 0f, 0f, 0f, 0f)),
        Preset("rap", "Rap", listOf(5f, 4.5f, 3f, 1f, -1f, -1f, 0f, 1.5f, 2f, 1.5f)),
        Preset("voice", "Voix", listOf(-2f, -2f, -1f, 0f, 1f, 2.5f, 3f, 2.5f, 1f, 0f)),
        Preset("treble", "Aigus", listOf(0f, 0f, 0f, 0f, 0f, 0f, 1f, 2.5f, 4f, 5f)),
        Preset("party", "Soirée", listOf(5f, 4f, 2f, 0f, -2f, -2f, 0f, 2f, 3.5f, 4f)),
        Preset("car", "Voiture", listOf(3f, 2.5f, 1.5f, 0f, -1f, -0.5f, 0.5f, 1.5f, 2.5f, 2f)),
        Preset("night", "Nuit", listOf(-1f, -1f, 0f, 0f, 0f, 0f, -1f, -2f, -3f, -4f)),
    )
    const val CUSTOM = "custom"

    data class State(
        /** id d'un préréglage, ou [CUSTOM] */
        val preset: String = "flat",
        val gains: List<Float> = List(10) { 0f },
        /** ton réglage perso, gardé même quand tu passes sur un préréglage */
        val custom: List<Float> = List(10) { 0f },
    ) {
        val flat get() = gains.all { it == 0f }
    }

    private val _state = MutableStateFlow(State())
    val state: StateFlow<State> = _state

    /** Une correction AutoEQ attachée à un appareil. [curve] = (Hz, dB), déjà calée à 0 dB vers 1 kHz. */
    data class Fix(val model: String, val path: String, val curve: List<Pair<Float, Float>>, val on: Boolean = true)

    private val _fixes = MutableStateFlow<Map<String, Fix>>(emptyMap())
    /** nom de l'appareil → sa correction */
    val fixes: StateFlow<Map<String, Fix>> = _fixes

    private val _output = MutableStateFlow<String?>(null)
    /** Les écouteurs ou le casque qui jouent le son en ce moment (null = haut-parleur du téléphone, voiture…). */
    val output: StateFlow<String?> = _output
    private val _outputKind = MutableStateFlow<String?>(null)
    val outputKind: StateFlow<String?> = _outputKind

    private var prefs: android.content.SharedPreferences? = null
    private var app: Context? = null
    private val main = Handler(Looper.getMainLooper())

    fun init(context: Context) {
        if (prefs != null) return
        val ctx = context.applicationContext
        app = ctx
        val p = ctx.getSharedPreferences("hush", Context.MODE_PRIVATE)
        prefs = p
        val gains = parse(p.getString("eqGains", null))
        val custom = parse(p.getString("eqCustom", null))
        _state.value = State(p.getString("eqPreset", "flat") ?: "flat", gains, custom)
        _fixes.value = decodeFixes(p.getString("eqFixes", null))
        runCatching {
            ctx.getSystemService(AudioManager::class.java)?.registerAudioDeviceCallback(object : AudioDeviceCallback() {
                override fun onAudioDevicesAdded(added: Array<out AudioDeviceInfo>) = later()
                override fun onAudioDevicesRemoved(removed: Array<out AudioDeviceInfo>) = later()
            }, main)
        }
        refreshOutput()
    }

    // le son met un instant à basculer vers le nouvel appareil
    private val refresh = Runnable { refreshOutput() }
    private fun later() { main.removeCallbacks(refresh); main.postDelayed(refresh, 1200) }

    /** Regarde quels écouteurs jouent le son, et réapplique les effets si ça a changé. */
    fun refreshOutput() {
        val ctx = app ?: return
        val am = ctx.getSystemService(AudioManager::class.java) ?: return
        val devs: List<AudioDeviceInfo> = runCatching {
            if (android.os.Build.VERSION.SDK_INT >= 33) {
                am.getAudioDevicesForAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).build())
            } else am.getDevices(AudioManager.GET_DEVICES_OUTPUTS).toList()
        }.getOrDefault(emptyList())
        val d = devs.firstOrNull { kindOf(it) != null }
        val name = d?.let { AutoResume.nameOf(it) }
        val kind = d?.let { kindOf(it) }
        if (name != _output.value || kind != _outputKind.value) {
            _output.value = name
            _outputKind.value = kind
            AudioFx.apply()
        }
    }

    private fun kindOf(d: AudioDeviceInfo): String? = when (d.type) {
        AudioDeviceInfo.TYPE_BLUETOOTH_A2DP -> "Bluetooth"
        AudioDeviceInfo.TYPE_WIRED_HEADSET, AudioDeviceInfo.TYPE_WIRED_HEADPHONES -> "Filaire"
        AudioDeviceInfo.TYPE_USB_HEADSET -> "USB"
        else -> if (android.os.Build.VERSION.SDK_INT >= 31 &&
            (d.type == AudioDeviceInfo.TYPE_BLE_HEADSET || d.type == AudioDeviceInfo.TYPE_BLE_SPEAKER)
        ) "Bluetooth" else null
    }

    // ------------------------------------------------------------------ égaliseur

    fun setPreset(id: String) {
        val s = _state.value
        val g = if (id == CUSTOM) s.custom else PRESETS.firstOrNull { it.id == id }?.gains ?: return
        update(s.copy(preset = id, gains = g))
    }

    /** Une bande bougée à la main : on passe sur « Perso ». */
    fun setBand(i: Int, db: Float) {
        val s = _state.value
        val v = (Math.round(db.coerceIn(-MAX_DB, MAX_DB) * 2) / 2f)
        if (s.gains.getOrNull(i) == v && s.preset == CUSTOM) return
        val g = s.gains.toMutableList().also { it[i] = v }
        update(s.copy(preset = CUSTOM, gains = g, custom = g))
    }

    fun reset() = setPreset("flat")

    private fun update(s: State) {
        _state.value = s
        prefs?.edit()?.putString("eqPreset", s.preset)?.putString("eqGains", s.gains.joinToString(","))
            ?.putString("eqCustom", s.custom.joinToString(","))?.apply()
        AudioFx.refreshEq()
    }

    private fun parse(s: String?): List<Float> {
        val l = s?.split(",")?.mapNotNull { it.toFloatOrNull() }
        return if (l != null && l.size == 10) l else List(10) { 0f }
    }

    // ------------------------------------------------------------------ courbe

    /** Interpolation en échelle log entre des points (Hz, dB), plate au-delà des bords. */
    internal fun interp(points: List<Pair<Float, Float>>, f: Float): Float {
        if (points.isEmpty()) return 0f
        if (f <= points.first().first) return points.first().second
        if (f >= points.last().first) return points.last().second
        var lo = 0
        var hi = points.size - 1
        while (hi - lo > 1) { val m = (lo + hi) / 2; if (points[m].first <= f) lo = m else hi = m }
        val (f0, g0) = points[lo]
        val (f1, g1) = points[hi]
        val t = ((ln(f) - ln(f0)) / (ln(f1) - ln(f0))).coerceIn(0f, 1f)
        // lissage doux entre deux bandes (pas de cassure)
        val s = t * t * (3 - 2 * t)
        return g0 + (g1 - g0) * s
    }

    /** Ton égaliseur à la fréquence f. */
    internal fun userAt(gains: List<Float>, f: Float): Float = interp(FREQS.indices.map { FREQS[it] to gains[it] }, f)

    /** La correction en cours (si les écouteurs qui jouent ont une correction allumée). */
    fun activeFix(): Fix? {
        if (!Features.flags.value.headphoneFix) return null
        val out = _output.value ?: return null
        return _fixes.value[out]?.takeIf { it.on && it.curve.isNotEmpty() }
    }

    /** Égaliseur + correction à la fréquence f (sans les basses, gérées à part par AudioFx). */
    fun totalAt(f: Float): Float {
        val user = if (Features.flags.value.equalizer) userAt(_state.value.gains, f) else 0f
        val fix = activeFix()?.let { interp(it.curve, f) } ?: 0f
        return user + fix
    }

    /** Quelque chose à appliquer ? */
    fun wanted(): Boolean = (Features.flags.value.equalizer && !_state.value.flat) || activeFix() != null

    // ------------------------------------------------------------------ AutoEQ

    class Model(val name: String, val path: String, val key: String)

    @Volatile private var index: List<Model>? = null

    private fun norm(s: String) = s.lowercase().replace(Regex("[^a-z0-9]"), "")

    /** La liste des modèles (6000 et quelques), lue une fois depuis l'appli. */
    suspend fun models(): List<Model> = index ?: withContext(Dispatchers.IO) {
        val ctx = app ?: return@withContext emptyList()
        val list = runCatching {
            ctx.assets.open("autoeq.tsv").bufferedReader().useLines { lines ->
                lines.mapNotNull { l ->
                    val i = l.indexOf('\t')
                    if (i <= 0) null else Model(l.substring(0, i), l.substring(i + 1), norm(l.substring(0, i)))
                }.toList()
            }
        }.getOrDefault(emptyList())
        index = list
        list
    }

    /** Recherche par mots (« buds2 pro », « sony xm4 »…). */
    suspend fun search(q: String, limit: Int = 40): List<Model> {
        val words = q.lowercase().split(Regex("\\s+")).map { norm(it) }.filter { it.isNotEmpty() }
        if (words.isEmpty()) return emptyList()
        return models().asSequence()
            .filter { m -> words.all { m.key.contains(it) } }
            .sortedBy { it.name.length }
            .take(limit).toList()
    }

    /** Le modèle qui ressemble le plus au nom Bluetooth des écouteurs (« Galaxy Buds2 Pro (5D3A) » → Samsung Galaxy Buds2 Pro). */
    suspend fun suggest(deviceName: String): Model? {
        val dev = norm(deviceName.replace(Regex("\\(.*?\\)"), ""))
        if (dev.length < 4) return null
        var best: Model? = null
        var bestScore = 0f
        for (m in models()) {
            if (m.name.contains('(')) continue // les variantes (ANC on, etc.) : seulement si tu les choisis
            val common = longestCommon(dev, m.key)
            if (common < 5) continue
            // part du nom de l'appareil retrouvée, un peu pénalisé si le modèle a beaucoup de lettres en plus
            val score = common.toFloat() / dev.length - (m.key.length - common) * 0.01f
            if (score > bestScore) { bestScore = score; best = m }
        }
        return best?.takeIf { bestScore >= 0.7f }
    }

    internal fun longestCommon(a: String, b: String): Int {
        var best = 0
        val prev = IntArray(b.length + 1)
        val cur = IntArray(b.length + 1)
        for (i in 1..a.length) {
            for (j in 1..b.length) {
                cur[j] = if (a[i - 1] == b[j - 1]) prev[j - 1] + 1 else 0
                if (cur[j] > best) best = cur[j]
            }
            System.arraycopy(cur, 0, prev, 0, cur.size)
        }
        return best
    }

    /** Télécharge la courbe du modèle et l'attache à cet appareil. */
    suspend fun applyModel(device: String, m: Model): Boolean {
        val curve = withContext(Dispatchers.IO) { runCatching { download(m.path) }.getOrNull() } ?: return false
        if (curve.size < 10) return false
        val fixes = _fixes.value.toMutableMap()
        fixes[device] = Fix(m.name, m.path, curve, on = true)
        saveFixes(fixes)
        return true
    }

    fun setFixOn(device: String, on: Boolean) {
        val f = _fixes.value[device] ?: return
        saveFixes(_fixes.value + (device to f.copy(on = on)))
    }

    fun forgetFix(device: String) = saveFixes(_fixes.value - device)

    private fun saveFixes(m: Map<String, Fix>) {
        _fixes.value = m
        val o = JSONObject()
        m.forEach { (k, f) ->
            o.put(k, JSONObject().put("m", f.model).put("p", f.path).put("o", f.on)
                .put("c", f.curve.joinToString(";") { "${it.first}:${it.second}" }))
        }
        prefs?.edit()?.putString("eqFixes", o.toString())?.apply()
        AudioFx.apply()
    }

    private fun decodeFixes(s: String?): Map<String, Fix> = runCatching {
        val o = JSONObject(s ?: return emptyMap())
        o.keys().asSequence().associateWith { k ->
            val j = o.getJSONObject(k)
            val curve = j.optString("c").split(";").mapNotNull { p ->
                val a = p.split(":")
                val f = a.getOrNull(0)?.toFloatOrNull()
                val g = a.getOrNull(1)?.toFloatOrNull()
                if (f != null && g != null) f to g else null
            }
            Fix(j.optString("m"), j.optString("p"), curve, j.optBoolean("o", true))
        }
    }.getOrDefault(emptyMap())

    private fun download(path: String): List<Pair<Float, Float>>? {
        val last = path.substringAfterLast('/')
        val url = URL("https://raw.githubusercontent.com/jaakkopasanen/AutoEq/master/results/$path/$last%20GraphicEQ.txt")
        val c = url.openConnection() as HttpURLConnection
        c.connectTimeout = 8000; c.readTimeout = 10000
        if (c.responseCode != 200) return null
        return parseGraphicEq(c.inputStream.bufferedReader().readText())
    }

    /**
     * « GraphicEQ: 20 -2.2; 21 -2.3; … » → points (Hz, dB).
     * AutoEQ cale la courbe pour que son maximum soit à 0 dB (donc tout plus bas) : on la recale à 0 dB vers 1 kHz,
     * pour ne pas perdre de volume, et on borne à ±12 dB.
     */
    internal fun parseGraphicEq(text: String): List<Pair<Float, Float>>? {
        val body = text.substringAfter("GraphicEQ:", "").trim()
        if (body.isEmpty()) return null
        val pts = body.split(";").mapNotNull { p ->
            val a = p.trim().split(Regex("\\s+"))
            val f = a.getOrNull(0)?.toFloatOrNull()
            val g = a.getOrNull(1)?.toFloatOrNull()
            if (f != null && g != null && f > 0) f to g else null
        }.sortedBy { it.first }
        if (pts.size < 10) return null
        val ref = interp(pts, 1000f)
        // on garde une cinquantaine de points (largement assez pour l'appli, et ça reste léger à sauver)
        val step = maxOf(1, pts.size / 60)
        return pts.filterIndexed { i, _ -> i % step == 0 || i == pts.size - 1 }
            .map { it.first to (it.second - ref).coerceIn(-MAX_DB, MAX_DB) }
    }

    // ------------------------------------------------------------------ pour AudioFx

    /** Bords des bandes (Hz) de l'égaliseur réellement appliqué : [n] bandes réparties en échelle log de 20 Hz à 20 kHz. */
    internal fun bandEdges(n: Int): FloatArray = FloatArray(n) { i -> 20f * 1000f.pow((i + 1f) / n) }

    /** Centre (moyenne géométrique) de la bande i. */
    internal fun bandCenter(edges: FloatArray, i: Int): Float {
        val lo = if (i == 0) 20f else edges[i - 1]
        return sqrt(lo * edges[i])
    }

    fun describe(): String {
        val s = _state.value
        val fix = activeFix()
        return "égaliseur ${s.preset}${if (s.flat) " (plat)" else ""} · sortie ${_output.value ?: "téléphone"}" +
            (fix?.let { " · correction ${it.model}" } ?: "")
    }
}
