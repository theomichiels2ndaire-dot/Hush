package com.theo.remote

import android.content.Context
import android.os.SystemClock
import org.json.JSONObject

/**
 * Mesure de vitesse : combien Spotify met à réagir à chaque bouton (pause, lecture, suivant, précédent, lancement).
 * Les dernières mesures sont gardées et affichées dans le rapport, pour savoir ce qui traîne.
 */
object Speed {
    private val started = HashMap<String, Long>()
    private val samples = HashMap<String, ArrayList<Long>>()
    private var app: Context? = null

    fun init(ctx: Context) {
        app = ctx.applicationContext
        val sp = app?.getSharedPreferences("hush_speed", Context.MODE_PRIVATE) ?: return
        // nouvelle version : on repart de zéro, pour que le rapport mesure bien la version installée
        if (sp.getInt("ver", 0) != BuildConfig.VERSION_CODE) { sp.edit().clear().putInt("ver", BuildConfig.VERSION_CODE).apply(); return }
        val text = sp.getString("s", null) ?: return
        runCatching {
            val o = JSONObject(text)
            o.keys().forEach { k -> val a = o.getJSONArray(k); samples[k] = ArrayList((0 until a.length()).map { a.getLong(it) }) }
        }
    }

    /** Tu viens d'appuyer. */
    fun start(kind: String) { started[kind] = SystemClock.elapsedRealtime() }

    /** Spotify a réagi (on ignore ce qui arrive plus de 15 s après : ce n'est plus la réponse à ton appui). */
    fun end(kind: String) {
        val t0 = started.remove(kind) ?: return
        val dt = SystemClock.elapsedRealtime() - t0
        if (dt > 15_000) return
        val l = samples.getOrPut(kind) { ArrayList() }
        l.add(dt); while (l.size > 30) l.removeAt(0)
        save()
    }

    private fun save() {
        val o = JSONObject()
        samples.forEach { (k, v) -> o.put(k, org.json.JSONArray(v)) }
        app?.getSharedPreferences("hush_speed", Context.MODE_PRIVATE)?.edit()?.putString("s", o.toString())?.apply()
    }

    /** Lignes pour le rapport : du plus lent au plus rapide. */
    fun report(): List<String> = samples.filter { it.value.isNotEmpty() }
        .map { (k, v) -> Triple(k, v.average(), v.max()) to v.size }
        .sortedByDescending { it.first.second }
        .map { (t, n) -> "${t.first} : moyenne ${fmt(t.second)} · max ${fmt(t.third.toDouble())} ($n mesures)" }

    private fun fmt(ms: Double) = if (ms < 1000) "${ms.toInt()} ms" else String.format(java.util.Locale.FRANCE, "%.1f s", ms / 1000)
}
