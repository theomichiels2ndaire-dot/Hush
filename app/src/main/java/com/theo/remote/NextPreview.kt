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
    /** Pochettes chargées en avance, rangées par « titre|artiste » du son. */
    private val covers = android.util.LruCache<String, Bitmap>(6)
    @Volatile private var prefetched: String? = null

    // pour le rapport : l'aperçu montrait-il le bon son ?
    @Volatile var hit = 0; private set
    @Volatile var miss = 0; private set
    @Volatile var noGuess = 0; private set
    @Volatile var noCover = 0; private set

    private fun keyOf(n: Next) = QueueLogic.norm(n.title) + "|" + QueueLogic.norm(n.artist)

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
        val n = predict() ?: return
        val key = keyOf(n)
        if (key == prefetched || covers.get(key) != null) return
        prefetched = key
        val ctx = TidalRemote.appContext ?: return
        scope.launch {
            suspend fun load(url: String): Bitmap? = runCatching {
                val req = coil.request.ImageRequest.Builder(ctx).data(if (url.startsWith("/")) java.io.File(url) else url)
                    .size(600).allowHardware(false).build()
                (coil.Coil.imageLoader(ctx).execute(req).drawable as? android.graphics.drawable.BitmapDrawable)?.bitmap
            }.getOrNull()
            var bmp = n.cover?.let { load(it) }
            // Tidal ne donne pas toujours la pochette des sons à venir : on la cherche dans son catalogue
            if (bmp == null) {
                val url = runCatching {
                    TidalApi.search("${n.title} ${n.artist}").let { res ->
                        (res.firstOrNull { QueueLogic.isRightSong(it.title, it.artistLine, n.title, n.artist) } ?: res.firstOrNull())?.coverUrl
                    }
                }.getOrNull()
                if (url != null) bmp = load(url)
            }
            bmp?.let { covers.put(key, it) }
        }
    }

    /** Le vrai son vient d'arriver : l'aperçu était-il le bon ? (pour le rapport) */
    fun verify(realTitle: String) {
        val p = _preview.value ?: return
        if (QueueLogic.norm(p.track.title) == QueueLogic.norm(realTitle) || TidalRemote.matches(realTitle, p.track.title)) hit++ else miss++
    }

    /** Appui sur « suivant » : on montre tout de suite le prochain son. */
    fun show() {
        if (!Features.flags.value.instantNext) return
        val s = TidalRemote.state.value
        val cur = s.track ?: return
        val n = predict(s) ?: run { noGuess++; return }
        val art = covers.get(keyOf(n))
        if (art == null) noCover++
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
