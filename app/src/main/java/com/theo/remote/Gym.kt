package com.theo.remote

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/**
 * Mode muscu : une séance avec compteur de séries et minuteur de repos.
 * Le minuteur tourne même écran éteint (le téléphone reste éveillé le temps du repos, pas plus),
 * avec une notif qui affiche le compte à rebours. À la fin : vibration et une voix qui te dit de reprendre.
 * Pendant la séance, les sons calmes peuvent passer tout seuls (d'après leurs tags Last.fm).
 */
object GymMode {
    data class State(
        val active: Boolean = false,
        /** début de la séance (SystemClock.elapsedRealtime) */
        val startedAt: Long = 0L,
        /** séries finies */
        val sets: Int = 0,
        /** fin du repos (elapsedRealtime), 0 = pas en repos */
        val restEnd: Long = 0L,
        /** durée totale du repos en cours (ms), pour l'anneau */
        val restTotal: Long = 0L,
        /** sons calmes passés pendant la séance */
        val skipped: Int = 0,
    ) {
        val resting get() = restEnd > 0L
    }

    private val _state = MutableStateFlow(State())
    val state: StateFlow<State> = _state
    private val _shown = MutableStateFlow(false)
    val shown: StateFlow<Boolean> = _shown

    private val main = Handler(Looper.getMainLooper())
    private val io = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var app: Context? = null
    private var wake: PowerManager.WakeLock? = null
    /** volume d'avant le repos (si on l'a baissé), et celui qu'on a mis */
    private var duckedFrom: Int? = null
    private var duckedTo: Int? = null

    /** Ouvre l'écran (et démarre une séance si aucune n'est en cours). */
    fun open(ctx: Context) {
        app = ctx.applicationContext
        if (!_state.value.active) {
            _state.value = State(active = true, startedAt = SystemClock.elapsedRealtime())
            kept.clear(); lastSkipped = null
        }
        _shown.value = true
        notifyNow()
    }

    /** Pour les captures d'écran des tests. */
    internal fun testShow(s: State) { _state.value = s; _shown.value = true }

    /** Cache l'écran ; la séance continue (le minuteur et la notif aussi). */
    fun hide() { _shown.value = false }

    /** Fin de la séance. */
    fun stop() {
        val s = _state.value
        if (s.active) {
            val min = ((SystemClock.elapsedRealtime() - s.startedAt) / 60_000).toInt()
            Player.showToast("Séance finie : $min min · ${s.sets} série${if (s.sets > 1) "s" else ""}")
        }
        cancelTimers()
        restoreVolume()
        _state.value = State()
        _shown.value = false
        cancelNotif()
    }

    /** « Série finie » : on compte la série et on lance le repos. */
    fun setDone(ctx: Context) {
        app = ctx.applicationContext
        val s = _state.value
        if (!s.active) return
        _state.value = s.copy(sets = s.sets + 1)
        startRest(Features.flags.value.gymRest)
    }

    fun setRestDefault(seconds: Int) {
        Features.set(Features.flags.value.copy(gymRest = seconds))
    }

    private fun startRest(seconds: Int) {
        val ms = seconds * 1000L
        val now = SystemClock.elapsedRealtime()
        _state.value = _state.value.copy(restEnd = now + ms, restTotal = ms)
        holdAwake(ms + 15_000)
        duck()
        schedule()
        notifyNow()
    }

    /** +15 s / −15 s sur le repos en cours. */
    fun addRest(deltaSec: Int) {
        val s = _state.value
        if (!s.resting) return
        val now = SystemClock.elapsedRealtime()
        val end = (s.restEnd + deltaSec * 1000L).coerceAtLeast(now + 1000)
        _state.value = s.copy(restEnd = end, restTotal = (s.restTotal + deltaSec * 1000L).coerceAtLeast(end - now))
        holdAwake(end - now + 15_000)
        schedule()
        notifyNow()
    }

    /** Reprendre tout de suite (sans annonce). */
    fun skipRest() = endRest(announce = false)

    private val tenLeft = Runnable {
        if (_state.value.resting && Features.flags.value.gymVoice) app?.let { DjVoice.announce(it, "Dix secondes.") }
    }
    private val finish = Runnable { endRest(announce = true) }

