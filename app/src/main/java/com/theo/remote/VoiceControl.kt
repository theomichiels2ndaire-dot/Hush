package com.theo.remote

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioManager
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

/**
 * Commandes vocales (4.0). Un appui sur le micro (mode voiture, écran verrouillé) écoute une phrase ;
 * en mode voiture, l'option « Mains libres » écoute en continu et réagit quand la phrase contient « Hush ».
 * La reconnaissance est celle du téléphone (Google / Samsung), rien n'est envoyé à Hush.
 */
object VoiceControl {
    sealed class Status {
        data object Idle : Status()
        data object Listening : Status()
        data class Heard(val text: String, val label: String) : Status()
    }

    private val _status = MutableStateFlow<Status>(Status.Idle)
    val status: StateFlow<Status> = _status

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var rec: SpeechRecognizer? = null
    private var appCtx: Context? = null

    /** Écoute en continu (mains libres) : seules les phrases avec « Hush » comptent. */
    @Volatile private var handsFree = false

    fun canUse(ctx: Context) = ctx.checkSelfPermission(android.Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED &&
        SpeechRecognizer.isRecognitionAvailable(ctx)

    /** Une seule phrase. */
    fun listenOnce(ctx: Context) {
        handsFree = false
        start(ctx)
    }

    /** Mains libres : à lancer quand le mode voiture s'ouvre, à couper quand il se ferme. */
    fun setHandsFree(ctx: Context, on: Boolean) {
        handsFree = on
        if (on) start(ctx) else stop()
    }

    fun stop() {
        handsFree = false
        runCatching { rec?.cancel(); rec?.destroy() }
        rec = null
        _status.value = Status.Idle
    }

    private fun start(ctx: Context) {
        if (!Features.flags.value.voiceControl) return
        if (!canUse(ctx)) {
            TidalRemote.showToast("Autorise le micro pour Hush (Réglages du téléphone > Applis > Hush)")
            return
        }
        appCtx = ctx.applicationContext
        runCatching { rec?.destroy() }
        val r = SpeechRecognizer.createSpeechRecognizer(ctx.applicationContext)
        rec = r
        r.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) { _status.value = Status.Listening }
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() {}
            override fun onPartialResults(partialResults: Bundle?) {}
            override fun onEvent(eventType: Int, params: Bundle?) {}
            override fun onError(error: Int) {
                if (handsFree) again(800) else _status.value = Status.Idle
            }
            override fun onResults(results: Bundle?) {
                val text = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty()
                handle(text)
                if (handsFree) again(600)
            }
        })
        val i = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE, "fr-FR")
            .putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
        runCatching { r.startListening(i) }.onFailure { _status.value = Status.Idle }
    }

    private fun again(ms: Long) {
        val c = appCtx ?: return
        scope.launch { delay(ms); if (handsFree) start(c) }
    }

    private fun handle(text: String) {
        if (text.isBlank()) { if (!handsFree) _status.value = Status.Idle; return }
        // mains libres : on ne réagit qu'aux phrases adressées à Hush
        if (handsFree && !VoiceCommands.hasWake(text)) return
        val cmd = VoiceCommands.parse(text)
        val label = VoiceCommands.label(cmd)
        _status.value = Status.Heard(text, label)
        TidalRemote.note("Voix : « $text » → $label")
        if (cmd !is VoiceCommands.Cmd.Unknown) TidalRemote.showToast(label)
        run(cmd)
        scope.launch { delay(2500); if (_status.value is Status.Heard) _status.value = Status.Idle }
    }

    fun run(cmd: VoiceCommands.Cmd) {
        val ctx = appCtx
        val s = TidalRemote.state.value
        when (cmd) {
            VoiceCommands.Cmd.Next -> TidalRemote.next("voice")
            VoiceCommands.Cmd.Prev -> TidalRemote.previous()
            VoiceCommands.Cmd.Pause -> if (s.isPlaying) TidalRemote.playPause()
            VoiceCommands.Cmd.Resume -> if (!s.isPlaying) TidalRemote.playPause()
            VoiceCommands.Cmd.Like -> s.track?.let { com.theo.remote.ui.toggleHeart(s, it) }
            VoiceCommands.Cmd.Shuffle -> TidalRemote.toggleShuffle()
            VoiceCommands.Cmd.MoreLike -> DjHush.moreOfThis()
            VoiceCommands.Cmd.Never -> if (DjHush.state.value.on) DjHush.neverThis() else TidalRemote.next("voice")
            VoiceCommands.Cmd.Dj -> ctx?.let { DjHush.start(it) }
            VoiceCommands.Cmd.VolUp, VoiceCommands.Cmd.VolDown -> ctx?.let {
                val am = it.getSystemService(Context.AUDIO_SERVICE) as AudioManager
                val dir = if (cmd == VoiceCommands.Cmd.VolUp) AudioManager.ADJUST_RAISE else AudioManager.ADJUST_LOWER
                repeat(2) { am.adjustStreamVolume(AudioManager.STREAM_MUSIC, dir, AudioManager.FLAG_SHOW_UI) }
            }
            is VoiceCommands.Cmd.Playlist -> {
                val pls = com.theo.remote.ui.PlaylistStore.list.value.orEmpty()
                val best = pls.map { it to Fuzzy.score(cmd.name, it.name) }.filter { it.second > 0 }.maxByOrNull { it.second }?.first
                if (best != null) TidalRemote.playPlaylist(best.name, best.id) else TidalRemote.showToast("Pas de playlist « ${cmd.name} »")
            }
            is VoiceCommands.Cmd.Play -> scope.launch {
                val all = runCatching { TidalApi.searchAll(cmd.query) }.getOrNull()
                val artist = all?.artists?.firstOrNull { Fuzzy.score(cmd.query, it.name) >= 80 }
                val track = all?.tracks?.firstOrNull()
                when {
                    artist != null && (track == null || Fuzzy.score(cmd.query, track.title) < 80) -> TidalRemote.playArtist(artist.name)
                    track != null -> TidalRemote.play(track)
                    else -> TidalRemote.showToast("Rien trouvé pour « ${cmd.query} »")
                }
            }
            is VoiceCommands.Cmd.Unknown -> TidalRemote.showToast(VoiceCommands.label(cmd))
        }
    }
}
