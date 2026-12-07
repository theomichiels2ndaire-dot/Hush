package com.theo.remote

import com.theo.remote.TidalRemote.Back
import com.theo.remote.TidalRemote.Ctx
import com.theo.remote.TidalRemote.Launch
import com.theo.remote.TidalRemote.LaunchStatus
import com.theo.remote.TidalRemote.Peek
import com.theo.remote.TidalRemote.QueueEntry
import com.theo.remote.TidalRemote.State
import com.theo.remote.TidalRemote.Track
import com.theo.remote.TidalRemote.Undo
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSession
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import androidx.core.app.NotificationManagerCompat
import android.support.v4.media.session.MediaControllerCompat
import android.support.v4.media.session.MediaSessionCompat
import android.support.v4.media.session.PlaybackStateCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

// Lancer des sons, des playlists, des artistes et des albums dans Tidal (et vérifier que c'est le bon).
// (fait partie de TidalRemote : fonctions séparées pour que chaque partie reste lisible et testable)

/** Comme playSequence, mais sans filtre : la liste est jouée telle quelle (trajet). */
fun TidalRemote.playExact(list: List<Pair<String, String>>) {
    if (Svc.spotify) return spPlayList(list)
    val first = list.firstOrNull() ?: return
    playTitle(first.first, first.second)
    _context.value = list.drop(1).take(80).map { Ctx(it.first, it.second) }
}

fun TidalRemote.play(result: TidalApi.Result) {
    if (Svc.spotify) { if (Svc.isSpotifyId(result.id)) spPlayTrack(result.id, result.title) else spPlayTitle(result.title, result.artistLine); return }
    clearContext()
    launch(result.id, result.fullTitle, result.playQuery, result.artists.firstOrNull().orEmpty())
}

/** Relancer un titre de l'historique (titre + artiste tels que Tidal les affiche). */
fun TidalRemote.playTitle(title: String, artist: String) {
    if (Svc.spotify) return spPlayTitle(title, artist)
    clearContext()
    launch("$title|$artist", title, listOf(title, artist).filter { it.isNotBlank() }.joinToString(" "))
}

/**
 * Lance une playlist. Avec son identifiant : par son lien exact (TA playlist, pas une autre qui porte le même nom) ;
 * si Tidal ignore le lien, ou sans identifiant : recherche par nom.
 */
fun TidalRemote.playPlaylist(name: String, id: String? = null, woke: Boolean = false) {
    if (Svc.spotify) return spPlayPlaylist(name, id)
    clearContext()
    startingPlaylist()
    val c = tidal() ?: run {
        // Tidal fermé (coupé par Android) : on le réveille et on relance une fois
        if (!woke) {
            appContext?.let { wakeInBackground(it) }
            showToast("Tidal se réveille…")
            whenTidalReady { ok -> if (ok) playPlaylist(name, id, woke = true) else showToast("Ouvre Tidal une fois, puis relance") }
        }
        return log("Pas de session Tidal active — réveil de Tidal")
    }
    val sent = SystemClock.elapsedRealtime()
    playlistSentAt = sent
    if (id != null && Features.flags.value.exactLaunch && playlistLinkMode != 0) {
        val beforeTrack = _state.value.track?.title
        val beforeQueue = c.queueTitle?.toString()
        val beforeIds = _state.value.queue.map { it.id }
        c.transportControls.playFromUri(Uri.parse("https://tidal.com/browse/playlist/$id"), Bundle())
        log("Playlist lancée (lien exact) : $name")
        Speed.start("lancement")
        // on vérifie que Tidal a VRAIMENT lancé la playlist, sinon recherche par nom
        val watch = object : Runnable {
            override fun run() {
                if (playlistSentAt != sent) return // une autre lecture a été lancée entre-temps
                val ctl = tidal() ?: return
                val st = _state.value
                val pbState = ctl.playbackState?.state
                val qTitle = ctl.queueTitle?.toString()
                val named = qTitle != null && QueueLogic.norm(qTitle) == QueueLogic.norm(name)
                val changed = named || st.track?.title != beforeTrack ||
                    (qTitle != beforeQueue && qTitle != null) || st.queue.map { it.id } != beforeIds
                val loading = pbState == PlaybackState.STATE_BUFFERING || pbState == PlaybackState.STATE_CONNECTING
                val waited = SystemClock.elapsedRealtime() - sent
                when {
                    changed -> {
                        playlistIgnored = 0
                        if (playlistLinkMode != 1) playlistLinkMode = 1
                        // chargée mais en pause : on lance la lecture
                        if (!loading && pbState != PlaybackState.STATE_PLAYING) ctl.transportControls.play()
                    }
                    loading && waited < 10_000 -> main.postDelayed(this, 200)
                    waited < 1200 -> main.postDelayed(this, 200)
                    else -> {
                        playlistIgnored++
                        if (playlistIgnored >= 2 && playlistLinkMode == -1) { playlistLinkMode = 0; log("Tidal ignore les liens de playlists : recherche par nom") }
                        log("Lien ignoré par Tidal → recherche par nom")
                        searchPlaylist(ctl, name)
                        unstickIfIgnored(name, id, sent, beforeTrack, beforeIds)
                    }
                }
            }
        }
        main.postDelayed(watch, 300)
    } else searchPlaylist(c, name)
    appContext?.getSharedPreferences("hush", Context.MODE_PRIVATE)?.edit()?.putString("lastPlaylistName", name)?.apply()
    reapplyShuffleSoon()
}

