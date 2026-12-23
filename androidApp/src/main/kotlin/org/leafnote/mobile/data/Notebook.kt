package org.leafnote.mobile.data

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import org.leafnote.mobile.core.NoteFiles

data class Entry(
    val id: Long,
    val title: String,
    val snippet: String,
    val modified: Long,
    val pinned: Boolean,
)

class Notebook(context: Context) : SQLiteOpenHelper(context, "notes.db", null, 1) {
    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """CREATE TABLE notes (
            id INTEGER PRIMARY KEY, title TEXT NOT NULL, body TEXT NOT NULL,
            modified INTEGER NOT NULL, pinned INTEGER NOT NULL DEFAULT 0, deleted INTEGER NOT NULL DEFAULT 0
        )"""
        )
        db.execSQL("CREATE INDEX shelf ON notes(deleted,pinned DESC,modified DESC)")
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) = error("笔记库版本不匹配")

    fun list(trash: Boolean, filter: String): List<Entry> {
        val query = filter.trim().take(160)
        val condition = if (query.isBlank()) "" else " AND instr(lower(body),lower(?)) > 0"
        val args = mutableListOf(if (trash) "1" else "0")
        if (query.isNotBlank()) args.add(query)
        return readableDatabase
            .rawQuery(
                "SELECT id,title,substr(body,1,128),modified,pinned FROM notes WHERE deleted=?$condition " +
                    "ORDER BY pinned DESC,modified DESC,id DESC",
                args.toTypedArray(),
            )
            .use { rows ->
                buildList {
                    while (rows.moveToNext()) {
                        val title = rows.getString(1)
                        val snippet =
                            NoteFiles.editable(rows.getString(2))
                                .trimStart('#', ' ', '\t', '\n')
                                .removePrefix(title)
                                .trim()
                                .replace('\n', ' ')
                        add(
                            Entry(
                                rows.getLong(0),
                                title,
                                snippet,
                                rows.getLong(3),
                                rows.getInt(4) == 1,
                            )
                        )
                    }
                }
            }
    }

    fun read(id: Long): String {
        // Keep every cursor row well below the Android cursor window size.
        val data = StringBuilder()
        var at = 1L
        while (true) {
            val piece =
                readableDatabase
                    .compileStatement(
                        "SELECT substr(body,?,65536) FROM notes WHERE id=? AND deleted=0"
                    )
                    .use {
                        it.bindLong(1, at)
                        it.bindLong(2, id)
                        it.simpleQueryForString()
                    }
            data.append(piece)
            if (piece.length < 65536) break
            at += 65536
        }
        return data.toString()
    }

    private fun values(body: String): ContentValues {
        require(NoteFiles.valid(body))
        return ContentValues().apply {
            put("body", body)
            put("title", NoteFiles.title(body))
            put("modified", System.currentTimeMillis())
        }
    }

    fun create(body: String): Long = writableDatabase.insertOrThrow("notes", null, values(body))

    fun write(id: Long, body: String) {
        check(
            writableDatabase.update(
                "notes",
                values(body),
                "id=? AND deleted=0",
                arrayOf(id.toString()),
            ) == 1
        )
    }

    fun pin(e: Entry) = mark(e, "pinned", !e.pinned)

    fun trash(e: Entry, deleted: Boolean) = mark(e, "deleted", deleted)

    private fun mark(e: Entry, field: String, enabled: Boolean) {
        val values = ContentValues().apply { put(field, if (enabled) 1 else 0) }
        check(writableDatabase.update("notes", values, "id=?", arrayOf(e.id.toString())) == 1)
    }

    fun delete(e: Entry) {
        check(writableDatabase.delete("notes", "id=? AND deleted=1", arrayOf(e.id.toString())) == 1)
    }
}
