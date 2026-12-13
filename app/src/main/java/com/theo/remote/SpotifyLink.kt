package com.theo.remote

import android.content.Context
import com.spotify.android.appremote.api.ConnectionParams
import com.spotify.android.appremote.api.Connector
import com.spotify.android.appremote.api.SpotifyAppRemote

/**
 * Le lien direct avec l'appli Spotify (kit officiel « App Remote »). En s'y connectant, Hush réveille
 * Spotify en fond, sans l'afficher : son lecteur est prêt et la musique peut partir tout de suite.
 * La première fois, Spotify demande d'autoriser Hush (une seule fois).
 */
object SpotifyLink {
    @Volatile private var remote: SpotifyAppRemote? = null
    @Volatile private var connecting = false

    /** Pour le rapport : où en est le lien. */
    @Volatile var status: String = "pas encore essayé"
        private set

    val connected: Boolean get() = remote?.isConnected == true

    /** Se connecte à Spotify (et le réveille). À appeler quand Hush est à l'écran. */
    fun connect(context: Context, then: ((Boolean) -> Unit)? = null) {
        if (connected) { then?.invoke(true); return }
        if (connecting || BuildConfig.SPOTIFY_CLIENT_ID.isBlank()) { then?.invoke(false); return }
        connecting = true
        status = "connexion…"
        // Spotify ne rappelle parfois jamais : on débloque au bout de 10 s pour pouvoir réessayer
        android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({
            if (connecting && !connected) { connecting = false; status = "pas de réponse (10 s)" }
        }, 10_000)
        val params = ConnectionParams.Builder(BuildConfig.SPOTIFY_CLIENT_ID)
            .setRedirectUri(SpotifyAuth.REDIRECT_URI)
            .showAuthView(true)
            .build()
        runCatching {
            SpotifyAppRemote.connect(context.applicationContext, params, object : Connector.ConnectionListener {
                override fun onConnected(r: SpotifyAppRemote) {
                    remote = r
                    connecting = false
                    status = "connecté"
                    Player.note("Spotify réveillé en fond (lien direct)")
                    Player.reattach()
                    then?.invoke(true)
                }

                override fun onFailure(e: Throwable) {
                    connecting = false
                    status = "échec : ${e.javaClass.simpleName}${e.message?.let { " — " + it.take(120) } ?: ""}"
                    Player.note("Lien direct Spotify : $status")
                    then?.invoke(false)
                }
            })
        }.onFailure {
            connecting = false
            status = "échec : ${it.javaClass.simpleName}"
            then?.invoke(false)
        }
    }

    fun disconnect() {
        remote?.let { runCatching { SpotifyAppRemote.disconnect(it) } }
        remote = null
    }
}
