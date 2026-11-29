package com.theo.remote

/**
 * « Ordre parfait » : réorganise une playlist comme un set de DJ.
 *  - l'énergie (d'après le tempo) monte doucement, culmine vers les deux tiers, puis redescend ;
 *  - deux sons voisins ont des tonalités compatibles (roue de Camelot) quand c'est possible ;
 *  - jamais deux fois le même artiste d'affilée si on peut l'éviter.
 * Sans Android : testé sur ordinateur.
 */
object FlowOrder {
    data class Item(val id: String, val artist: String, val bpm: Float?, val key: String?, val scale: String?)

    /** Tempo ramené dans une même plage (70 et 140 BPM, c'est la même énergie ressentie… presque). */
    fun energy(bpm: Float?): Float? {
        var b = bpm ?: return null
        if (b <= 0f) return null
        while (b < 85f) b *= 2f
        while (b > 175f) b /= 2f
        return b
    }

    /** Hauteur de la tonalité (C = 0 … B = 11), ou null. */
    fun pitch(key: String?): Int? {
        val k = key?.trim()?.replace("♯", "#")?.replace("♭", "b") ?: return null
        if (k.isEmpty()) return null
        val base = when (k[0].uppercaseChar()) { 'C' -> 0; 'D' -> 2; 'E' -> 4; 'F' -> 5; 'G' -> 7; 'A' -> 9; 'B' -> 11; else -> return null }
        val rest = k.substring(1).lowercase()
        val shift = when {
            rest.startsWith("sharp") || rest.startsWith("#") -> 1
            rest.startsWith("flat") || rest.startsWith("b") -> -1
            else -> 0
        }
        return (base + shift + 12) % 12
    }

    /** Position sur la roue de Camelot : numéro 1..12 et majeur (B) / mineur (A). */
    fun camelot(key: String?, scale: String?): Pair<Int, Boolean>? {
        val pc = pitch(key) ?: return null
        val major = scale?.uppercase()?.startsWith("MIN") != true
        val ref = if (major) pc else (pc + 3) % 12
        return ((ref * 7 + 7) % 12 + 1) to major
    }

    /** Deux tonalités qui s'enchaînent bien : même case, case voisine, ou relative majeur/mineur. */
    fun compatible(a: Pair<Int, Boolean>?, b: Pair<Int, Boolean>?): Boolean {
        if (a == null || b == null) return true
        if (a.first == b.first) return true
        val d = Math.floorMod(a.first - b.first, 12)
        return a.second == b.second && (d == 1 || d == 11)
    }

    private fun cost(a: Item, b: Item, ea: Float, eb: Float): Float {
        var c = kotlin.math.abs(ea - eb) / 8f
        if (!compatible(camelot(a.key, a.scale), camelot(b.key, b.scale))) c += 1.5f
        if (QueueLogic.norm(QueueLogic.mainArtist(a.artist)) == QueueLogic.norm(QueueLogic.mainArtist(b.artist))) c += 3f
        return c
    }

    /** Coût total d'un ordre (plus bas = plus fluide). */
    fun totalCost(list: List<Item>): Float {
        val e = energies(list)
        var t = 0f
        for (i in 1 until list.size) t += cost(list[i - 1], list[i], e[i - 1], e[i])
        return t
    }

    /** Énergie de chaque son (sans tempo : la médiane). */
    fun energies(list: List<Item>): List<Float> {
        val known = list.mapNotNull { energy(it.bpm) }.sorted()
        val median = if (known.isEmpty()) 120f else known[known.size / 2]
        return list.map { energy(it.bpm) ?: median }
    }

    fun order(list: List<Item>): List<Item> {
        if (list.size < 3) return list
        val e = energies(list)
        val byEnergy = list.indices.sortedBy { e[it] }
        // montagne : 2 sons sur 3 dans la montée, 1 sur 3 dans la descente → sommet vers les deux tiers
        val up = ArrayList<Int>(); val down = ArrayList<Int>()
        byEnergy.forEachIndexed { k, idx -> if (k % 3 == 2) down += idx else up += idx }
        val shape = (up + down.reversed()).toMutableList()
        // affinage : on échange deux voisins si ça rend le passage plus fluide (tonalité, artiste)
        fun local(i: Int): Float {
            var c = 0f
            if (i > 0) c += cost(list[shape[i - 1]], list[shape[i]], e[shape[i - 1]], e[shape[i]])
            if (i < shape.lastIndex) c += cost(list[shape[i]], list[shape[i + 1]], e[shape[i]], e[shape[i + 1]])
            return c
        }
        repeat(4) {
            for (i in 0 until shape.lastIndex) {
                val before = local(i) + local(i + 1)
                java.util.Collections.swap(shape, i, i + 1)
                val after = local(i) + local(i + 1)
                if (after >= before - 0.01f) java.util.Collections.swap(shape, i, i + 1)
            }
        }
        return shape.map { list[it] }
    }
}
