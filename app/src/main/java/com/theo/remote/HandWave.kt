package com.theo.remote

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.media.AudioManager
import android.os.Handler
import android.os.Looper
import android.os.SystemClock

/**
 * Geste de la main (4.0) : passer la main au-dessus du téléphone (capteur de proximité, en haut de l'écran).
 *  - un passage : son suivant ;
 *  - deux passages rapprochés : son précédent.
 * Actif seulement quand Hush est à l'écran (lecteur, mode voiture, écran verrouillé Hush) : jamais dans un jeu.
 * Une main posée longtemps (téléphone dans la poche, appel) ne compte pas.
 */
object HandWave {
    private var sm: SensorManager? = null
    private var sensor: Sensor? = null
    private val main = Handler(Looper.getMainLooper())
    private var nearAt = 0L
    private var waves = 0
    private var users = 0
    private var ctx: Context? = null

    /** Durée d'un passage de main valable (trop court = bruit, trop long = main posée). */
    fun isWave(nearMs: Long) = nearMs in 60..900

    private val decide = Runnable {
        val n = waves
        waves = 0
        if (n == 1) { TidalRemote.next("geste main"); Diag.skipFrom("geste main") }
        else if (n >= 2) TidalRemote.previous()
    }

    private val listener = object : SensorEventListener {
        override fun onSensorChanged(e: SensorEvent) {
            val s = sensor ?: return
            val near = e.values.firstOrNull()?.let { it < s.maximumRange && it < 5f } ?: false
            val now = SystemClock.elapsedRealtime()
            if (near) { nearAt = now; return }
            val held = now - nearAt
            if (nearAt == 0L || !isWave(held)) { nearAt = 0L; return }
            nearAt = 0L
            // pendant un appel : rien
            val am = ctx?.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
            if (am != null && am.mode != AudioManager.MODE_NORMAL) return
            if (!TidalRemote.state.value.isPlaying && TidalRemote.state.value.track == null) return
            waves++
            main.removeCallbacks(decide)
            main.postDelayed(decide, 700)
        }
        override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
    }

    /** Un écran de Hush s'affiche (on compte, plusieurs écrans peuvent se chevaucher). */
    fun start(context: Context) {
        if (!Features.flags.value.handWave) return
        users++
        if (users > 1) return
        ctx = context.applicationContext
        val m = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager ?: return
        val p = m.getDefaultSensor(Sensor.TYPE_PROXIMITY) ?: return
        sm = m; sensor = p
        nearAt = 0L; waves = 0
        runCatching { m.registerListener(listener, p, SensorManager.SENSOR_DELAY_NORMAL) }
    }

    fun stop() {
        if (users > 0) users--
        if (users > 0) return
        runCatching { sm?.unregisterListener(listener) }
        main.removeCallbacks(decide)
        sm = null; sensor = null
    }
}
