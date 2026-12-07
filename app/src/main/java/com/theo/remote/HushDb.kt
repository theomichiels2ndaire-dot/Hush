package com.theo.remote

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

/**
 * La base de données de Hush 3.0 (SQLite, sur le téléphone).
 *  - docs : les gros ensembles (fichiers locaux, historique, sons trouvés…), une ligne chacun ;
 *  - plays : chaque écoute, sans limite (les stats ne s'arrêtent plus aux 60 dernières).
 * Option « Nouveau moteur » : coupée, Hush ne lit et n'écrit que ses anciens fichiers.
 */
object HushDb {
    private class Helper(ctx: Context) : SQLiteOpenHelper(ctx, "hush.db", null, 1) {
        override fun onCreate(db: SQLiteDatabase) {
            db.execSQL("CREATE TABLE docs (name TEXT PRIMARY KEY, body TEXT NOT NULL, at INTEGER NOT NULL)")
            db.execSQL("CREATE TABLE plays (id INTEGER PRIMARY KEY AUTOINCREMENT, k TEXT NOT NULL, title TEXT, artist TEXT, at INTEGER NOT NULL)")
            db.execSQL("CREATE INDEX plays_at ON plays(at)")
            db.execSQL("CREATE INDEX plays_k ON plays(k)")
        }
        override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {}
        override fun onConfigure(db: SQLiteDatabase) { db.enableWriteAheadLogging() }
    }

    @Volatile private var helper: Helper? = null

    val on get() = Features.flags.value.dbEngine && helper != null

    fun init(context: Context) {
        if (helper != null) return
        helper = runCatching { Helper(context.applicationContext) }.getOrNull()
    }

    private fun db(): SQLiteDatabase? = runCatching { helper?.writableDatabase }.getOrNull()

    /** Écrit un ensemble (refusé si le texte n'est pas un JSON complet). */
    fun put(name: String, body: String, at: Long = System.currentTimeMillis()) {
        if (!on || !EngineLogic.valid(body)) return
        runCatching {
            db()?.insertWithOnConflict("docs", null, ContentValues().apply {
                put("name", name); put("body", body); put("at", at)
            }, SQLiteDatabase.CONFLICT_REPLACE)
        }
    }

    fun get(name: String): EngineLogic.Copy? {
        if (!on) return null
        return runCatching {
            db()?.rawQuery("SELECT body, at FROM docs WHERE name = ?", arrayOf(name))?.use { c ->
                if (c.moveToFirst()) EngineLogic.Copy(c.getString(0), c.getLong(1)) else null
            }
        }.getOrNull()
    }

    /** Une écoute de plus. */
    fun play(key: String, title: String, artist: String, at: Long = System.currentTimeMillis()) {
        if (!on) return
        runCatching {
            db()?.insert("plays", null, ContentValues().apply {
                put("k", key); put("title", title); put("artist", artist); put("at", at)
            })
        }
    }

    /** Écoutes d'un son gardées dans la base (0 si la base est coupée). */
    fun countFor(key: String): Int = if (!on) 0 else runCatching {
        db()?.rawQuery("SELECT COUNT(*) FROM plays WHERE k = ?", arrayOf(key))?.use { c -> if (c.moveToFirst()) c.getInt(0) else 0 } ?: 0
    }.getOrDefault(0)

    /** Nombre total d'écoutes gardées. */
    fun playCount(): Long = if (!on) 0 else runCatching {
        db()?.rawQuery("SELECT COUNT(*) FROM plays", null)?.use { c -> if (c.moveToFirst()) c.getLong(0) else 0L } ?: 0L
    }.getOrDefault(0L)

    /** Les sons les plus écoutés depuis [from] (clé, titre, artiste, écoutes). */
    data class Top(val key: String, val title: String, val artist: String, val count: Int)

    fun top(from: Long, n: Int = 50): List<Top> = if (!on) emptyList() else runCatching {
        db()?.rawQuery(
            "SELECT k, MAX(title), MAX(artist), COUNT(*) AS c FROM plays WHERE at >= ? GROUP BY k ORDER BY c DESC LIMIT ?",
            arrayOf(from.toString(), n.toString()),
        )?.use { c ->
            buildList { while (c.moveToNext()) add(Top(c.getString(0), c.getString(1).orEmpty(), c.getString(2).orEmpty(), c.getInt(3))) }
        } ?: emptyList()
    }.getOrDefault(emptyList())

    /** Lecture d'un ensemble : la base ou l'ancien fichier, la copie saine la plus récente. */
    fun read(name: String, file: EngineLogic.Copy?): String? = EngineLogic.choose(get(name), file)
}
