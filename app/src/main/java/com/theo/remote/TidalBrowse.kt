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
        if (failedThisVersion()) { status = "pas possible avec ce Tidal (déjà essayé) : Hush enchaîne"; return fallback() }
        findTracks(b) { folderId, items ->
            val playable = items?.filter { it.isPlayable && it.mediaId != null }.orEmpty()
            if (folderId == null || playable.isEmpty()) {
                status = if (items == null) "Tidal ne montre pas tes titres favoris" else "dossier des titres vide"
                return@findTracks fallback()
            }
            if (startTitle != null && playable.none { TidalRemote.matches(title(it), startTitle) }) {
                status = "son touché pas dans la liste de Tidal"; return@findTracks fallback()
            }
            // ce qu'on essaie : le dossier entier (Tidal le lit comme une playlist), puis un éventuel « tout lire / aléatoire »
            val tries = listOf(folderId) + items!!.filter { it.isPlayable && ALL.containsMatchIn(title(it)) }.mapNotNull { it.mediaId }
            // tes favoris connus : ceux que montre Tidal + la liste complète déjà chargée par Hush
            val favs = (playable.map { title(it) } + com.theo.remote.ui.PlaylistFull.inMemory("").orEmpty().map { it.title })
                .map { QueueLogic.norm(it) }.toHashSet()
            TidalRemote.cancelLaunch()
            TidalRemote.clearContext()
            TidalRemote.setShuffle(shuffle && startTitle == null)
            Speed.start("lancement")
            TidalRemote.note("Ma musique : on demande à Tidal de la lire (${playable.size} titres, trouvés en ${SystemClock.elapsedRealtime() - t0} ms)")
            attempt(tries, 0, favs, startTitle, fallback)
        }
    }

    private val ALL = Regex("al[ée]atoire|shuffle|tout lire|play all|lire tout", RegexOption.IGNORE_CASE)

    /** Lance [tries][k] et vérifie que la file de Tidal est bien faite de tes favoris (sinon essai suivant, puis plan B). */
    private fun attempt(tries: List<String>, k: Int, favs: Set<String>, startTitle: String?, fallback: () -> Unit) {
        if (k >= tries.size) {
            markFailed()
            status = "Tidal ne lit qu'un son à la fois depuis son service : Hush enchaîne"
            TidalRemote.unmuteHandoff()
            return fallback()
        }
        val ctl = TidalRemote.controller ?: TidalRemote.browserController
        val beforeIds = TidalRemote.state.value.queue.map { it.id }
        // on coupe le son le temps de vérifier : jamais un mauvais son entendu
        TidalRemote.muteHandoff()
        runCatching { ctl?.transportControls?.playFromMediaId(tries[k], Bundle()) }
            .onFailure { return attempt(tries, k + 1, favs, startTitle, fallback) }
        val sent = SystemClock.elapsedRealtime()
        val check = object : Runnable {
            override fun run() {
                val st = TidalRemote.state.value
                val q = st.queue
                val waited = SystemClock.elapsedRealtime() - sent
                val fresh = q.isNotEmpty() && q.map { it.id } != beforeIds
                if (fresh && q.size >= 2) {
                    // on regarde les sons autour de celui en cours (la file peut être plus longue que ce qu'on connaît)
                    val ai = q.indexOfFirst { it.id == st.activeQueueId }.coerceAtLeast(0)
                    val win = q.drop(ai).take(15)
                    val mine = win.count { QueueLogic.norm(it.title) in favs }
                    if (win.size >= 2 && mine * 10 >= win.size * 6) {
                        // c'est bien Ma musique dans la file de Tidal : il enchaîne lui-même
                        if (startTitle != null) {
                            val hit = q.firstOrNull { TidalRemote.matches(it.title, startTitle) }
                            if (hit != null && hit.id != st.activeQueueId) TidalRemote.controls?.skipToQueueItem(hit.id)
                        }
                        unmuteWhenSettled(startTitle)
                        status = "OK : Tidal enchaîne Ma musique lui-même (${q.size} sons dans sa file)"
                        used++
                        return
                    }
                    if (waited > 1500) { TidalRemote.note("Ma musique : la file de Tidal n'est pas tes favoris (essai ${k + 1})"); return attempt(tries, k + 1, favs, startTitle, fallback) }
                }
                if (waited > 4000) return attempt(tries, k + 1, favs, startTitle, fallback)
                main.postDelayed(this, 150)
            }
        }
        main.postDelayed(check, 200)
    }

    private fun unmuteWhenSettled(startTitle: String?) {
        val t0 = SystemClock.elapsedRealtime()
        val r = object : Runnable {
            override fun run() {
                val cur = TidalRemote.state.value.track?.title
                if (startTitle == null || (cur != null && TidalRemote.matches(cur, startTitle)) || SystemClock.elapsedRealtime() - t0 > 3000) {
                    main.postDelayed({ TidalRemote.unmuteHandoff() }, 120); return
                }
                main.postDelayed(this, 100)
            }
        }
        main.post(r)
    }

    // si Tidal ne sait pas faire, on ne réessaie pas à chaque lancement (on retente à la prochaine version)
    private fun prefs() = TidalRemote.appContext?.getSharedPreferences("hush", android.content.Context.MODE_PRIVATE)
    private fun failedThisVersion() = prefs()?.getInt("favNativeFail", -1) == BuildConfig.VERSION_CODE
    private fun markFailed() { prefs()?.edit()?.putInt("favNativeFail", BuildConfig.VERSION_CODE)?.apply() }
}
