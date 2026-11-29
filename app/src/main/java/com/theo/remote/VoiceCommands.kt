package com.theo.remote

import java.text.Normalizer
import java.util.Locale

/**
 * Commandes vocales : comprendre une phrase dite (« Hush, mets du Jok'Air », « passe »…).
 * Sans Android : testé sur ordinateur.
 */
object VoiceCommands {
    sealed class Cmd {
        data object Next : Cmd()
        data object Prev : Cmd()
        data object Pause : Cmd()
        data object Resume : Cmd()
        data object Like : Cmd()
        data object Shuffle : Cmd()
        data object MoreLike : Cmd()
        data object Never : Cmd()
        data object Dj : Cmd()
        data object VolUp : Cmd()
        data object VolDown : Cmd()
        data class Play(val query: String) : Cmd()
        data class Playlist(val name: String) : Cmd()
        data class Unknown(val text: String) : Cmd()
    }

    /** Minuscules, sans accents ni ponctuation, espaces simples. */
    fun norm(s: String): String =
        Normalizer.normalize(s.lowercase(Locale.ROOT), Normalizer.Form.NFD)
            .replace(Regex("\\p{M}"), "")
            .replace("’", "'")
            .replace(Regex("[^a-z0-9' ]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()

    private val wake = Regex("^(ok |hey |he |eh |dis |allez )?(hush|house|rush|hutch|euch)( |$)")

    /** La phrase contient-elle le mot d'appel « Hush » (mode mains libres) ? */
    fun hasWake(text: String): Boolean = wake.containsMatchIn(norm(text))

    private fun stripWake(t: String) = t.replace(wake, "").trim()

    private val playVerbs = Regex("^(mets moi|mets|met|joue moi|joue|lance moi|lance|ecoute|je veux ecouter|fais moi ecouter|passe moi|envoie|balance)( |$)")
    private val fillers = Regex("^(un son de |un peu de |du son de |le son |la chanson |le titre |du |de la |de l'|des |de |le |la |les |l')")

    private fun has(t: String, vararg words: String) = words.any { w -> Regex("(^| )${Regex.escape(w)}( |$)").containsMatchIn(t) }

    /** Une commande de contrôle (pas une recherche), ou null. */
    private fun control(t: String): Cmd? = when {
        has(t, "plus de ca", "encore ce genre", "plus comme ca") -> Cmd.MoreLike
        has(t, "jamais ca", "j'aime pas", "je n'aime pas", "j aime pas", "je deteste") -> Cmd.Never
        has(t, "plus fort", "monte le son", "monte", "augmente") -> Cmd.VolUp
        has(t, "moins fort", "baisse le son", "baisse", "diminue") -> Cmd.VolDown
        has(t, "suivant", "suivante", "passe", "skip", "zappe", "next", "change") -> Cmd.Next
        has(t, "precedent", "precedente", "reviens", "retour", "d'avant", "previous") -> Cmd.Prev
        has(t, "pause", "stop", "arrete", "coupe", "silence") -> Cmd.Pause
        has(t, "reprends", "reprend", "relance", "continue", "play") -> Cmd.Resume
        has(t, "aleatoire", "shuffle", "melange") -> Cmd.Shuffle
        has(t, "j'aime", "j aime", "like", "coeur", "favori", "favoris") -> Cmd.Like
        else -> null
    }

    fun parse(text: String): Cmd {
        val t = stripWake(norm(text))
        if (t.isEmpty()) return Cmd.Unknown(text)
        if (has(t, "dj hush", "dj house", "ma radio", "la radio")) return Cmd.Dj
        Regex("(?:^| )playlist (.+)$").find(t)?.let { m ->
            val name = m.groupValues[1].trim()
            if (name.isNotEmpty()) return Cmd.Playlist(name)
        }
        val verb = playVerbs.find(t)
        val rest = if (verb != null) t.substring(verb.range.last + 1).trim() else t
        // « mets en pause », « mets plus fort » : c'est une commande, pas un son
        val restCtl = rest.removePrefix("en ").trim()
        if (verb == null || restCtl.split(" ").size <= 2) control(restCtl)?.let { return it }
        if (verb != null) {
            var q = rest
            repeat(3) { q = q.replace(fillers, "").trim() }
            return if (q.isNotEmpty()) Cmd.Play(q) else Cmd.Resume
        }
        return Cmd.Unknown(text)
    }

    /** Ce qu'on affiche pour confirmer. */
    fun label(c: Cmd): String = when (c) {
        Cmd.Next -> "Suivant"
        Cmd.Prev -> "Précédent"
        Cmd.Pause -> "Pause"
        Cmd.Resume -> "Lecture"
        Cmd.Like -> "J'aime"
        Cmd.Shuffle -> "Aléatoire"
        Cmd.MoreLike -> "Plus de ça"
        Cmd.Never -> "Jamais ça"
        Cmd.Dj -> "DJ Hush"
        Cmd.VolUp -> "Plus fort"
        Cmd.VolDown -> "Moins fort"
        is Cmd.Play -> "Je lance « ${c.query} »"
        is Cmd.Playlist -> "Playlist « ${c.name} »"
        is Cmd.Unknown -> "Pas compris : « ${c.text} »"
    }
}