/**
 * Tidal n'a réagi ni au lien ni à la recherche (souvent : il est resté bloqué sur une erreur, par exemple
 * une playlist qui n'existe plus). On le débloque : arrêt, puis on renvoie la playlist une fois.
 * Si rien ne bouge encore, on le dit clairement au lieu de ne rien faire.
 */
internal fun TidalRemote.unstickIfIgnored(name: String, id: String?, sent: Long, beforeTrack: String?, beforeIds: List<Long>) {
    fun moved(): Boolean { val st = _state.value; return st.track?.title != beforeTrack || st.queue.map { it.id } != beforeIds }
    main.postDelayed({
        if (playlistSentAt != sent || moved()) return@postDelayed
        Diag.add(Diag.Kind.NotFound, "Playlist « $name » : Tidal n'a pas réagi, on le débloque")
        val ctl = tidal() ?: return@postDelayed
        runCatching { ctl.transportControls.stop() }
        main.postDelayed({
            if (playlistSentAt != sent) return@postDelayed
            val c2 = tidal() ?: return@postDelayed
            if (id != null) c2.transportControls.playFromUri(Uri.parse("https://tidal.com/browse/playlist/$id"), Bundle())
            else searchPlaylist(c2, name)
            main.postDelayed({
                if (playlistSentAt != sent || moved()) return@postDelayed
                Diag.add(Diag.Kind.NotFound, "Playlist « $name » : Tidal ne répond toujours pas")
                showToast("Tidal ne répond pas : ouvre l'appli Tidal une fois, puis relance")
            }, 3000)
        }, 600)
    }, 2500)
}

internal fun TidalRemote.searchPlaylist(c: MediaController, name: String) {
    val extras = Bundle().apply {
        putString(android.provider.MediaStore.EXTRA_MEDIA_FOCUS, "vnd.android.cursor.item/playlist")
        putString("android.intent.extra.playlist", name)
    }
    c.transportControls.playFromSearch(name, extras)
    log("Playlist lancée : $name")
}

/**
 * Lance une playlist dans Tidal puis saute directement au son touché :
 * la suite reste exactement l'ordre de la playlist. Si Tidal ne montre pas ce son dans sa file
 * (playlist très longue), [fallback] prend le relais.
 */
