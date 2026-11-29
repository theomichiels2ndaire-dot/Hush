package com.theo.remote

/**
 * DJ Hush : la partie « cerveau », sans Android, testée sur ordinateur.
 * Choisit la suite d'une radio infinie à partir de trois réserves :
 *  - Fav : tes favoris écoutés récemment ;
 *  - Forgotten : tes favoris que tu n'as pas lancés depuis longtemps ;
 *  - Discovery : des sons proches que tu n'as pas en favoris.
 */
object DjLogic {
    enum class Src { Fav, Forgotten, Discovery }
    enum class Energy { Calm, Normal, Hype }

    data class Cand(
        val id: String,
        val title: String,
        val artist: String,
        val src: Src,
        val bpm: Float? = null,
    ) {
        val key get() = QueueLogic.norm(title) + "|" + QueueLogic.norm(artist)
        val artistKey get() = QueueLogic.norm(artist)
    }

    data class Taste(
        /** « Plus de ça » : artiste → nombre de fois demandé. */
        val more: Map<String, Int> = emptyMap(),
        /** « Jamais ça » : sons et artistes à ne plus passer. */
        val bannedKeys: Set<String> = emptySet(),
        val bannedArtists: Set<String> = emptySet(),
    )

    /** Part de chaque réserve, sur 8 sons : 4 favoris, 2 oubliés, 2 découvertes. */
    val Pattern = listOf(Src.Fav, Src.Forgotten, Src.Fav, Src.Discovery, Src.Fav, Src.Forgotten, Src.Fav, Src.Discovery)

    /** Un favori est « oublié » s'il n'a pas été lancé depuis [days] jours (ou jamais). */
    fun isForgotten(lastPlayed: Long, now: Long, days: Int = 30): Boolean =
        lastPlayed <= 0L || now - lastPlayed > days * 86_400_000L

    /** Poids d'un son : plus fort pour les artistes demandés, selon l'énergie voulue. */
    fun weight(c: Cand, taste: Taste, energy: Energy): Double {
        var w = 1.0 + 1.5 * (taste.more[c.artistKey] ?: 0).coerceAtMost(4)
        val b = c.bpm
        if (b != null) when (energy) {
            Energy.Calm -> w *= if (b <= 100f) 2.0 else if (b >= 125f) 0.25 else 1.0
            Energy.Hype -> w *= if (b >= 115f) 2.0 else if (b <= 90f) 0.25 else 1.0
            Energy.Normal -> {}
        }
        return w
    }

    /**
     * Les [n] prochains sons. [played] : clés déjà passées dans cette radio (jamais rejouées),
     * [recentArtists] : les derniers artistes passés (on évite de les enchaîner).
     * [slot] : où on en est dans [Pattern], pour que la proportion tienne d'un appel à l'autre.
     */
    fun pick(
        cands: List<Cand>,
        taste: Taste,
        played: Set<String>,
        recentArtists: List<String>,
        n: Int,
        energy: Energy = Energy.Normal,
        slot: Int = 0,
        rnd: java.util.Random = java.util.Random(),
        gap: Int = 3,
    ): List<Cand> {
        val pool = cands.asSequence()
            .filter { it.key !in played && it.key !in taste.bannedKeys && it.artistKey !in taste.bannedArtists }
            .distinctBy { it.key }
            .toMutableList()
        val out = ArrayList<Cand>()
        val lastArtists = ArrayDeque(recentArtists.map { QueueLogic.norm(it) }.takeLast(gap))
        var s = slot
        while (out.size < n && pool.isNotEmpty()) {
            val want = Pattern[s % Pattern.size]
            s++
            // la réserve voulue, sinon n'importe laquelle ; on évite les artistes tout juste passés
            val fresh = pool.filter { it.artistKey !in lastArtists }
            val choices = fresh.filter { it.src == want }.ifEmpty { fresh }.ifEmpty { pool.filter { it.src == want }.ifEmpty { pool } }
            val c = weighted(choices, rnd) { weight(it, taste, energy) }
            out += c
            pool.remove(c)
            lastArtists.addLast(c.artistKey)
            while (lastArtists.size > gap) lastArtists.removeFirst()
        }
        return out
    }

    private fun <T> weighted(list: List<T>, rnd: java.util.Random, w: (T) -> Double): T {
        val ws = list.map { w(it).coerceAtLeast(0.0001) }
        var r = rnd.nextDouble() * ws.sum()
        for (i in list.indices) { r -= ws[i]; if (r <= 0) return list[i] }
        return list.last()
    }

    /** « Plus de ça » : +1 sur l'artiste (au plus 4). */
    fun moreOf(t: Taste, artist: String): Taste {
        val k = QueueLogic.norm(artist)
        return t.copy(more = t.more + (k to ((t.more[k] ?: 0) + 1).coerceAtMost(4)))
    }

    /** « Jamais ça » : ce son ne repassera plus ; la 3e fois sur un artiste, c'est tout l'artiste. */
    fun never(t: Taste, c: Cand, strikes: Int): Taste {
        val keys = t.bannedKeys + c.key
        val artists = if (strikes >= 3) t.bannedArtists + c.artistKey else t.bannedArtists
        return t.copy(bannedKeys = keys, bannedArtists = artists, more = t.more - c.artistKey)
    }
}
