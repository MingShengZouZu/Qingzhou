package com.smbbrowser.app.data.storage

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

/**
 * Lightweight native Android SQLite + FTS5 database for Qingzhou's
 * recently visited files and large-scale (20,000+ items) SMB media index.
 */
class MediaIndexDatabase(context: Context) : SQLiteOpenHelper(
    context.applicationContext,
    DB_NAME,
    null,
    DB_VERSION,
) {
    @Volatile
    private var fts5Available: Boolean = true

    override fun onConfigure(db: SQLiteDatabase) {
        super.onConfigure(db)
        runCatching { db.enableWriteAheadLogging() }
    }

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS $TABLE_RECENT (
                id TEXT PRIMARY KEY NOT NULL,
                server_id TEXT NOT NULL,
                server_name TEXT NOT NULL,
                share_name TEXT NOT NULL,
                path TEXT NOT NULL,
                name TEXT NOT NULL,
                size INTEGER NOT NULL,
                last_modified INTEGER NOT NULL,
                visited_at INTEGER NOT NULL
            )
            """.trimIndent(),
        )
        db.execSQL(
            "CREATE INDEX IF NOT EXISTS idx_recent_visited ON $TABLE_RECENT(visited_at DESC)",
        )

        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS $TABLE_MEDIA (
                id TEXT PRIMARY KEY NOT NULL,
                server_id TEXT NOT NULL,
                server_name TEXT NOT NULL,
                share_name TEXT NOT NULL,
                path TEXT NOT NULL,
                name TEXT NOT NULL,
                size INTEGER NOT NULL,
                last_modified INTEGER NOT NULL,
                visited_at INTEGER NOT NULL
            )
            """.trimIndent(),
        )
        db.execSQL(
            "CREATE INDEX IF NOT EXISTS idx_media_server ON $TABLE_MEDIA(server_id)",
        )
        db.execSQL(
            "CREATE INDEX IF NOT EXISTS idx_media_modified ON $TABLE_MEDIA(last_modified DESC, visited_at DESC)",
        )

        ensureFtsTable(db)
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        onCreate(db)
    }

    private fun ensureFtsTable(db: SQLiteDatabase) {
        runCatching {
            db.execSQL(
                """
                CREATE VIRTUAL TABLE IF NOT EXISTS $TABLE_MEDIA_FTS USING fts5(
                    id UNINDEXED,
                    name,
                    path,
                    server_name,
                    share_name,
                    tokenize = 'unicode61'
                )
                """.trimIndent(),
            )
            fts5Available = true
        }.onFailure {
            fts5Available = false
        }
    }

    fun loadRecent(limit: Int): List<RecentFileRecord> = runCatching {
        readableDatabase.query(
            TABLE_RECENT,
            COLUMNS,
            null,
            null,
            null,
            null,
            "visited_at DESC",
            limit.toString(),
        ).use { cursor -> cursor.toRecords() }
    }.getOrDefault(emptyList())

    fun loadIndexed(limit: Int): List<RecentFileRecord> = runCatching {
        readableDatabase.query(
            TABLE_MEDIA,
            COLUMNS,
            null,
            null,
            null,
            null,
            "last_modified DESC, visited_at DESC",
            limit.toString(),
        ).use { cursor -> cursor.toRecords() }
    }.getOrDefault(emptyList())

    fun countIndexed(): Int = runCatching {
        readableDatabase.rawQuery("SELECT COUNT(*) FROM $TABLE_MEDIA", null).use { c ->
            if (c.moveToFirst()) c.getInt(0) else 0
        }
    }.getOrDefault(0)

    fun upsertRecent(record: RecentFileRecord, maxRows: Int) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            db.insertWithOnConflict(
                TABLE_RECENT,
                null,
                record.toContentValues(),
                SQLiteDatabase.CONFLICT_REPLACE,
            )
            db.execSQL(
                """
                DELETE FROM $TABLE_RECENT
                WHERE id NOT IN (
                    SELECT id FROM $TABLE_RECENT ORDER BY visited_at DESC LIMIT ?
                )
                """.trimIndent(),
                arrayOf(maxRows),
            )
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    fun upsertIndexedBatch(records: List<RecentFileRecord>, maxRows: Int) {
        if (records.isEmpty()) return
        val db = writableDatabase
        db.beginTransaction()
        try {
            for (record in records) {
                db.insertWithOnConflict(
                    TABLE_MEDIA,
                    null,
                    record.toContentValues(),
                    SQLiteDatabase.CONFLICT_REPLACE,
                )
                if (fts5Available) {
                    runCatching {
                        db.delete(TABLE_MEDIA_FTS, "id = ?", arrayOf(record.id))
                        val ftsCv = ContentValues(5).apply {
                            put("id", record.id)
                            put("name", record.name)
                            put("path", record.path)
                            put("server_name", record.serverName)
                            put("share_name", record.shareName)
                        }
                        db.insert(TABLE_MEDIA_FTS, null, ftsCv)
                    }.onFailure {
                        fts5Available = false
                    }
                }
            }
            // Trim oldest rows only if exceeding cap
            val total = db.rawQuery("SELECT COUNT(*) FROM $TABLE_MEDIA", null).use { c ->
                if (c.moveToFirst()) c.getInt(0) else 0
            }
            if (total > maxRows) {
                db.execSQL(
                    """
                    DELETE FROM $TABLE_MEDIA
                    WHERE id NOT IN (
                        SELECT id FROM $TABLE_MEDIA ORDER BY last_modified DESC, visited_at DESC LIMIT ?
                    )
                    """.trimIndent(),
                    arrayOf(maxRows),
                )
                if (fts5Available) {
                    runCatching {
                        db.execSQL("DELETE FROM $TABLE_MEDIA_FTS WHERE id NOT IN (SELECT id FROM $TABLE_MEDIA)")
                    }
                }
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    fun searchIndexed(rawQuery: String, limit: Int = 80): List<RecentFileRecord> {
        val clean = rawQuery.trim()
        if (clean.isEmpty()) return emptyList()
        val db = readableDatabase

        if (fts5Available) {
            val ftsExpr = buildFtsQuery(clean)
            if (ftsExpr.isNotEmpty()) {
                val ftsResults = runCatching {
                    db.rawQuery(
                        """
                        SELECT m.id, m.server_id, m.server_name, m.share_name, m.path,
                               m.name, m.size, m.last_modified, m.visited_at
                        FROM $TABLE_MEDIA m
                        INNER JOIN $TABLE_MEDIA_FTS f ON m.id = f.id
                        WHERE $TABLE_MEDIA_FTS MATCH ?
                        ORDER BY m.last_modified DESC, m.visited_at DESC
                        LIMIT ?
                        """.trimIndent(),
                        arrayOf(ftsExpr, limit.toString()),
                    ).use { it.toRecords() }
                }.getOrNull()
                if (!ftsResults.isNullOrEmpty()) return ftsResults
            }
        }

        // Substring fallback (also handles partial CJK / mid-word matches seamlessly)
        val like = "%$clean%"
        return runCatching {
            db.rawQuery(
                """
                SELECT id, server_id, server_name, share_name, path,
                       name, size, last_modified, visited_at
                FROM $TABLE_MEDIA
                WHERE name LIKE ? OR path LIKE ? OR server_name LIKE ?
                ORDER BY last_modified DESC, visited_at DESC
                LIMIT ?
                """.trimIndent(),
                arrayOf(like, like, like, limit.toString()),
            ).use { it.toRecords() }
        }.getOrDefault(emptyList())
    }

    fun clearRecent() {
        writableDatabase.delete(TABLE_RECENT, null, null)
    }

    fun removeByServer(serverId: String) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            db.delete(TABLE_RECENT, "server_id = ?", arrayOf(serverId))
            db.delete(TABLE_MEDIA, "server_id = ?", arrayOf(serverId))
            if (fts5Available) {
                runCatching {
                    db.execSQL("DELETE FROM $TABLE_MEDIA_FTS WHERE id NOT IN (SELECT id FROM $TABLE_MEDIA)")
                }
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    private fun RecentFileRecord.toContentValues(): ContentValues = ContentValues(9).apply {
        put("id", id)
        put("server_id", serverId)
        put("server_name", serverName)
        put("share_name", shareName)
        put("path", path)
        put("name", name)
        put("size", size)
        put("last_modified", lastModifiedMillis)
        put("visited_at", visitedAt)
    }

    private fun Cursor.toRecords(): List<RecentFileRecord> {
        val list = ArrayList<RecentFileRecord>(count.coerceAtLeast(0))
        while (moveToNext()) {
            list.add(
                RecentFileRecord(
                    id = getString(0),
                    serverId = getString(1),
                    serverName = getString(2),
                    shareName = getString(3),
                    path = getString(4),
                    name = getString(5),
                    size = getLong(6),
                    lastModifiedMillis = getLong(7),
                    visitedAt = getLong(8),
                ),
            )
        }
        return list
    }

    companion object {
        private const val DB_NAME = "qingzhou_media_index.db"
        private const val DB_VERSION = 1
        private const val TABLE_RECENT = "recent_visits"
        private const val TABLE_MEDIA = "media_index"
        private const val TABLE_MEDIA_FTS = "media_index_fts"

        private val COLUMNS = arrayOf(
            "id",
            "server_id",
            "server_name",
            "share_name",
            "path",
            "name",
            "size",
            "last_modified",
            "visited_at",
        )

        /**
         * Safely builds an FTS5 prefix-match expression from user input tokens,
         * escaping quotes and stripping FTS5 operator metacharacters.
         */
        internal fun buildFtsQuery(rawQuery: String): String {
            val tokens = rawQuery
                .trim()
                .split(Regex("\\s+"))
                .map { it.replace(Regex("[\"*:^()\\[\\]{}-]"), "").trim() }
                .filter { it.isNotEmpty() }
            if (tokens.isEmpty()) return ""
            return tokens.joinToString(" AND ") { "\"$it\"*" }
        }
    }
}