    private fun schedule() {
        main.removeCallbacks(tenLeft); main.removeCallbacks(finish)
        val left = _state.value.restEnd - SystemClock.elapsedRealtime()
        if (left > 12_000) main.postDelayed(tenLeft, left - 10_000)
        main.postDelayed(finish, left.coerceAtLeast(0))
    }

    private fun endRest(announce: Boolean) {
        val s = _state.value
        if (!s.resting) return
        main.removeCallbacks(tenLeft); main.removeCallbacks(finish)
        _state.value = s.copy(restEnd = 0L, restTotal = 0L)
        restoreVolume()
        val ctx = app
        if (announce && ctx != null) {
            val f = Features.flags.value
            if (f.gymBuzz) buzz(ctx)
            if (f.gymVoice) DjVoice.announce(ctx, line(s.sets + 1))
        }
        notifyNow()
        // on laisse le temps à la voix de finir avant de rendre la main au téléphone
        main.postDelayed({ releaseAwake() }, 6000)
    }

    internal fun line(next: Int, pick: Int = (0..3).random()): String = when (pick) {
        0 -> "C'est reparti. Série $next."
        1 -> "Allez, série $next."
        2 -> "Repos fini. On attaque la série $next."
        else -> "Au boulot, série $next."
    }

    private fun cancelTimers() {
        main.removeCallbacks(tenLeft); main.removeCallbacks(finish)
        releaseAwake()
    }

