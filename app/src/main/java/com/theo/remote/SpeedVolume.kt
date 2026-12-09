package com.theo.remote

import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.media.AudioManager
import android.os.Looper
import android.os.SystemClock
import kotlinx.coroutines.flow.MutableStateFlow

/**
 * Volume selon la vitesse (mode voiture) : plus tu roules vite, plus le volume monte un peu
 * pour couvrir le bruit de la route ; il redescend en ville et à l'arrêt.
 * Le volume que tu règles toi-même reste la base : Hush ajoute seulement quelques crans par-dessus.
 */
object SpeedVolume {
    /** Vitesse lissée en km/h (null tant qu'on n'en a pas). */
    val speedKmh = MutableStateFlow<Int?>(null)
    /** Crans ajoutés au volume en ce moment. */
    val boost = MutableStateFlow(0)

    private var lm: LocationManager? = null
    private var listener: LocationListener? = null
    private var base = -1
    private var lastSet = -1
    private var lastChangeAt = 0L
    private val recent = ArrayDeque<Float>()

    fun hasPermission(ctx: Context) =
        ctx.checkSelfPermission(android.Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED

    @SuppressLint("MissingPermission")
    fun start(context: Context) {
        if (listener != null || !hasPermission(context)) return
        val ctx = context.applicationContext
        val am = ctx.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        base = am.getStreamVolume(AudioManager.STREAM_MUSIC)
        lastSet = base
        boost.value = 0
        recent.clear()
        val m = ctx.getSystemService(Context.LOCATION_SERVICE) as LocationManager
        val l = LocationListener { loc -> onLocation(ctx, loc) }
        runCatching { m.requestLocationUpdates(LocationManager.GPS_PROVIDER, 1000L, 0f, l, Looper.getMainLooper()) }
            .onFailure { return }
        lm = m
        listener = l
    }

    fun stop(context: Context) {
        val l = listener ?: return
        runCatching { lm?.removeUpdates(l) }
        listener = null
        lm = null
        // on rend le volume d'avant (si tu ne l'as pas changé entre-temps)
        val am = context.applicationContext.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        if (boost.value > 0 && am.getStreamVolume(AudioManager.STREAM_MUSIC) == lastSet && base >= 0) {
            runCatching { am.setStreamVolume(AudioManager.STREAM_MUSIC, base, 0) }
        }
        boost.value = 0
        speedKmh.value = null
        LocalPlayer.onSpeed(null)
    }

    private fun onLocation(ctx: Context, loc: Location) {
        if (!loc.hasSpeed()) return
        recent.addLast(loc.speed * 3.6f)
        while (recent.size > 3) recent.removeFirst()
        val kmh = recent.average().toFloat()
        speedKmh.value = kmh.toInt()
        // tes sons du téléphone accélèrent avec la voiture (option)
        LocalPlayer.onSpeed(kmh)
        if (!Features.flags.value.speedVolume) return

        val am = ctx.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        val max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
        val cur = am.getStreamVolume(AudioManager.STREAM_MUSIC)
        // tu as touché au volume : ton réglage devient la nouvelle base
        if (cur != lastSet) { base = (cur - boost.value).coerceAtLeast(0); lastSet = cur }

        // jusqu'à ~20 % de crans en plus : rien sous 30 km/h, le maximum vers 110 km/h
        val maxBoost = maxOf(1, kotlin.math.round(max * 0.2f).toInt())
        val exact = maxBoost * ((kmh - 30f) / 80f).coerceIn(0f, 1f)
        val b = boost.value
        // petite marge pour ne pas faire du yo-yo autour d'un seuil
        val target = when {
            exact >= b + 0.6f -> kotlin.math.floor(exact + 0.4f).toInt()
            exact <= b - 0.6f -> kotlin.math.ceil(exact - 0.4f).toInt().coerceAtLeast(0)
            else -> b
        }
        val now = SystemClock.elapsedRealtime()
        if (target != b && now - lastChangeAt > 4000) {
            val v = (base + target).coerceIn(0, max)
            runCatching { am.setStreamVolume(AudioManager.STREAM_MUSIC, v, 0) }
            boost.value = target
            lastSet = v
            lastChangeAt = now
        }
    }
}
