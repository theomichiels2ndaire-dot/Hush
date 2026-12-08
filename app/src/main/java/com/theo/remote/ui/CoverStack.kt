package com.theo.remote.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import com.theo.remote.History
import com.theo.remote.LocalMusic
import com.theo.remote.Player
import com.theo.remote.QueueLogic

/**
 * Pochettes en pile : l'image du son d'après (et celle d'avant), pour la carte qui dépasse
 * derrière la pochette du lecteur. Même ordre que la file d'attente : À suivre, puis la file de Hush,
 * puis la suite de ta playlist, puis la file de Spotify.
 */
@Composable
internal fun rememberStackModels(s: Player.State): Pair<Any?, Any?> {
    val upNext by Player.upNext.collectAsState()
    val ctxQueue by Player.context.collectAsState()
    val mixUp by com.theo.remote.MixQueue.upcoming.collectAsState()
    val nowPl by NowPlaylist.id.collectAsState()
    val heard by History.entries.collectAsState()
    val cur = s.track
    // calculé hors de l'écran (l'historique et la playlist peuvent être longs) : rien ne saccade pendant l'animation
    val r by androidx.compose.runtime.produceState<Pair<Any?, Any?>>(null to null, upNext, ctxQueue, mixUp, nowPl, heard, s.queue, s.activeQueueId, cur?.title, cur?.artist) {
        value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) { compute(upNext, ctxQueue, mixUp, nowPl, heard, s, cur) }
    }
    return r
}

private fun compute(
    upNext: List<com.theo.remote.MusicApi.Result>, ctxQueue: List<Player.Ctx>, mixUp: List<LocalMusic.Entry>,
    nowPl: String?, heard: List<History.Entry>, s: Player.State, cur: Player.Track?,
): Pair<Any?, Any?> {
    run {
        val coverOf = HashMap<String, String>()
        heard.forEach { e -> e.coverUrl?.let { coverOf[QueueLogic.norm(e.title)] = it } }
        nowPl?.let { PlaylistFull.inMemory(it) }?.forEach { r ->
            r.coverUrl?.let { c -> coverOf[QueueLogic.norm(r.title)] = c; coverOf[QueueLogic.norm(r.fullTitle)] = c }
        }
        val activeIdx = s.queue.indexOfFirst { it.id == s.activeQueueId }
        val next: Any? = upNext.firstOrNull()?.coverUrl
            ?: when (val e = mixUp.firstOrNull()) {
                is LocalMusic.Entry.T -> e.r.coverUrl
                is LocalMusic.Entry.L -> null
                null -> ctxQueue.firstOrNull()?.let { coverOf[QueueLogic.norm(it.title)] }
                    ?: s.queue.getOrNull(activeIdx + 1)?.let { it.icon ?: coverOf[QueueLogic.norm(it.title)] }
            }
        val curKey = cur?.let { History.keyOf(it.title, it.artist) }
        val prevE = heard.firstOrNull { it.key != curKey }
        val prev: Any? = prevE?.coverUrl ?: prevE?.artPath
        return next to prev
    }
}
