package com.theo.remote

import android.graphics.Bitmap
import android.os.SystemClock
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

/**
 * « Suivant » instantané à l'écran : dès l'appui, Hush affiche le son d'après (titre, artiste, pochette
 * déjà chargée en avance) sans attendre que Tidal ait fini de le charger. Le vrai son prend le relais
 * dès que Tidal l'annonce. C'est juste de l'affichage : la lecture, elle, reste celle de Tidal.
 */
object NextPreview {
    data class Next(val title: String, val artist: String, val cover: String?)
    data class Preview(val fromKey: String, val track: TidalRemote.Track, val at: Long)

    private val _preview = MutableStateFlow<Preview?>(null)
    val preview: StateFlow<Preview?> = _preview

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val covers = android.util.LruCache<String, Bitmap>(6)
    @Volatile private var prefetched: String? = null

    /** Le son qui viendra après celui en cours, d'après ce que Hush et Tidal savent. */
    fun predict(s: TidalRemote.State = TidalRemote.state.value): Next? {
        TidalRemote.upNext.value.firstOrNull()?.let { return Next(it.fullTitle, it.artistLine, it.coverUrl) }
        when (val e = MixQueue.peekNext()) {
            is LocalMusic.Entry.T -> return Next(e.r.fullTitle, e.r.artistLine, e.r.coverUrl)
            is LocalMusic.Entry.L -> return Next(e.t.title, e.t.artist, e.t.art)
            null -> {}
        }
        // (pas l'ancien contexte gardé de côté : il pouvait être périmé et montrer un mauvais son)
        val i = s.queue.indexOfFirst { it.id == s.activeQueueId }
        if (i >= 0) s.queue.getOrNull(i + 1)?.let { return Next(it.title, it.subtitle, it.icon) }
        return null
    }

    /** Charge en avance la pochette du prochain son (appelé quand un son démarre). */
    fun prefetch() {
        if (!Features.flags.value.instantNext) return
        val url = predict()?.cover ?: return
        if (url == prefetched || covers.get(url) != null) return
        prefetched = url
        val ctx = TidalRemote.appContext ?: return
        scope.launch {
            runCatching {
                val req = coil.request.ImageRequest.Builder(ctx).data(if (url.startsWith("/")) java.io.File(url) else url)
                    .size(600).allowHardware(false).build()
                val d = coil.Coil.imageLoader(ctx).execute(req).drawable
                (d as? android.graphics.drawable.BitmapDrawable)?.bitmap?.let { covers.put(url, it) }
            }
        }
    }

    /** Appui sur « suivant » : on montre tout de suite le prochain son. */
    fun show() {
        if (!Features.flags.value.instantNext) return
        val s = TidalRemote.state.value
        val cur = s.track ?: return
        val n = predict(s) ?: return
        val art = n.cover?.let { covers.get(it) }
        _preview.value = Preview("${cur.title}|${cur.artist}", TidalRemote.Track(n.title, n.artist, "", art, 0L), SystemClock.elapsedRealtime())
    }

    fun clear() { _preview.value = null }

    /** L'état à afficher : celui de Tidal, ou le prochain son si on vient d'appuyer sur « suivant ». */
    fun display(s: TidalRemote.State, p: Preview?): TidalRemote.State {
        if (p == null) return s
        val key = s.track?.let { "${it.title}|${it.artist}" }
        if (key != p.fromKey || SystemClock.elapsedRealtime() - p.at > 6000) return s
        return s.copy(track = p.track, positionMs = 0, positionUpdatedAt = 0, advancing = false, tidalFavorite = null, isPlaying = true)
    }
}
