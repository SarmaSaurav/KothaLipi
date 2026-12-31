package com.axomiya.tinyasr.data

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class TranscriptSource(val code: String) {
    MIC("mic"),
    FILE("file");

    companion object {
        fun fromCode(code: String?): TranscriptSource =
            if (code == FILE.code) FILE else MIC
    }
}

data class TranscriptRecord(
    val id: Long,
    val title: String,
    val text: String,
    val source: TranscriptSource,
    val durationMs: Long,
    val srtContent: String?,
    val createdAt: Long,
    val updatedAt: Long,
)

/**
 * Lightweight, zero-dependency local SQLite history store for Assamese transcripts.
 * Keeps APK lean and F-Droid builds completely free of extra annotation processors.
 */
class TranscriptStore(context: Context) : SQLiteOpenHelper(
    context.applicationContext,
    DB_NAME,
    null,
    DB_VERSION,
) {
    private val _records = MutableStateFlow<List<TranscriptRecord>>(emptyList())
    val records: StateFlow<List<TranscriptRecord>> = _records.asStateFlow()

    init {
        refresh()
    }

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE $TABLE_NAME (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                title TEXT NOT NULL,
                text TEXT NOT NULL,
                source TEXT NOT NULL,
                duration_ms INTEGER NOT NULL DEFAULT 0,
                srt_content TEXT,
                created_at INTEGER NOT NULL,
                updated_at INTEGER NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL("CREATE INDEX idx_transcripts_updated ON $TABLE_NAME(updated_at DESC)")
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        // Schema v1; future migrations go here.
    }

    @Synchronized
    fun refresh(query: String = "") {
        val trimmed = query.trim()
        val list = mutableListOf<TranscriptRecord>()
        val db = readableDatabase
        val cursor = if (trimmed.isEmpty()) {
            db.query(
                TABLE_NAME,
                null,
                null,
                null,
                null,
                null,
                "updated_at DESC",
            )
        } else {
            val pattern = "%$trimmed%"
            db.query(
                TABLE_NAME,
                null,
                "title LIKE ? OR text LIKE ?",
                arrayOf(pattern, pattern),
                null,
                null,
                "updated_at DESC",
            )
        }
        cursor.use { c ->
            val idIdx = c.getColumnIndexOrThrow("id")
            val titleIdx = c.getColumnIndexOrThrow("title")
            val textIdx = c.getColumnIndexOrThrow("text")
            val sourceIdx = c.getColumnIndexOrThrow("source")
            val durIdx = c.getColumnIndexOrThrow("duration_ms")
            val srtIdx = c.getColumnIndexOrThrow("srt_content")
            val createdIdx = c.getColumnIndexOrThrow("created_at")
            val updatedIdx = c.getColumnIndexOrThrow("updated_at")
            while (c.moveToNext()) {
                list.add(
                    TranscriptRecord(
                        id = c.getLong(idIdx),
                        title = c.getString(titleIdx),
                        text = c.getString(textIdx),
                        source = TranscriptSource.fromCode(c.getString(sourceIdx)),
                        durationMs = c.getLong(durIdx),
                        srtContent = if (c.isNull(srtIdx)) null else c.getString(srtIdx),
                        createdAt = c.getLong(createdIdx),
                        updatedAt = c.getLong(updatedIdx),
                    )
                )
            }
        }
        _records.value = list
    }

    @Synchronized
    fun save(
        title: String,
        text: String,
        source: TranscriptSource,
        durationMs: Long = 0L,
        srtContent: String? = null,
    ): Long {
        val now = System.currentTimeMillis()
        val safeTitle = title.trim().ifEmpty { deriveTitle(text) }
        val values = ContentValues().apply {
            put("title", safeTitle)
            put("text", text)
            put("source", source.code)
            put("duration_ms", durationMs.coerceAtLeast(0L))
            if (srtContent != null) put("srt_content", srtContent) else putNull("srt_content")
            put("created_at", now)
            put("updated_at", now)
        }
        val id = writableDatabase.insert(TABLE_NAME, null, values)
        refresh()
        return id
    }

    @Synchronized
    fun update(id: Long, title: String, text: String) {
        val values = ContentValues().apply {
            put("title", title.trim().ifEmpty { deriveTitle(text) })
            put("text", text)
            put("updated_at", System.currentTimeMillis())
        }
        writableDatabase.update(TABLE_NAME, values, "id = ?", arrayOf(id.toString()))
        refresh()
    }

    @Synchronized
    fun restore(record: TranscriptRecord): Long {
        val values = ContentValues().apply {
            put("title", record.title)
            put("text", record.text)
            put("source", record.source.code)
            put("duration_ms", record.durationMs)
            if (record.srtContent != null) put("srt_content", record.srtContent) else putNull("srt_content")
            put("created_at", record.createdAt)
            put("updated_at", record.updatedAt)
        }
        val id = writableDatabase.insert(TABLE_NAME, null, values)
        refresh()
        return id
    }

    @Synchronized
    fun delete(id: Long) {
        writableDatabase.delete(TABLE_NAME, "id = ?", arrayOf(id.toString()))
        refresh()
    }

    companion object {
        private const val DB_NAME = "axomiya_transcripts.db"
        private const val DB_VERSION = 1
        private const val TABLE_NAME = "transcripts"

        fun deriveTitle(text: String): String {
            val firstLine = text.lineSequence().firstOrNull { it.isNotBlank() }?.trim().orEmpty()
            if (firstLine.isEmpty()) return "Untitled"
            return if (firstLine.length <= 42) firstLine else firstLine.take(40).trimEnd() + "…"
        }
    }
}
