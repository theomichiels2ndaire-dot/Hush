package com.theo.remote

/**
 * Nombre d'écoutes de chaque son (vu par Hush), sans limite.
 * L'historique ne garde que les 60 derniers moments d'écoute : ce compteur, lui, ne s'arrête jamais.
 * Au premier passage d'un son, il part de ce qu'on connaît déjà (historique, base de données).
 */
object PlayCounts {
    /** Les paliers fêtés dans le lecteur. */
    val MILESTONES = setOf(10, 25, 50, 100, 200, 300, 500, 750, 1000)

    private fun prefs() = Player.appContext?.getSharedPreferences("hush_playcounts", android.content.Context.MODE_PRIVATE)

    /** Une écoute de plus pour [key] ; [known] = écoutes déjà connues avant celle-ci. */
    fun bump(key: String, known: Int) {
        val p = prefs() ?: return
        val base = if (p.contains(key)) p.getInt(key, 0) else maxOf(known, HushDb.countFor(key))
        p.edit().putInt(key, base + 1).apply()
    }

    /** Écoutes de [key] (au moins [fallback], ce que l'historique connaît). */
    fun get(key: String, fallback: Int): Int {
        val p = prefs()
        val stored = if (p != null && p.contains(key)) p.getInt(key, 0) else 0
        return maxOf(stored, fallback)
    }
}