fun TidalRemote.playPlaylistFrom(name: String, fullTitle: String, title: String, occurrence: Int, id: String? = null, keepShuffle: Boolean = false, trackId: String? = null, fallback: () -> Unit) {
    // Spotify : la playlist démarre directement au son touché (sans passer par le premier)
    if (Svc.spotify && trackId != null && Svc.isSpotifyId(trackId)) {
        if (id == null) spPlayLiked(false, trackId) else spPlayPlaylist(name, id, trackId, shuffle = if (keepShuffle) null else false)
        return
    }
    if (Svc.spotify) return fallback()
    val before = _state.value.queue.map { it.id to it.title }
    if (!keepShuffle) setShuffle(false)
    // Tidal démarre la playlist par son premier son avant qu'on saute au son touché :
    // on coupe le son pendant ce passage pour ne jamais entendre ce premier son
    muteHandoff()
    main.postDelayed({ if (hushMuted) unmuteHandoff() }, 6500) // filet de sécurité
    playPlaylist(name, id)
    val started = SystemClock.elapsedRealtime()
    // remet le son dès que le bon son est là
    fun unmuteWhenOn(t0: Long = SystemClock.elapsedRealtime()) {
        val wait = object : Runnable {
            override fun run() {
                val cur = _state.value.track?.title
                if (cur != null && (matches(cur, fullTitle) || matches(cur, title))) { main.postDelayed({ unmuteHandoff() }, 120); return }
                if (SystemClock.elapsedRealtime() - t0 > 3500) { unmuteHandoff(); return }
                main.postDelayed(this, 100)
            }
        }
        main.post(wait)
    }
    val check = object : Runnable {
        override fun run() {
            val st = _state.value
            val q = st.queue
            val waited = SystemClock.elapsedRealtime() - started
            val fresh = q.isNotEmpty() && (q.map { it.id to it.title } != before || waited > 1200)
            if (fresh) {
                val hits = q.filter { matches(it.title, fullTitle) || matches(it.title, title) }
                val hit = hits.getOrNull(occurrence) ?: hits.firstOrNull()
                if (hit != null) {
                    if (hit.id != st.activeQueueId) controls?.skipToQueueItem(hit.id)
                    unmuteWhenOn()
                    log("Playlist « $name » lancée à partir de « $title »")
                    return
                }
                if (waited > 2000) {
                    log("« $title » pas dans la file de Tidal (${q.size} sons visibles) : Hush enchaîne la playlist")
                    Diag.add(Diag.Kind.NotFound, "« $title » hors de la file de Tidal (${q.size} sons visibles)")
                    fallback(); return
                }
            }
            if (waited > 5000) { fallback(); return }
            main.postDelayed(this, 150)
        }
    }
    main.postDelayed(check, 150)
}

/** Playlist en aléatoire : on active l'aléatoire puis on la lance. */
fun TidalRemote.playPlaylistShuffled(name: String, id: String? = null) {
    if (Svc.spotify) return spPlayPlaylist(name, id, shuffle = true)
    setShuffle(true)
    main.postDelayed({ playPlaylist(name, id) }, 80)
}

/** Lance les sons d'un artiste (recherche « artiste » côté Tidal). */
fun TidalRemote.playArtist(name: String) {
    if (Svc.spotify) return spPlayArtist(name)
    clearContext()
    cancelLaunch(); playlistSentAt = 0L
    val c = tidal() ?: return log("Pas de session Tidal active — lance un son dans Tidal d'abord")
    val extras = Bundle().apply {
        putString(android.provider.MediaStore.EXTRA_MEDIA_FOCUS, "vnd.android.cursor.item/artist")
        putString(android.provider.MediaStore.EXTRA_MEDIA_ARTIST, name)
    }
    c.transportControls.playFromSearch(name, extras)
    log("Artiste lancé : $name")
    reapplyShuffleSoon()
}

/** Lance un album (recherche « album » côté Tidal). */
fun TidalRemote.playAlbum(title: String, artist: String, id: String? = null) {
    if (Svc.spotify) return spPlayAlbum(title, artist, id)
    clearContext()
    cancelLaunch(); playlistSentAt = 0L
    val c = tidal() ?: return log("Pas de session Tidal active — lance un son dans Tidal d'abord")
    // 5.0 : avec son identifiant, l'album exact par son lien (pas une autre édition trouvée par recherche)
    if (id != null && Features.flags.value.exactLaunch && albumLinkMode != 0) {
        val sent = SystemClock.elapsedRealtime()
        playlistSentAt = sent
        val beforeTrack = _state.value.track?.title
        val beforeIds = _state.value.queue.map { it.id }
        c.transportControls.playFromUri(Uri.parse("https://tidal.com/browse/album/$id"), Bundle())
        log("Album lancé (lien exact) : $title")
        Speed.start("lancement")
        val watch = object : Runnable {
            override fun run() {
                if (playlistSentAt != sent) return // autre chose a été lancé entre-temps
                val ctl = tidal() ?: return
                val st = _state.value
                val pb = ctl.playbackState?.state
                val changed = st.track?.title != beforeTrack || st.queue.map { it.id } != beforeIds
                val loading = pb == PlaybackState.STATE_BUFFERING || pb == PlaybackState.STATE_CONNECTING
                val waited = SystemClock.elapsedRealtime() - sent
                when {
                    changed -> {
                        albumIgnored = 0
                        if (albumLinkMode != 1) albumLinkMode = 1
                        if (!loading && pb != PlaybackState.STATE_PLAYING) ctl.transportControls.play()
                    }
                    loading && waited < 10_000 -> main.postDelayed(this, 200)
                    waited < 1200 -> main.postDelayed(this, 200)
                    else -> {
                        albumIgnored++
                        if (albumIgnored >= 2 && albumLinkMode == -1) { albumLinkMode = 0; log("Tidal ignore les liens d'albums : recherche par nom") }
                        log("Lien d'album ignoré par Tidal → recherche par nom")
                        searchAlbum(ctl, title, artist)
                        reapplyShuffleSoon()
                    }
                }
            }
        }
        main.postDelayed(watch, 300)
    } else searchAlbum(c, title, artist)
    reapplyShuffleSoon()
}

