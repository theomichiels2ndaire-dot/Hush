package com.theo.remote

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * « Rester dans la playlist » : quand tu écoutes une playlist ou un album, Spotify glisse parfois des sons
 * qui n'en font pas partie (aléatoire intelligent, sons « recommandés »). On les repère et on les passe.
 * Les sons que tu as ajoutés à la file par Hush sont gardés ; si tu reviens sur un son passé, il est gardé aussi.
 */
object PlaylistGuard {
    private val io = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val allowed = HashSet<String>()
    private val kept = HashSet<String>()
    private var lastSkipped: String? = null
    private var smartWarned = false
    /** contenu des playlists/albums (ids), gardé 10 min */
    private val cache = HashMap<String, Pair<Long, Set<String>>>()

    @Synchronized fun allow(trackId: String) { allowed += trackId }

    fun onTrack(key: String) {
        io.launch {
            // Spotify met un instant à donner le nouveau son
            delay(1800)
            val now = SpotifyApi.now() ?: return@launch
            val id = now.trackId ?: return@launch
            // on retient le lien exact du son (pour que « précédent » revienne pile dessus)
            withContext(Dispatchers.Main) { Player.spotifyIds[key] = id }
            if (!Features.flags.value.stayInPlaylist) return@launch
            val ctx = now.contextUri ?: return@launch
            // l'aléatoire intelligent de Spotify ajoute des sons : on repasse en aléatoire normal
            if (now.smartShuffle) {
                runCatching { SpotifyApi.shuffle(true) }
                if (!smartWarned) {
                    smartWarned = true
                    withContext(Dispatchers.Main) { Player.showToast("Aléatoire intelligent de Spotify coupé : il ajoutait des sons hors playlist") }
                }
            }
            synchronized(this@PlaylistGuard) {
                if (id in allowed || id in kept) return@launch
                // tu es revenu sur le son qu'on venait de passer : tu veux le garder
                if (id == lastSkipped) { kept += id; lastSkipped = null; return@launch }
            }
            val ids = contentOf(ctx) ?: return@launch
            if (ids.isEmpty() || id in ids) return@launch
            // toujours le même son ?
            if (SpotifyApi.now()?.trackId != id) return@launch
            synchronized(this@PlaylistGuard) { lastSkipped = id }
            withContext(Dispatchers.Main) {
                Player.next()
                Player.showToast("Son hors playlist passé · reviens en arrière pour le garder")
            }
            Diag.add(Diag.Kind.GuardSkip, key.substringBefore('|'))
        }
    }

    private suspend fun contentOf(ctx: String): Set<String>? {
        val parts = ctx.split(":")
        val type = parts.getOrNull(1) ?: return null
        val cid = parts.lastOrNull() ?: return null
        if (type != "playlist" && type != "album") return null
        val t = System.currentTimeMillis()
        cache[ctx]?.let { (at, ids) -> if (t - at < 10 * 60_000) return ids }
        val ids = runCatching {
            if (type == "playlist") SpotifyApi.playlistTrackIds(cid)
            else SpotifyApi.albumTrackIds(cid)
        }.getOrNull() ?: return null
        cache[ctx] = t to ids
        return ids
    }
}