    private fun holdAwake(ms: Long) {
        val ctx = app ?: return
        runCatching {
            if (wake == null) {
                wake = ctx.getSystemService(PowerManager::class.java)?.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "hush:muscu")?.apply { setReferenceCounted(false) }
            }
            wake?.acquire(ms)
        }
    }

    private fun releaseAwake() {
        if (_state.value.resting) return
        runCatching { if (wake?.isHeld == true) wake?.release() }
    }

    private fun buzz(ctx: Context) {
        runCatching {
            val v = ctx.getSystemService(Vibrator::class.java) ?: return
            v.vibrate(VibrationEffect.createWaveform(longArrayOf(0, 180, 120, 180, 120, 380), -1))
        }
    }

    // ------------------------------------------------------------------ volume pendant le repos

    private fun duck() {
        if (!Features.flags.value.gymDuck) return
        val am = app?.getSystemService(AudioManager::class.java) ?: return
        runCatching {
            val cur = am.getStreamVolume(AudioManager.STREAM_MUSIC)
            if (duckedFrom != null || cur <= 1) return
            val low = (cur * 0.6f).toInt().coerceAtLeast(1)
            am.setStreamVolume(AudioManager.STREAM_MUSIC, low, 0)
            duckedFrom = cur; duckedTo = low
        }
    }

    private fun restoreVolume() {
        val from = duckedFrom ?: return
        val to = duckedTo
        duckedFrom = null; duckedTo = null
        val am = app?.getSystemService(AudioManager::class.java) ?: return
        runCatching {
            // si tu as touché au volume entre-temps, on ne te le reprend pas
            if (am.getStreamVolume(AudioManager.STREAM_MUSIC) == to) am.setStreamVolume(AudioManager.STREAM_MUSIC, from, 0)
        }
    }

    // ------------------------------------------------------------------ sons calmes

    private val tagCache = HashMap<String, List<String>>()
    private val kept = HashSet<String>()
    private var lastSkipped: String? = null

    private val CALM = listOf(
        "chill", "chillout", "mellow", "sad", "slow", "ballad", "acoustic", "piano", "ambient", "lo-fi", "lofi",
        "relax", "calm", "soft", "sleep", "lullaby", "downtempo", "melanchol", "emotional", "love song", "slow jam", "dreamy",
    )
    private val HYPE = listOf(
        "hype", "workout", "gym", "banger", "energetic", "energy", "aggressive", "hard", "drill", "phonk", "trap", "rage",
        "dance", "club", "party", "edm", "metal", "rock", "upbeat",
    )

    /** Un son est-il calme d'après ses tags ? Il faut un tag calme parmi les premiers, et aucun tag énergique. */
    internal fun isCalm(tags: List<String>): Boolean {
        val top = tags.take(6).map { it.lowercase() }
        if (top.any { t -> HYPE.any { t.contains(it) } }) return false
        return top.take(4).any { t -> CALM.any { t.contains(it) } }
    }

    /** Appelé quand le son change (par Player). */
    fun onTrack(ctx: Context, title: String, artist: String) {
        val s = _state.value
        if (!s.active || !Features.flags.value.gymSkipCalm) return
        val key = History.keyOf(title, artist)
        if (key in kept) return
        // tu es revenu sur le son qu'on venait de passer : tu veux le garder
        if (key == lastSkipped) { kept += key; lastSkipped = null; return }
        val apiKey = LastFm.apiKey
        if (apiKey.isBlank()) return
        io.launch {
            val tags = tagCache[key] ?: fetchTags(title, artist, apiKey)?.also { tagCache[key] = it } ?: return@launch
            if (!isCalm(tags)) return@launch
            withContext(Dispatchers.Main) {
                val t = Player.state.value.track ?: return@withContext
                if (History.keyOf(t.title, t.artist) != key || !_state.value.active) return@withContext
                lastSkipped = key
                _state.value = _state.value.copy(skipped = _state.value.skipped + 1)
                Player.next()
                Player.showToast("Son calme passé · reviens en arrière pour le garder")
            }
        }
    }

    private fun fetchTags(title: String, artist: String, key: String): List<String>? = runCatching {
        val a = artist.split(",", "&", " feat", " ft.").first().trim()
        val url = "https://ws.audioscrobbler.com/2.0/?method=track.gettoptags&format=json&autocorrect=1" +
            "&artist=${URLEncoder.encode(a, "UTF-8")}&track=${URLEncoder.encode(DjVoice.cleanTitle(title), "UTF-8")}" +
            "&api_key=${URLEncoder.encode(key, "UTF-8")}"
        val c = URL(url).openConnection() as HttpURLConnection
        c.connectTimeout = 6000; c.readTimeout = 8000
        val arr = JSONObject(c.inputStream.bufferedReader().readText()).optJSONObject("toptags")?.optJSONArray("tag")
            ?: return@runCatching emptyList<String>()
        (0 until minOf(arr.length(), 8)).map { arr.getJSONObject(it).optString("name").lowercase() }
    }.getOrNull()

    // ------------------------------------------------------------------ notif

    private const val CHANNEL = "hush_gym"
    private const val NOTIF_ID = 11
    const val EXTRA_GYM = "hush.gym"

    private fun notifyNow() {
        val ctx = app ?: return
        val s = _state.value
        if (!s.active) { cancelNotif(); return }
        val nm = ctx.getSystemService(NotificationManager::class.java) ?: return
        if (nm.getNotificationChannel(CHANNEL) == null) {
            nm.createNotificationChannel(NotificationChannel(CHANNEL, "Mode muscu", NotificationManager.IMPORTANCE_LOW).apply {
                description = "La séance en cours et le minuteur de repos"
                setSound(null, null)
                enableVibration(false)
            })
        }
        val open = PendingIntent.getActivity(
            ctx, 11,
            Intent(ctx, MainActivity::class.java).putExtra(EXTRA_GYM, true).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val now = SystemClock.elapsedRealtime()
        val b = Notification.Builder(ctx, CHANNEL)
            .setSmallIcon(R.drawable.ic_notif)
            .setContentIntent(open)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setCategory(if (android.os.Build.VERSION.SDK_INT >= 31) Notification.CATEGORY_STOPWATCH else Notification.CATEGORY_PROGRESS)
            .setVisibility(Notification.VISIBILITY_PUBLIC)
        if (s.resting) {
            b.setContentTitle("Repos · série ${s.sets + 1} ensuite")
                .setContentText("${s.sets} série${if (s.sets > 1) "s" else ""} faite${if (s.sets > 1) "s" else ""}")
                .setUsesChronometer(true).setChronometerCountDown(true)
                .setWhen(System.currentTimeMillis() + (s.restEnd - now))
                .setShowWhen(true)
        } else {
            b.setContentTitle("Séance en cours · série ${s.sets + 1}")
                .setContentText("Touche pour ouvrir le mode muscu")
                .setUsesChronometer(true)
                .setWhen(System.currentTimeMillis() - (now - s.startedAt))
                .setShowWhen(true)
        }
        runCatching { nm.notify(NOTIF_ID, b.build()) }
    }

    private fun cancelNotif() {
        runCatching { app?.getSystemService(NotificationManager::class.java)?.cancel(NOTIF_ID) }
    }
}
