package com.theo.remote

import android.content.Context
import kotlinx.coroutines.flow.update

// L'aléatoire : ce que tu choisis dans Hush est envoyé à Spotify.
// (sauf pour une liste enchaînée par Hush lui-même, mélangée par Hush)

fun Player.setShuffle(on: Boolean) {
    wantShuffle = on
    appContext?.getSharedPreferences("hush", Context.MODE_PRIVATE)?.edit()?.putBoolean("shuffle", on)?.apply()
    _state.update { it.copy(shuffle = on) }
    spShuffle(on)
}

/** Spotify garde son aléatoire d'un lancement à l'autre : rien à remettre. */
internal fun Player.enforceShuffle() {}

internal fun Player.reapplyShuffleSoon() {}

/** Aléatoire géré par Hush (liste mélangée par Hush) : on allume juste le bouton du lecteur. */
fun Player.markShuffle(on: Boolean) {
    wantShuffle = on
    _state.update { it.copy(shuffle = on) }
}

/** Bouton aléatoire du lecteur. */
fun Player.toggleShuffle() {
    val on = !_state.value.shuffle
    // une liste lancée par Hush (fichiers locaux mélangés aux sons) : c'est Hush qui mélange
    if (MixQueue.active) {
        wantShuffle = on
        _state.update { it.copy(shuffle = on) }
        MixQueue.setShuffle(on)
        log(if (on) "Aléatoire : liste mélangée" else "Aléatoire coupé : ordre de la liste")
        return
    }
    setShuffle(on)
}
