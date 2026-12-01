package com.theo.remote

import android.media.browse.MediaBrowser
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock

/**
 * « Ma musique » lue par Tidal lui-même : on passe par le service média de Tidal (celui
 * qu'utilise Android Auto, que Tidal ouvre à qui il veut). Si Tidal y montre tes titres favoris,
 * on lui demande de les jouer : c'est alors Tidal qui enchaîne, et « suivant » est instantané.
 * Si Tidal ne les montre pas (ou refuse), Hush enchaîne comme avant.
 */
object TidalBrowse {
    private val main = Handler(Looper.getMainLooper())
    /** Ce qu'on a vu la dernière fois (pour le rapport). */
    @Volatile var status: String = "pas encore essayé"
        private set
    @Volatile var tree: List<String> = emptyList()
        private set
    @Volatile var used = 0
        private set

    private val COLLECTION = Regex("collection|ma musique|my music|biblioth|library|favori|mes titres", RegexOption.IGNORE_CASE)
    private val TRACKS = Regex("^(titres|tracks|morceaux|chansons|songs)$|titres|tracks|morceaux", RegexOption.IGNORE_CASE)

    private fun browser(): MediaBrowser? = TidalRemote.browser?.takeIf { it.isConnected }

    /** Charge les enfants d'un dossier du service de Tidal (null si rien en [timeoutMs]). */
    private fun children(b: MediaBrowser, parent: String, timeoutMs: Long = 2500, done: (List<MediaBrowser.MediaItem>?) -> Unit) {
        var answered = false
        val cb = object : MediaBrowser.SubscriptionCallback() {
            override fun onChildrenLoaded(parentId: String, children: MutableList<MediaBrowser.MediaItem>) {
                if (answered) return
                answered = true
                runCatching { b.unsubscribe(parentId, this) }
                done(children)
            }
            override fun onError(parentId: String) {
                if (answered) return
                answered = true
                done(null)
            }
        }
        runCatching { b.subscribe(parent, cb) }.onFailure { answered = true; done(null); return }
        main.postDelayed({ if (!answered) { answered = true; runCatching { b.unsubscribe(parent) }; done(null) } }, timeoutMs)
    }

    private fun title(i: MediaBrowser.MediaItem) = i.description.title?.toString().orEmpty()

    /** Trouve le dossier de tes titres favoris dans le service de Tidal. */
    private fun findTracks(b: MediaBrowser, done: (String?, List<MediaBrowser.MediaItem>?) -> Unit) {
        val seen = ArrayList<String>()
        children(b, b.root) { top ->
            if (top == null) { tree = seen; return@children done(null, null) }
            top.forEach { seen += "· ${title(it)}${if (it.isBrowsable) " ›" else ""}" }
            tree = seen.toList()
            // parfois les titres sont directement à la racine
            top.firstOrNull { it.isBrowsable && TRACKS.containsMatchIn(title(it)) && COLLECTION.containsMatchIn(title(it)) }?.let { f ->
                return@children children(b, f.mediaId!!) { done(f.mediaId, it) }
            }
            val coll = top.firstOrNull { it.isBrowsable && COLLECTION.containsMatchIn(title(it)) }
                ?: return@children done(null, null)
            children(b, coll.mediaId!!) { sub ->
                sub?.forEach { seen += "   · ${title(it)}${if (it.isBrowsable) " ›" else ""}" }
                tree = seen.toList()
                val tr = sub?.firstOrNull { it.isBrowsable && TRACKS.containsMatchIn(title(it)) } ?: return@children done(null, null)
                children(b, tr.mediaId!!) { done(tr.mediaId, it) }
            }
        }
    }

    /**
     * Lance tes favoris dans Tidal (à partir de [startTitle] si donné, sinon le premier, ou au hasard si [shuffle]).
     * [fallback] si Tidal ne les montre pas ou ne lance pas le bon son.
     */
    fun playFavorites(shuffle: Boolean, startTitle: String?, fallback: () -> Unit) {
        val b = browser()
        if (b == null) {
            // pas encore branché au service de Tidal : on s'y branche et on attend 2 s au plus
            TidalRemote.appContext?.let { TidalRemote.wakeInBackground(it) }
            val w0 = SystemClock.elapsedRealtime()
            val wait = object : Runnable {
                override fun run() {
                    if (browser() != null) return playFavorites(shuffle, startTitle, fallback)
                    if (SystemClock.elapsedRealtime() - w0 > 2000) { status = "service de Tidal pas branché (refusé ?)"; return fallback() }
                    main.postDelayed(this, 100)
                }
            }
            main.postDelayed(wait, 100)
            return
        }
        val t0 = SystemClock.elapsedRealtime()
        findTracks(b) { _, items ->
            val playable = items?.filter { it.isPlayable && it.mediaId != null }.orEmpty()
            if (playable.isEmpty()) {
                status = if (items == null) "Tidal ne montre pas tes titres favoris" else "dossier des titres vide"
                return@findTracks fallback()
            }
            val pick = if (startTitle != null) {
                playable.firstOrNull { TidalRemote.matches(title(it), startTitle) }
                    ?: run { status = "son touché pas dans la liste de Tidal"; return@findTracks fallback() }
            } else if (shuffle) playable.random() else playable.first()
            val expected = title(pick)
            TidalRemote.cancelLaunch()
            TidalRemote.clearContext()
            TidalRemote.setShuffle(shuffle)
            Speed.start("lancement")
            val ctl = TidalRemote.controller ?: TidalRemote.browserController
            runCatching { ctl?.transportControls?.playFromMediaId(pick.mediaId, Bundle()) }
                .onFailure { status = "Tidal refuse de lancer le son"; return@findTracks fallback() }
            TidalRemote.note("Ma musique lancée par Tidal (${playable.size} titres, ${SystemClock.elapsedRealtime() - t0} ms pour les trouver)")
            // on vérifie que c'est bien le bon son qui part, sinon Hush reprend la main
            val sent = SystemClock.elapsedRealtime()
            val check = object : Runnable {
                override fun run() {
                    val cur = TidalRemote.state.value.track?.title
                    if (cur != null && TidalRemote.matches(cur, expected)) {
                        status = "OK : Tidal enchaîne lui-même (${playable.size} titres vus)"
                        used++
                        return
                    }
                    if (SystemClock.elapsedRealtime() - sent > 4000) { status = "Tidal n'a pas lancé le son demandé"; fallback(); return }
                    main.postDelayed(this, 150)
                }
            }
            main.postDelayed(check, 150)
        }
    }
}
