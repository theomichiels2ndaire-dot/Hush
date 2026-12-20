package com.theo.remote

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.audiofx.AudioEffect
import android.media.audiofx.DynamicsProcessing
import android.media.audiofx.Virtualizer
import android.os.Build
import android.os.Handler
import android.os.Looper
import androidx.core.content.ContextCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlin.math.cos
import kotlin.math.log10

/**
 * Basses, égaliseur (avec la correction des écouteurs, voir [Eq]) et son 8D, appliqués sur le son de Spotify.
 * On se branche sur la session audio de Spotify quand il l'annonce, sinon sur la sortie générale du téléphone.
 */
object AudioFx {
    enum class Status { Off, Spotify, Global, Blocked }

    private val _bass = MutableStateFlow(0)
    /** 0 = normal, 1..12 = basses + */
    val bass: StateFlow<Int> = _bass
    private val _spatial = MutableStateFlow(false)
    val spatial: StateFlow<Boolean> = _spatial
    private val _status = MutableStateFlow(Status.Off)
    val status: StateFlow<Status> = _status

    private var prefs: android.content.SharedPreferences? = null
    private var spotifySession: Int? = null
    private var dp: DynamicsProcessing? = null
    private var virt: Virtualizer? = null
    private var receiver: BroadcastReceiver? = null
    private val main = Handler(Looper.getMainLooper())
    private var angle = 0.0

    /** 12 niveaux de basses (dB sur les graves) ; le limiteur évite la saturation. */
    private val BASS_DB = floatArrayOf(0f, 2f, 4f, 5.5f, 7f, 8.5f, 10f, 11.5f, 13f, 14.5f, 16f, 17.5f, 19f)
    const val BASS_MAX = 12

    fun init(context: Context) {
        if (prefs != null) return
        val p = context.applicationContext.getSharedPreferences("hush", Context.MODE_PRIVATE)
        prefs = p
        _bass.value = p.getInt("fxBass", 0).coerceIn(0, BASS_MAX)
        _spatial.value = p.getBoolean("fxSpatial", false)
        spotifySession = p.getInt("fxSession", 0).takeIf { it != 0 }
        Eq.init(context)
    }

    /** Écoute les annonces de session audio (Spotify en envoie quand il lance la lecture). */
    fun register(context: Context) {
        init(context)
        if (receiver == null) {
            val r = object : BroadcastReceiver() {
                override fun onReceive(c: Context, i: Intent) {
                    val pkg = i.getStringExtra(AudioEffect.EXTRA_PACKAGE_NAME).orEmpty()
                    if (!pkg.contains("spotify", ignoreCase = true)) return
                    val id = i.getIntExtra(AudioEffect.EXTRA_AUDIO_SESSION, 0)
                    if (i.action == AudioEffect.ACTION_OPEN_AUDIO_EFFECT_CONTROL_SESSION && id != 0) {
                        main.removeCallbacks(closeLater)
                        // Spotify ré-annonce souvent la même session à chaque son : on garde les effets tels quels
                        // (les recréer à chaque son faisait un petit trou au début du son)
                        if (id == spotifySession && (dp != null || !wanted())) return
                        spotifySession = id
                        prefs?.edit()?.putInt("fxSession", id)?.apply()
                        apply()
                    } else if (i.action == AudioEffect.ACTION_CLOSE_AUDIO_EFFECT_CONTROL_SESSION && id == spotifySession) {
                        // souvent suivi tout de suite d'une nouvelle annonce (changement de son) : on attend avant de tout défaire
                        main.removeCallbacks(closeLater)
                        main.postDelayed(closeLater, 2000)
                    }
                }
            }
            receiver = r
            val f = IntentFilter().apply {
                addAction(AudioEffect.ACTION_OPEN_AUDIO_EFFECT_CONTROL_SESSION)
                addAction(AudioEffect.ACTION_CLOSE_AUDIO_EFFECT_CONTROL_SESSION)
            }
            runCatching { ContextCompat.registerReceiver(context, r, f, ContextCompat.RECEIVER_EXPORTED) }
        }
        apply()
    }

    /** Spotify a vraiment fermé sa session (pas de nouvelle annonce dans les 2 s). */
    private val closeLater = Runnable {
        spotifySession = null
        prefs?.edit()?.remove("fxSession")?.apply()
        apply()
    }

    /** Des effets sont-ils demandés ? */
    private fun wanted(): Boolean {
        val f = Features.flags.value
        return (f.bass && _bass.value > 0) || (f.spatial && _spatial.value) || Eq.wanted()
    }

    /** Pour le rapport. */
    fun describe(): String = "basses ${_bass.value}/$BASS_MAX · 8D ${_spatial.value} · ${Eq.describe()} · ${_status.value} · session ${spotifySession ?: "?"}"

    fun unregister(context: Context) {
        receiver?.let { runCatching { context.unregisterReceiver(it) } }
        receiver = null
        release()
    }

    fun setBass(level: Int) {
        _bass.value = level.coerceIn(0, BASS_MAX)
        prefs?.edit()?.putInt("fxBass", _bass.value)?.apply()
        apply()
    }

    fun cycleBass() = setBass((_bass.value + 1) % (BASS_MAX + 1))

