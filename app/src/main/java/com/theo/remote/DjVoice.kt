package com.theo.remote

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import java.util.Locale

/**
 * Le DJ qui parle : entre deux sons, une voix annonce ce qui arrive, comme à la radio.
 * Voix du téléphone (synthèse vocale d'Android), la musique baisse le temps de la phrase puis remonte.
 * Rien n'est envoyé nulle part.
 */
object DjVoice {
    private var tts: TextToSpeech? = null
    private var ready = false
    private var app: Context? = null
    private val main = Handler(Looper.getMainLooper())
    private var pending: Runnable? = null
    private var count = 0
    private var lastSaid = ""
    private var focus: AudioFocusRequest? = null

    private fun init(ctx: Context) {
        if (tts != null) return
        app = ctx.applicationContext
        // le moteur de Google a des voix neuronales très naturelles (gratuites) ; sinon celui du téléphone
        val google = runCatching { app!!.packageManager.getPackageInfo(GOOGLE_TTS, 0); true }.getOrDefault(false)
        val listener = TextToSpeech.OnInitListener { status ->
            ready = status == TextToSpeech.SUCCESS
            if (ready) {
                tts?.language = Locale.FRANCE
                applyVoice()
                tts?.setSpeechRate(1.0f)
                tts?.setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ASSISTANCE_NAVIGATION_GUIDANCE)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build()
                )
                tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(id: String?) {}
                    override fun onDone(id: String?) { main.post { release() } }
                    @Deprecated("Deprecated in Java") override fun onError(id: String?) { main.post { release() } }
                })
            }
        }
        tts = if (google) TextToSpeech(app, listener, GOOGLE_TTS) else TextToSpeech(app, listener)
    }

    private const val GOOGLE_TTS = "com.google.android.tts"

    /**
     * Les voix françaises, de la plus naturelle à la moins naturelle :
     * d'abord les voix « réseau » de Google (neuronales, quasi humaines, il faut internet),
     * puis les voix de très bonne qualité installées sur le téléphone.
     */
    fun voices(): List<android.speech.tts.Voice> {
        val all = runCatching { tts?.voices }.getOrNull().orEmpty()
        return all
            .filter { it.locale.language == "fr" && it.locale.country.let { c -> c.isEmpty() || c == "FR" } }
            .filter { !it.features.orEmpty().contains(TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED) }
            .sortedWith(
                compareByDescending<android.speech.tts.Voice> { it.isNetworkConnectionRequired }
                    .thenByDescending { it.quality }
                    .thenBy { it.name }
            )
    }

    private fun applyVoice() {
        val list = voices()
        val wanted = Features.flags.value.djVoiceName
        val online = app?.getSystemService(android.net.ConnectivityManager::class.java)?.activeNetwork != null
        val v = list.firstOrNull { it.name == wanted }
            ?: list.firstOrNull { online || !it.isNetworkConnectionRequired }
        if (v != null) runCatching { tts?.voice = v }
    }

    /** Choisir une voix (et l'entendre tout de suite). */
    fun pick(ctx: Context, name: String) {
        Features.set(Features.flags.value.copy(djVoiceName = name))
        init(ctx)
        applyVoice()
        preview(ctx)
    }

    /** Prépare la voix sans parler (pour la liste des Réglages). */
    fun warm(ctx: Context) = init(ctx)

    /** Prêt (pour afficher la liste des voix dans les Réglages). */
    val isReady: Boolean get() = ready

    /** Appelé quand le son change. On attend un peu : si tu zappes vite, on ne dit rien. */
    fun onTrack(ctx: Context, title: String, artist: String) {
        val f = Features.flags.value
        if (!f.djVoice) { pending?.let { main.removeCallbacks(it) }; return }
        init(ctx)
        pending?.let { main.removeCallbacks(it) }
        val key = "$title|$artist"
        val r = Runnable {
            val st = Player.state.value
            val t = st.track ?: return@Runnable
            if ("${t.title}|${t.artist}" != key || !st.isPlaying || key == lastSaid) return@Runnable
            count++
            if ((count - 1) % Features.flags.value.djVoiceEvery.coerceAtLeast(1) != 0) return@Runnable
            lastSaid = key
            say(line(t.title, t.artist))
        }
        pending = r
        main.postDelayed(r, 1_800)
    }

    /** Une phrase courte et variée, sans les « (feat. …) » ni « - Remastered ». */
    internal fun line(title: String, artist: String, pick: Int = (0..5).random()): String {
        val t = cleanTitle(title)
        val a = artist.split(",", "&", " feat", " ft.").first().trim()
        if (a.isBlank()) return t
        return when (pick) {
            0 -> "Ensuite, $a, avec $t."
            1 -> "Voici $t, de $a."
            2 -> "On continue avec $a… $t."
            3 -> "$t, par $a."
            4 -> "Allez, place à $a. $t."
            else -> "Et maintenant… $t, de $a."
        }
    }

    internal fun cleanTitle(title: String): String = title
        .replace(Regex("""\s*[(\[](feat|ft|with|avec)\.?[^)\]]*[)\]]""", RegexOption.IGNORE_CASE), "")
        .replace(Regex("""\s+-\s+.*(remaster|version|edit|mix|live).*$""", RegexOption.IGNORE_CASE), "")
        .trim()

    private fun say(text: String) {
        val t = tts ?: return
        if (!ready) return
        // la musique baisse le temps de la phrase (Spotify le fait tout seul quand on lui demande)
        val am = app?.getSystemService(AudioManager::class.java)
        if (am != null) {
            val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ASSISTANCE_NAVIGATION_GUIDANCE)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build()
                ).build()
            focus = req
            runCatching { am.requestAudioFocus(req) }
        }
        applyVoice()
        t.speak(text, TextToSpeech.QUEUE_FLUSH, Bundle(), "hush-dj")
        // filet de sécurité : la musique remonte quoi qu'il arrive
        main.postDelayed({ release() }, 8_000)
    }

    private fun release() {
        val req = focus ?: return
        focus = null
        runCatching { app?.getSystemService(AudioManager::class.java)?.abandonAudioFocusRequest(req) }
    }

    /** Une phrase à dire tout de suite (mode muscu…), même si le DJ qui parle est coupé. */
    fun announce(ctx: Context, text: String) {
        init(ctx)
        main.postDelayed({ say(text) }, if (ready) 0 else 900)
    }

    /** Pour le bouton « Écouter un exemple » des Réglages. */
    fun preview(ctx: Context) {
        init(ctx)
        val t = Player.state.value.track
        main.postDelayed({ applyVoice(); say(if (t != null) line(t.title, t.artist) else "Salut Theo. Allez, on enchaîne avec un bon son.") }, if (ready) 0 else 900)
    }
}
