package com.theo.remote

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** Playlists épinglées : toujours en haut de l'Accueil et de la Bibliothèque (ordre d'épinglage). */
object PlaylistPins {
    private val _ids = MutableStateFlow<List<String>>(emptyList())
    val ids: StateFlow<List<String>> = _ids

    private fun prefs() = Player.appContext?.getSharedPreferences("hush_pins", Context.MODE_PRIVATE)

    fun load() {
        _ids.value = prefs()?.getString("ids", null)?.split(",")?.filter { it.isNotBlank() } ?: emptyList()
    }

    fun isPinned(id: String) = id in _ids.value

    fun toggle(id: String) {
        if (_ids.value.isEmpty()) load()
        _ids.value = if (id in _ids.value) _ids.value - id else _ids.value + id
        prefs()?.edit()?.putString("ids", _ids.value.joinToString(","))?.apply()
    }
}