private var albumIgnored = 0

/** -1 pas encore su, 1 Tidal accepte les liens d'albums, 0 il les ignore. */
internal var TidalRemote.albumLinkMode: Int
    get() = appContext?.getSharedPreferences("hush", Context.MODE_PRIVATE)?.getInt("alLink", -1) ?: -1
    set(v) { appContext?.getSharedPreferences("hush", Context.MODE_PRIVATE)?.edit()?.putInt("alLink", v)?.apply() }

internal fun TidalRemote.searchAlbum(c: MediaController, title: String, artist: String) {
    val extras = Bundle().apply {
        putString(android.provider.MediaStore.EXTRA_MEDIA_FOCUS, "vnd.android.cursor.item/album")
        putString(android.provider.MediaStore.EXTRA_MEDIA_ALBUM, title)
        if (artist.isNotBlank()) putString(android.provider.MediaStore.EXTRA_MEDIA_ARTIST, artist)
    }
    c.transportControls.playFromSearch(listOf(title, artist).filter { it.isNotBlank() }.joinToString(" "), extras)
    log("Album lancé : $title")
}

fun TidalRemote.skipToQueueItem(id: Long) {
    clearContext()
    cancelLaunch()
    controls?.skipToQueueItem(id)
}

/** Tidal se réveille : on relance dès qu'il est prêt (au lieu d'attendre 2,5 s à chaque fois), 4 s au plus. */
internal fun TidalRemote.whenTidalReady(then: (Boolean) -> Unit) {
    val t0 = SystemClock.elapsedRealtime()
    val poll = object : Runnable {
        override fun run() {
            if (tidalCtl != null) { then(true); return }
            if (SystemClock.elapsedRealtime() - t0 > 4000) { then(false); return }
            main.postDelayed(this, 150)
        }
    }
    main.postDelayed(poll, 150)
}

internal fun TidalRemote.launch(id: String, expected: String, query: String, artist: String = "") {
    if (Svc.spotify) { if (Svc.isSpotifyId(id)) spPlayTrack(id, expected) else spPlayTitle(expected, artist.ifBlank { query.removePrefix(expected).trim() }); return }
    Speed.start("lancement")
    val c = tidal() ?: run {
        // Tidal fermé entre deux sons : on le réveille et on réessaie une fois
        appContext?.let { wakeInBackground(it) }
        whenTidalReady { ok -> if (ok) launch(id, expected, query, artist) }
        return log("Tidal se réveille…")
    }
    playlistSentAt = 0L
    // avec l'identifiant Tidal du son : on le lance par son lien exact (pas de recherche qui tombe sur un autre son)
    // lien exact seulement quand on sait que Tidal le suit (sinon on perdait 2 s à attendre) : la recherche part tout de suite
    // 4.0 : pas encore testé (-1) → on essaie le lien : s'il marche, Tidal n'a plus besoin de chercher (plus rapide) ;
    // s'il est ignoré deux fois, on repasse pour de bon à la recherche
    val exact = id.isNotEmpty() && id.all { it.isDigit() } && Features.flags.value.exactLaunch && trackLinkMode != 0
    val launch = Launch(trackId = id, expected = expected, status = LaunchStatus.Pending, query = query, artist = artist,
        tries = if (exact) 1 else 0, viaLink = exact)
    _state.update { it.copy(launch = launch) }
    if (exact) {
        c.transportControls.playFromUri(Uri.parse("https://tidal.com/browse/track/$id"), Bundle())
        log("Lancé (lien exact) : $expected")
        // Tidal n'a pas bougé : il ignore les liens de sons → recherche classique
        main.postDelayed({
            val l = _state.value.launch
            if (l != null && l.sentAt == launch.sentAt && l.status == LaunchStatus.Pending) {
                val cur = _state.value.track?.title
                if (cur != null && matches(cur, expected)) return@postDelayed
                linkIgnored++
                if (linkIgnored >= 2 && trackLinkMode == -1) { trackLinkMode = 0; log("Tidal ignore les liens de sons : recherche classique") }
                val again = l.copy(tries = 0, viaLink = false, sentAt = SystemClock.elapsedRealtime())
                _state.update { it.copy(launch = again) }
                tidal()?.transportControls?.playFromSearch(query, Bundle())
            }
        }, 2200)
    } else {
        // version précise (« Challenge Version », « Remix », « Sped Up »…) : la recherche simple de Tidal
        // tombe sur l'original ; on demande tout de suite le titre exact entre guillemets
        if (QueueLogic.hasVersion(expected)) c.transportControls.playFromSearch(preciseQuery(expected, artist, query), preciseExtras(expected))
        else c.transportControls.playFromSearch(query, Bundle())
        log("Lancé : $expected")
    }
    reapplyShuffleSoon()

    // Si le titre en cours était déjà celui-là, ou si rien ne bouge, on le dit au bout de 6 s
    main.postDelayed({
        val l = _state.value.launch
        if (l != null && l.sentAt == launch.sentAt && l.status == LaunchStatus.Pending) {
            val current = _state.value.track?.title
            val status = if (current != null && matches(current, launch.expected)) LaunchStatus.Ok else LaunchStatus.NoChange
            _state.update { it.copy(launch = l.copy(status = status, actual = current)) }
            if (status == LaunchStatus.NoChange) Diag.add(Diag.Kind.NotFound, launch.expected)
        }
    }, 6000)
}

