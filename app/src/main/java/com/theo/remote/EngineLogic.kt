package com.theo.remote

/**
 * Nouveau moteur (3.0) : les règles, sans Android, testées sur ordinateur.
 * Les données sont écrites dans la base ET dans l'ancien fichier : si l'une est abîmée,
 * on lit l'autre. On ne remplace jamais quelque chose de plein par du vide.
 */
object EngineLogic {
    data class Copy(val text: String?, val at: Long)

    /** Un JSON complet (pas coupé au milieu). */
    fun valid(text: String?): Boolean = text != null && SafeFile.isValid(text)

    /** La copie à lire : la plus récente des deux qui est saine. */
    fun choose(db: Copy?, file: Copy?): String? {
        val d = db?.takeIf { valid(it.text) }
        val f = file?.takeIf { valid(it.text) }
        return when {
            d == null -> f?.text
            f == null -> d.text
            f.at > d.at -> f.text
            else -> d.text
        }
    }

    /** Une écriture qui viderait une liste qui avait du contenu est refusée (sauf demande explicite). */
    fun safeToWrite(old: Int, new: Int, explicitClear: Boolean = false): Boolean =
        explicitClear || new > 0 || old == 0

    /** Les écoutes : on regroupe par son, du plus écouté au moins écouté, dans une période. */
    data class Play(val key: String, val at: Long)

    fun topKeys(plays: List<Play>, from: Long, to: Long, n: Int): List<Pair<String, Int>> =
        plays.asSequence().filter { it.at in from until to }
            .groupingBy { it.key }.eachCount()
            .entries.sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key })
            .take(n).map { it.key to it.value }

    /** Deux lancements du même son à moins de [gapMs] d'écart ne comptent qu'une fois. */
    fun dedupe(plays: List<Play>, gapMs: Long = 30_000): List<Play> {
        val last = HashMap<String, Long>()
        return plays.sortedBy { it.at }.filter { p ->
            val prev = last[p.key]
            last[p.key] = p.at
            prev == null || p.at - prev >= gapMs
        }
    }
}
