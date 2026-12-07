package com.theo.remote

/** L'appli de musique que Hush pilote : Spotify (par défaut) ou Tidal. Se change dans les Réglages. */
object Svc {
    const val SPOTIFY_PKG = "com.spotify.music"
    const val TIDAL_PKG = "com.aspiro.tidal"
    val spotify: Boolean get() = runCatching { Features.flags.value.service != "tidal" }.getOrDefault(true)
    val pkg: String get() = if (spotify) SPOTIFY_PKG else TIDAL_PKG
    val name: String get() = if (spotify) "Spotify" else "Tidal"

    /** Un identifiant de son Spotify (22 caractères) plutôt qu'un numéro Tidal ? */
    fun isSpotifyId(id: String) = id.length == 22 && id.all { it.isLetterOrDigit() }
}
