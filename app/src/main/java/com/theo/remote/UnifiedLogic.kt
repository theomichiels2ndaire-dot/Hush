package com.theo.remote

/**
 * Bibliothèque unifiée : tes favoris Spotify, tes fichiers du téléphone et les sons trouvés
 * à l'écoute dans une seule liste. Un même son présent à plusieurs endroits n'apparaît qu'une fois.
 * Sans Android : testé sur ordinateur.
 */
object UnifiedLogic {
    enum class Origin(val label: String) { Spotify("Spotify"), Local("Téléphone"), Found("Trouvé") }

    data class Src<T>(val origin: Origin, val item: T, val title: String, val artist: String)

    data class Merged<T>(val key: String, val title: String, val artist: String, val all: List<Src<T>>) {
        val origins: Set<Origin> get() = all.mapTo(LinkedHashSet()) { it.origin }
        fun of(o: Origin): Src<T>? = all.firstOrNull { it.origin == o }
    }

    /** Même son = même titre (versions comprises) et même artiste principal. */
    fun key(title: String, artist: String): String =
        QueueLogic.norm(title) + "|" + QueueLogic.norm(QueueLogic.mainArtist(artist))

    /** Fusionne en gardant l'ordre de la première apparition. */
    fun <T> merge(srcs: List<Src<T>>): List<Merged<T>> {
        val map = LinkedHashMap<String, MutableList<Src<T>>>()
        for (s in srcs) {
            if (s.title.isBlank()) continue
            map.getOrPut(key(s.title, s.artist)) { ArrayList() } += s
        }
        return map.map { (k, l) -> Merged(k, l.first().title, l.first().artist, l) }
    }

    /**
     * Ce qu'on affiche : filtré par origine, et trié par pertinence quand on tape quelque chose
     * (fautes de frappe tolérées).
     */
    fun <T> filter(list: List<Merged<T>>, query: String, origin: Origin?): List<Merged<T>> {
        val byOrigin = if (origin == null) list else list.filter { origin in it.origins }
        val q = query.trim()
        if (q.isEmpty()) return byOrigin
        return byOrigin.asSequence()
            .map { it to Fuzzy.score(q, it.title + " " + it.artist) }
            .filter { it.second > 0 }
            .sortedByDescending { it.second }
            .map { it.first }
            .toList()
    }
}
