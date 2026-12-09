package com.theo.remote

import android.content.Context
import android.media.AudioManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Pause en douceur : le son baisse en fondu avant la pause et remonte en fondu à la reprise,
 * au lieu de couper net. Le volume d'origine est toujours remis (même si Hush est fermé en plein fondu).
 */
object SoftPause {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var job: Job? = null
    private var base = -1
    private var lastSet = -1

    private fun am() = Player.appContext?.getSystemService(AudioManager::class.java)
    private fun prefs() = Player.appContext?.getSharedPreferences("soft_pause", Context.MODE_PRIVATE)

    /** Au démarrage : un fondu interrompu (appli tuée) a pu laisser le son bas, on le remet. */
    fun recover() {
        if (job?.isActive == true) return
        val v = prefs()?.getInt("vol", -1) ?: -1
        if (v >= 0) runCatching { am()?.setStreamVolume(AudioManager.STREAM_MUSIC, v, 0) }
        prefs()?.edit()?.remove("vol")?.apply()
    }

    /** Envoie la pause ou la lecture avec un fondu. false = pas de fondu possible (la commande n'est pas envoyée). */
    fun run(pause: Boolean, send: () -> Unit): Boolean {
        val f = Features.flags.value
        if (!f.softPause) return false
        val m = am() ?: return false
        // un fondu était en cours (double appui) : on remet le volume avant de repartir
        job?.cancel(); restore()
        val b = m.getStreamVolume(AudioManager.STREAM_MUSIC)
        if (b <= 1) return false
        base = b; lastSet = b
        prefs()?.edit()?.putInt("vol", b)?.apply()
        job = scope.launch {
            try {
                if (pause) {
                    ramp(m, 1f, 0f, 420)
                    send()
                    delay(350)
                } else {
                    set(m, 0f)
                    send()
                    // on attend que Spotify joue vraiment avant de remonter
                    withTimeoutOrNull(1800) { Player.state.first { it.advancing } }
                    delay(80)
                    ramp(m, 0f, 1f, 700)
                }
            } finally { restore() }
        }
        return true
    }

    private suspend fun ramp(m: AudioManager, from: Float, to: Float, ms: Long) {
        val steps = 14
        for (i in 1..steps) {
            val p = i / steps.toFloat()
            val e = if (to < from) p * p else 1f - (1f - p) * (1f - p)
            if (!set(m, from + (to - from) * e)) return
            delay(ms / steps)
        }
    }

    /** false = tu as touché au volume pendant le fondu : on te laisse la main. */
    private fun set(m: AudioManager, frac: Float): Boolean {
        if (base < 0) return false
        val cur = m.getStreamVolume(AudioManager.STREAM_MUSIC)
        if (lastSet >= 0 && cur != lastSet) { base = -1; prefs()?.edit()?.remove("vol")?.apply(); return false }
        val v = (base * frac).toInt().coerceIn(0, base)
        if (v != cur) runCatching { m.setStreamVolume(AudioManager.STREAM_MUSIC, v, 0) }
        lastSet = v
        return true
    }

    private fun restore() {
        if (base >= 0) runCatching { am()?.setStreamVolume(AudioManager.STREAM_MUSIC, base, 0) }
        base = -1; lastSet = -1
        prefs()?.edit()?.remove("vol")?.apply()
    }
}
