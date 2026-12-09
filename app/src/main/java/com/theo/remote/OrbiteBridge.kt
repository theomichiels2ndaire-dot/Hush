package com.theo.remote

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import java.io.File

/**
 * Hush + Orbite (4.0).
 *
 * Hush → Orbite : à chaque changement (son, lecture/pause, position), Hush envoie
 *   l'intent  com.theo.hush.NOW_PLAYING  au paquet com.theo.orbite, avec :
 *   title, artist, album (String), playing (Boolean), positionMs, durationMs, at (Long, horloge elapsedRealtime),
 *   art (String : chemin d'une image PNG de la pochette, lisible via le FileProvider de Hush : artUri).
 *
 * Orbite → Hush : Orbite envoie  com.theo.hush.COMMAND  (à com.theo.remote) avec  cmd = play | pause | toggle | next | prev | like.
 *   Hush applique ses propres garde-fous : plusieurs « next » en rafale sont ignorés comme avant.
 */
object OrbiteBridge {
    const val ORBITE = "com.theo.orbite"
    const val ACTION_NOW = "com.theo.hush.NOW_PLAYING"
    const val ACTION_CMD = "com.theo.hush.COMMAND"

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var started = false
    private var lastNextAt = 0L

    @OptIn(FlowPreview::class)
    fun start(context: Context) {
        if (started) return
        started = true
        val ctx = context.applicationContext
        scope.launch {
            Player.state
                .map { s -> Triple(s.track?.let { it.title + "|" + it.artist + "|" + System.identityHashCode(it.art) }, s.isPlaying, s.positionMs / 5000) }
                .distinctUntilChanged()
                .debounce(250)
                .collect { if (Features.flags.value.orbiteBridge) send(ctx) }
        }
        // paroles : la ligne en cours part vers Orbite à chaque changement (et toutes les 8 s)
        scope.launch {
            var lyricsFor: String? = null
            var lines: List<Lyrics.Line>? = null
            var lastSent: String? = null
            var lastSentAt = 0L
            var hasOrbite = false
            var checkedAt = 0L
            while (true) {
                val f = Features.flags.value
                val s = Player.state.value
                val t = s.track
                val now = android.os.SystemClock.elapsedRealtime()
                if (now - checkedAt > 30_000) { hasOrbite = installed(ctx); checkedAt = now }
                if (!(f.orbiteBridge && f.orbiteLyrics && hasOrbite && t != null)) { kotlinx.coroutines.delay(2000); continue }
                val key = t.title + "|" + t.artist
                if (key != lyricsFor) {
                    lyricsFor = key
                    lines = null
                    lastSent = null
                    sendLyric(ctx, t.title, "", synced = false)
                    lines = runCatching { Lyrics.fetch(t.title, t.artist, t.album, t.durationMs).synced }.getOrNull()?.ifEmpty { null }
                }
                val ls = lines
                if (ls != null && s.isPlaying) {
                    val pos = s.livePosition() + LyricOffsets.get(s.track?.title, s.track?.artist)
                    val idx = ls.indexOfLast { it.timeMs <= pos + 150 }
                    val line = if (idx >= 0) ls[idx].text.trim() else ""
                    if (line != lastSent || now - lastSentAt > 8000) {
                        fun at(k: Int) = ls.getOrNull(k)?.text?.trim().orEmpty()
                        sendLyric(ctx, t.title, line, prev = at(idx - 1), next = at(idx + 1), next2 = at(idx + 2), synced = true)
                        lastSent = line
                        lastSentAt = now
                    }
                }
                kotlinx.coroutines.delay(if (s.isPlaying) 250 else 1000)
            }
        }
    }

    /** Envoie la ligne de paroles en cours à Orbite (vide = rien à montrer). */
    private fun sendLyric(ctx: Context, title: String, line: String, prev: String = "", next: String = "", next2: String = "", synced: Boolean = line.isNotEmpty()) {
        runCatching {
            ctx.sendBroadcast(
                Intent("com.theo.hush.LYRIC").setPackage(ORBITE)
                    .putExtra("title", title).putExtra("line", line)
                    .putExtra("prev", prev).putExtra("next", next).putExtra("next2", next2)
                    .putExtra("synced", synced),
            )
        }
    }

    private fun installed(ctx: Context) = runCatching { ctx.packageManager.getPackageInfo(ORBITE, 0); true }.getOrDefault(false)

    private var lastArtKey = 0

    fun send(ctx: Context) {
        if (!installed(ctx)) return
        val s = Player.state.value
        val t = s.track
        val i = Intent(ACTION_NOW).setPackage(ORBITE)
            .putExtra("title", t?.title)
            .putExtra("artist", t?.artist)
            .putExtra("album", t?.album)
            .putExtra("playing", s.isPlaying)
            .putExtra("positionMs", s.livePosition())
            .putExtra("durationMs", t?.durationMs ?: 0L)
            .putExtra("at", android.os.SystemClock.elapsedRealtime())
        // la pochette : une petite image partagée (Orbite la lit par son adresse)
        t?.art?.let { bmp ->
            runCatching {
                val f = File(File(ctx.cacheDir, "share").apply { mkdirs() }, "orbite_cover.png")
                val key = System.identityHashCode(bmp)
                if (key != lastArtKey || !f.exists()) {
                    val small = android.graphics.Bitmap.createScaledBitmap(bmp, 256, 256, true)
                    f.outputStream().use { small.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
                    lastArtKey = key
                }
                val uri = androidx.core.content.FileProvider.getUriForFile(ctx, ctx.packageName + ".share", f)
                ctx.grantUriPermission(ORBITE, uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
                i.putExtra("artUri", uri.toString())
            }
        }
        runCatching { ctx.sendBroadcast(i) }
    }

    /** Une commande venue d'Orbite. */
    fun command(ctx: Context, cmd: String?) {
        if (!Features.flags.value.orbiteBridge) return
        val s = Player.state.value
        when (cmd) {
            "toggle" -> Player.playPause()
            "play" -> if (!s.isPlaying) Player.playPause()
            "pause" -> if (s.isPlaying) Player.playPause()
            "next" -> {
                // un seul « suivant » toutes les 1,5 s : plus de sauts en rafale
                val now = System.currentTimeMillis()
                if (now - lastNextAt < 1500) { Diag.add(Diag.Kind.GhostSkip, "Orbite : suivant en double ignoré"); return }
                lastNextAt = now
                Player.next("orbite")
            }
            "prev" -> Player.previous()
            "like" -> s.track?.let { com.theo.remote.ui.toggleHeart(s, it) }
        }
        send(ctx)
    }
}

/** Reçoit les commandes d'Orbite. */
class OrbiteCommandReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != OrbiteBridge.ACTION_CMD) return
        val cmd = intent.getStringExtra("cmd")
        kotlinx.coroutines.MainScope().launch {
            History.init(context); Player.start(context)
            OrbiteBridge.command(context, cmd)
        }
    }
}
