package com.theo.remote.ui

import android.content.Context
import com.theo.remote.LocalMusic
import com.theo.remote.MixQueue
import com.theo.remote.SmartShuffle
import com.theo.remote.MusicApi
import com.theo.remote.Player
import com.theo.remote.markShuffle
import com.theo.remote.playPlaylist
import com.theo.remote.spPlayLiked
import com.theo.remote.playPlaylistShuffled
import com.theo.remote.setShuffle

/**
 * Lancer une playlist entière sans passer par l'écran (Android Auto, raccourcis…) :
 * Hush l'enchaîne lui-même, dans l'ordre ou avec son aléatoire.
 */
object PlaylistPlay {
    suspend fun start(context: Context, id: String?, name: String, shuffle: Boolean, favorites: Boolean = false) {
        val ctx = context.applicationContext
        // playlist Spotify simple : c'est Spotify qui la lit (et son aléatoire) → « suivant » aussi rapide que dans Spotify
        val f = com.theo.remote.Features.flags.value
        if (!favorites && id != null && !f.hushChain && !(shuffle && f.smartShuffle)) {
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                NowPlaylist.set(id)
                if (shuffle) Player.playPlaylistShuffled(name, id) else { Player.setShuffle(false); Player.playPlaylist(name, id) }
            }
            return
        }
        if (favorites) {
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) { Player.spPlayLiked(shuffle) }
            return
        }
        val key = PlaylistFull.key(id ?: "", favorites)
        val all = PlaylistFull.known(ctx, key)
            ?: PlaylistFull.fetch(ctx, key) { n -> if (favorites) MusicApi.favoritesPage(n) else MusicApi.playlistPage(id ?: "", n) }
        if (all.isNullOrEmpty()) {
            // rien chargé (pas de réseau…) : on laisse Spotify la lancer par son nom
            if (!favorites) { Player.setShuffle(shuffle); Player.playPlaylist(name, id) }
            return
        }
        val entries: List<LocalMusic.Entry> = all.distinctBy { it.id }.map { LocalMusic.Entry.T(it) }
        Player.setShuffle(false)
        NowPlaylist.set(if (favorites) null else id)
        val list = if (shuffle) SmartShuffle.order(entries, { (it as LocalMusic.Entry.T).r.title }, { (it as LocalMusic.Entry.T).r.artistLine }) else entries
        MixQueue.play(ctx, list, 0, original = entries)
        if (shuffle) Player.markShuffle(true)
    }
}
