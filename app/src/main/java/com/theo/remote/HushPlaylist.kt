package com.theo.remote

import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * « Suivant » rapide (4.0) : quand Hush doit enchaîner une liste de sons Tidal (aléatoire de Hush,
 * Tous tes sons, Ordre parfait…), il la met dans une playlist « Hush · en cours » de ton compte
 * et la fait lire par Tidal. La suite est alors dans la file de Tidal : « suivant » est aussi rapide
 * que dans Tidal (au lieu de relancer chaque son, ~3 s). La playlist est remplacée à chaque lecture
 * et n'apparaît pas dans ta Bibliothèque. Les mélanges avec des fichiers locaux restent enchaînés par Hush.
 */
object HushPlaylist {
    const val NAME = "Hush · en cours"
    private const val MAX = 250

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    /** La playlist Tidal en train d'être lue par ce moyen (null sinon). */
    @Volatile var activeId: String? = null
        private set

    fun reset() { activeId = null }

    private fun prefs(c: Context) = c.applicationContext.getSharedPreferences("hush", Context.MODE_PRIVATE)

    /** Peut-on passer par Tidal pour cette liste ? */
    fun eligible(entries: List<LocalMusic.Entry>): Boolean =
        Features.flags.value.tidalQueuePlaylist && TidalAuth.canWrite.value &&
            entries.size >= 2 && entries.all { it is LocalMusic.Entry.T }

    /**
     * Lance la liste à partir de [start] via une playlist Tidal. Renvoie false si ce n'est pas possible
     * (l'appelant enchaîne alors comme avant). [fallback] est appelé si la création échoue en route.
     */
    fun take(context: Context, entries: List<LocalMusic.Entry>, start: Int, fallback: () -> Unit): Boolean {
        if (!eligible(entries)) return false
        val ctx = context.applicationContext
        val tracks = entries.map { (it as LocalMusic.Entry.T).r }
        val s = start.coerceIn(0, tracks.lastIndex)
        // à partir du son choisi, puis ceux d'avant (comme une playlist qui reboucle)
        val ordered = (tracks.drop(s) + tracks.take(s)).distinctBy { it.id }.take(MAX)
        activeId = null
        TidalRemote.note("Lecture via Tidal : ${ordered.size} sons dans « $NAME »")
        scope.launch {
            val id = runCatching {
                withContext(Dispatchers.IO) {
                    val pl = TidalApi.createPlaylist(NAME, "Lecture en cours depuis Hush (remplacée à chaque lecture)")
                    // playlist neuve : pas besoin de vérifier les doublons (une requête de moins).
                    // Les 100 premiers d'abord : la lecture part tout de suite, le reste suit en fond.
                    TidalApi.addToPlaylist(pl.id, ordered.take(100).map { it.id }, checkExisting = false)
                    pl.id
                }
            }.getOrNull()
            if (id == null) {
                TidalRemote.note("Lecture via Tidal impossible : Hush enchaîne lui-même")
                fallback()
                return@launch
            }
            activeId = id
            TidalRemote.setShuffle(false)
            TidalRemote.playPlaylist(NAME, id)
            // en fond : le reste de la liste, puis on supprime l'ancienne playlist « Hush · en cours »
            launch(Dispatchers.IO) {
                if (ordered.size > 100) runCatching { TidalApi.addToPlaylist(id, ordered.drop(100).map { it.id }, checkExisting = false) }
                val old = prefs(ctx).getString("hushNowId", null)
                prefs(ctx).edit().putString("hushNowId", id).apply()
                if (old != null && old != id) runCatching { TidalApi.deletePlaylist(old) }
            }
        }
        return true
    }

    /** Des sons arrivent après coup (fin de chargement de la playlist) : on les ajoute à la playlist Tidal. */
    fun append(more: List<LocalMusic.Entry>) {
        val id = activeId ?: return
        val ids = more.mapNotNull { (it as? LocalMusic.Entry.T)?.r?.id }
        if (ids.isEmpty()) return
        scope.launch { runCatching { withContext(Dispatchers.IO) { TidalApi.addToPlaylist(id, ids.take(MAX), checkExisting = false) } } }
    }
}