    fun setSpatial(on: Boolean) {
        _spatial.value = on
        prefs?.edit()?.putBoolean("fxSpatial", on)?.apply()
        apply()
    }

    private fun release() {
        main.removeCallbacks(rotate)
        bandCount = 0
        runCatching { dp?.release() }; dp = null
        runCatching { virt?.release() }; virt = null
        _status.value = Status.Off
    }

    /** (Re)crée les effets selon les réglages. */
    fun apply() {
        release()
        val f = Features.flags.value
        val bass = if (f.bass) _bass.value else 0
        val spatial = f.spatial && _spatial.value
        if (bass == 0 && !spatial && !Eq.wanted()) return
        if (Build.VERSION.SDK_INT < 28) { _status.value = Status.Blocked; return }
        val sessions = listOfNotNull(spotifySession, 0).distinct()
        for (session in sessions) {
            val ok = runCatching { build(session, bass, spatial) }.isSuccess
            if (ok) {
                _status.value = if (session == 0) Status.Global else Status.Spotify
                if (spatial) main.post(rotate)
                return
            }
            runCatching { dp?.release() }; dp = null
            runCatching { virt?.release() }; virt = null
        }
        _status.value = Status.Blocked
    }

    /** Basses (le bouton ≋) à la fréquence f : pleines sous 60 Hz, puis de moins en moins jusqu'à 1 kHz. */
    internal fun bassAt(g: Float, f: Float): Float =
        Eq.interp(listOf(20f to g, 60f to g, 150f to g * 0.6f, 400f to g * 0.15f, 1000f to 0f), f)

    /** Baisse générale (dB) pour garder de la marge quand on monte des fréquences ; le limiteur fait le reste. */
    @Volatile private var headroom = 0f
    private var bandCount = 0

    /** Gains des bandes : basses + égaliseur + correction des écouteurs. */
    private fun bandGains(n: Int, bass: Int): Pair<FloatArray, FloatArray> {
        val edges = Eq.bandEdges(n)
        val g = BASS_DB[bass]
        val gains = FloatArray(n) { i ->
            val c = Eq.bandCenter(edges, i)
            (bassAt(g, c) + Eq.totalAt(c)).coerceIn(-24f, 24f)
        }
        edges[n - 1] = 24000f // la dernière bande va jusqu'en haut
        return edges to gains
    }

    private fun eqOf(n: Int, bass: Int): DynamicsProcessing.Eq {
        val (edges, gains) = bandGains(n, bass)
        val eq = DynamicsProcessing.Eq(true, true, n)
        for (i in 0 until n) {
            eq.getBand(i).apply { isEnabled = true; cutoffFrequency = edges[i]; this.gain = gains[i] }
        }
        headroom = -0.4f * (gains.maxOrNull() ?: 0f).coerceAtLeast(0f)
        return eq
    }

    /** L'égaliseur a bougé : on met à jour les bandes sans recréer l'effet (pas de coupure pendant que tu glisses). */
    fun refreshEq() {
        val d = dp
        if (d == null || !wanted() || bandCount == 0) { apply(); return }
        val bass = if (Features.flags.value.bass) _bass.value else 0
        val ok = runCatching {
            d.setPreEqAllChannelsTo(eqOf(bandCount, bass))
            if (!(Features.flags.value.spatial && _spatial.value)) d.setInputGainAllChannelsTo(headroom)
        }.isSuccess
        if (!ok) apply()
    }

    private fun build(session: Int, bass: Int, spatial: Boolean) {
        // 32 bandes pour suivre finement la courbe des écouteurs ; moins si le téléphone refuse
        var made: DynamicsProcessing? = null
        for (n in intArrayOf(32, 16, 10)) {
            made = runCatching {
                val cfg = DynamicsProcessing.Config.Builder(
                    DynamicsProcessing.VARIANT_FAVOR_FREQUENCY_RESOLUTION,
                    2,
                    true, n, // égaliseur avant
                    false, 0,
                    false, 0,
                    true, // limiteur, pour ne pas saturer
                ).build()
                val dd = DynamicsProcessing(0, session, cfg)
                try { dd.setPreEqAllChannelsTo(eqOf(n, bass)) } catch (e: Exception) { runCatching { dd.release() }; throw e }
                bandCount = n
                dd
            }.getOrNull()
            if (made != null) break
        }
        val d = made ?: error("égaliseur refusé")
        d.setInputGainAllChannelsTo(headroom)
        d.setEnabled(true)
        dp = d
        if (spatial) {
            virt = runCatching {
                Virtualizer(0, session).apply { setStrength(1000); setEnabled(true) }
            }.getOrNull()
        }
    }

    /** 8D : le son tourne doucement d'une oreille à l'autre (un tour toutes les ~8 s). */
    private val rotate = object : Runnable {
        override fun run() {
            val d = dp ?: return
            angle += 2 * Math.PI * 0.04 / 8.0
            val c = cos(angle)
            val l = 0.25 + 0.75 * (1 + c) / 2
            val r = 0.25 + 0.75 * (1 - c) / 2
            val base = headroom
            runCatching {
                d.setInputGainbyChannel(0, base + (20 * log10(l)).toFloat())
                d.setInputGainbyChannel(1, base + (20 * log10(r)).toFloat())
            }
            main.postDelayed(this, if (Player.state.value.isPlaying) 60L else 1000L)
        }
    }
}