/** Nouvel essai pour lancer la bonne version : d'abord le lien exact du son, puis une recherche plus précise. */
internal fun TidalRemote.retryLaunch(prev: Launch) {
    val c = tidal() ?: return
    // entre-temps tu as lancé autre chose (une playlist…) : on ne relance pas l'ancien son par-dessus
    val now = _state.value.launch
    if (now == null || now.sentAt != prev.sentAt) return
    // Tidal ignore les liens de sons sur ce téléphone : on saute cet essai (4,5 s de gagnées)
    val step = if (prev.tries == 0 && trackLinkMode == 0) 2 else prev.tries + 1
    val l = prev.copy(status = LaunchStatus.Pending, tries = step, sentAt = SystemClock.elapsedRealtime(), actual = null)
    _state.update { it.copy(launch = l) }
    if (l.tries == 1) {
        c.transportControls.playFromUri(Uri.parse("https://tidal.com/browse/track/${l.trackId}"), Bundle())
    } else {
        c.transportControls.playFromSearch(preciseQuery(l.expected, l.artist, l.query), preciseExtras(l.expected))
    }
    // rien n'a bougé : essai suivant, ou on s'arrête là
    main.postDelayed({
        val cur = _state.value.launch
        if (cur != null && cur.sentAt == l.sentAt && cur.status == LaunchStatus.Pending) {
            // le lien exact n'a rien donné : après deux fois, on n'essaie plus les liens
            if (l.tries == 1) { linkIgnored++; if (linkIgnored >= 2 && trackLinkMode == -1) trackLinkMode = 0 }
            if (l.tries < 2) retryLaunch(l)
            else _state.update { it.copy(launch = cur.copy(status = LaunchStatus.OtherVersion, actual = _state.value.track?.title)) }
        }
    }, 4500)
}

/** Relancer à la main la bonne version (bouton du mini-lecteur). */
fun TidalRemote.retryVersion() {
    val l = _state.value.launch ?: return
    if (!l.trackId.all { it.isDigit() }) return
    retryLaunch(l.copy(tries = 0))
}

fun TidalRemote.testPlayFromSearch(query: String) {
    val c = controller ?: return log("Pas de session Tidal active")
    if (query.isBlank()) return log("Tape un titre + artiste d'abord")
    c.transportControls.playFromSearch(query, Bundle())
    log("Recherche envoyée : « $query » → regarde si le titre change")
}

fun TidalRemote.testPlayFromUri(link: String) {
    val c = controller ?: return log("Pas de session Tidal active")
    if (link.isBlank()) return log("Colle un lien Tidal d'abord")
    c.transportControls.playFromUri(Uri.parse(link.trim()), Bundle())
    log("Lien envoyé : $link → regarde si le titre change")
}

/** Recherche précise : le titre exact entre guillemets, puis le reste (artiste). */
internal fun preciseQuery(expected: String, artist: String, query: String): String =
    QueueLogic.preciseQuery(expected, artist, query)

internal fun preciseExtras(expected: String) = Bundle().apply {
    putString(android.provider.MediaStore.EXTRA_MEDIA_FOCUS, "vnd.android.cursor.item/audio")
    putString(android.provider.MediaStore.EXTRA_MEDIA_TITLE, expected)
}
