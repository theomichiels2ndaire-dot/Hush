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
    /** 100 sons au plus : vider puis remplir la playlist reste rapide (quelques requêtes). */
    private const val MAX = 100

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    /** La playlist Tidal en train d'être lue par ce moyen (null sinon). */
    @Volatile var activeId: String? = null
        private set

    fun reset() { activeId = null }

    private fun prefs(c: Context) = c.applicationContext.getSharedPreferences("hush", Context.MODE_PRIVATE)

    /** Peut-on passer par Tidal pour cette liste ? */
    fun eligible(entries: List<LocalMusic.Entry>): Boolean {
        lastNo = when {
            !Features.flags.value.tidalQueuePlaylist -> "option coupée"
            !TidalAuth.canWrite.value -> "Tidal n'a pas donné le droit de créer des playlists (reconnecte ton compte)"
            entries.size < 2 -> "un seul son"
            !entries.all { it is LocalMusic.Entry.T } -> "il y a des fichiers du téléphone dans la liste"
            else -> null
        }
        return lastNo == null
    }

    /** Pour le rapport : combien de fois c'est passé par Tidal, et pourquoi pas la dernière fois. */
    @Volatile var used = 0
    @Volatile var lastNo: String? = null

    /**
     * Lance la liste à partir de [start] via une playlist Tidal. Renvoie false si ce n'est pas possible
     * (l'appelant enchaîne alors comme avant). [fallback] est appelé si la création échoue en route.
     */
    fun take(context: Context, entries: List<LocalMusic.Entry>, start: Int, fallback: () -> Unit): Boolean {
        // abandonné : Tidal garde en mémoire l'ancien contenu de la playlist et lisait les mauvais sons.
        // Hush ne crée plus jamais de playlist pour lire.
        lastNo = "retiré (Tidal lisait l'ancien contenu)"
        if (true) return false
        if (!eligible(entries)) return false
        val ctx = context.applicationContext
        val tracks = entries.map { (it as LocalMusic.Entry.T).r }
        val s = start.coerceIn(0, tracks.lastIndex)
        // à partir du son choisi, puis ceux d'avant (comme une playlist qui reboucle)
        val ordered = (tracks.drop(s) + tracks.take(s)).distinctBy { it.id }.take(MAX)
        activeId = null
        TidalRemote.note("Lecture via Tidal : ${ordered.size} sons dans « $NAME »")
        TidalRemote.showToast("Je prépare la lecture…")
        scope.launch {
            var why: String? = null
            val id = runCatching {
                // jamais plus de 5 s de préparation : sinon on lit tout de suite comme avant
                kotlinx.coroutines.withTimeoutOrNull(5_000) { withContext(Dispatchers.IO) {
                    // toujours LA MÊME playlist : on la vide et on la remplit. On n'en supprime plus jamais
                    // (Tidal pouvait encore s'en servir et disait « playlist supprimée »)
                    val p = prefs(ctx)
                    var id = p.getString("hushNowId", null)
                    // pas encore connue sur ce téléphone : on reprend celle qui existe déjà dans ton Tidal (même nom)
                    if (id == null) id = runCatching { TidalApi.myPlaylists().firstOrNull { it.name == NAME }?.id }.getOrNull()
                    if (id != null && runCatching { TidalApi.clearPlaylist(id!!) }.isFailure) id = null
                    if (id != null) p.edit().putString("hushNowId", id).apply()
                    if (id == null) {
                        id = TidalApi.createPlaylist(NAME, "Lecture en cours depuis Hush (remplie à chaque lecture)").id
                        p.edit().putString("hushNowId", id).apply()
                    }
                    // tout est ajouté AVANT la lecture (modifier une playlist pendant que Tidal la lit peut le faire sauter)
                    TidalApi.addToPlaylist(id!!, ordered.map { it.id }, checkExisting = false)
                    id!!
                } } ?: run { why = "trop long (plus de 5 s)"; null }
            }.onFailure { why = it.message ?: it.javaClass.simpleName }.getOrNull()
            if (id == null) {
                lastNo = "échec : ${why ?: "inconnu"}"
                Diag.add(Diag.Kind.NotFound, "Suivant rapide : ${why ?: "échec"} → lecture normale")
                TidalRemote.note("Lecture via Tidal impossible : Hush enchaîne lui-même")
                fallback()
                return@launch
            }
            activeId = id
            used++
            TidalRemote.setShuffle(false)
            TidalRemote.playPlaylist(NAME, id)
            // ménage, une fois la lecture partie : les anciennes « Hush · en cours » des versions d'avant
            // (même nom = Tidal pouvait lancer la mauvaise). Celle qu'on vient de lancer n'est jamais touchée.
            launch(Dispatchers.IO) {
                kotlinx.coroutines.delay(30_000)
                // seulement si Tidal joue bien un son de la nouvelle liste (sinon il pourrait encore lire une ancienne)
                val cur = TidalRemote.state.value.track
                val onNew = cur != null && ordered.any { QueueLogic.isRightSong(cur.title, cur.artist, it.title, it.artistLine) }
                if (onNew) runCatching {
                    TidalApi.myPlaylists().filter { it.name == NAME && it.id != id }.forEach { old -> runCatching { TidalApi.deletePlaylist(old.id) } }
                }
                prefs(ctx).edit().remove("hushPrevId").apply()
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
