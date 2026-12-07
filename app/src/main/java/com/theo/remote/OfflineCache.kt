package com.theo.remote

import android.content.Context
import android.net.ConnectivityManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Hors ligne : en Wi-Fi, Hush garde à l'avance les paroles et les pochettes
 * de tes playlists de voiture, de tes playlists épinglées et de tes derniers titres likés.
 * Une fois toutes les 12 h au plus, tranquillement (un son toutes les 0,4 s).
 */
object OfflineCache {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    @Volatile private var running = false

    fun maybeRun(context: Context) {
        val ctx = context.applicationContext
        if (running || !Features.flags.value.offlineCache || !SpotifyAuth.loggedIn.value) return
        val cm = ctx.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        if (cm.activeNetwork == null || cm.isActiveNetworkMetered) return
        val p = ctx.getSharedPreferences("hush_offline", Context.MODE_PRIVATE)
        if (System.currentTimeMillis() - p.getLong("last", 0) < 12 * 3600_000L) return
        running = true
        scope.launch {
            try {
                delay(8000) // on laisse l'appli démarrer d'abord
                if (com.theo.remote.ui.PlaylistStore.list.value == null) runCatching { com.theo.remote.ui.PlaylistStore.load() }
                val all = com.theo.remote.ui.PlaylistStore.list.value.orEmpty()
                val carNames = AutoResume.devices.value.filter { it.car }.mapNotNull { it.playlist }.map { QueueLogic.norm(it) }
                val ids = (all.filter { QueueLogic.norm(it.name) in carNames }.map { it.id } + PlaylistPins.ids.value).distinct()
                val tracks = ArrayList<MusicApi.Result>()
                for (id in ids.take(8)) runCatching { tracks += MusicApi.playlistPage(id).tracks }
                runCatching { tracks += MusicApi.favoritesPage().tracks }
                val loader = coil.Coil.imageLoader(ctx)
                for (t in tracks.distinctBy { it.id }.take(400)) {
                    if (cm.isActiveNetworkMetered) break // on est passé en 4G : on arrête
                    t.coverUrl?.let { loader.enqueue(coil.request.ImageRequest.Builder(ctx).data(it).build()) }
                    runCatching { Lyrics.fetch(t.title, t.artists.joinToString(", "), t.album.orEmpty(), t.durationMs) }
                    delay(400)
                }
                p.edit().putLong("last", System.currentTimeMillis()).apply()
            } finally {
                running = false
            }
        }
    }
}
