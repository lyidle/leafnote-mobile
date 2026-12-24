package org.leafnote.mobile.data

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import org.leafnote.mobile.core.NoteFiles

class Notebook(context: Context, databaseName: String = "notes.db") :
    SQLiteOpenHelper(context, databaseName, null, 2) {
    override fun onConfigure(db: SQLiteDatabase) = db.setForeignKeyConstraintsEnabled(true)

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """CREATE TABLE notes (
            id INTEGER PRIMARY KEY, title TEXT NOT NULL, body TEXT NOT NULL,
            modified INTEGER NOT NULL, pinned INTEGER NOT NULL DEFAULT 0, deleted INTEGER NOT NULL DEFAULT 0
        )"""
        )
        db.execSQL("CREATE INDEX shelf ON notes(deleted,pinned DESC,modified DESC)")
        createShelf(db)
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) = createShelf(db)

    private fun createShelf(db: SQLiteDatabase) =
        with(db) {
            execSQL(
                "CREATE TABLE groups_local(uid TEXT PRIMARY KEY NOT NULL, name TEXT UNIQUE COLLATE NOCASE NOT NULL)"
            )
            execSQL(
                "ALTER TABLE notes ADD COLUMN group_id TEXT REFERENCES groups_local(uid) ON DELETE SET NULL"
            )
            execSQL("CREATE INDEX by_group ON notes(group_id,deleted,pinned DESC,modified DESC)")
            ChangeIndex.install(this, "notes")
            ChangeIndex.track(this, "notes", "note")
            ChangeIndex.track(this, "groups_local", "folder")
        }

    fun read(id: Long): String = readBody(readableDatabase, id)

    private fun readBody(db: SQLiteDatabase, id: Long): String {
        // Keep every cursor row well below the Android cursor window size.
        val data = StringBuilder()
        var at = 1L
        while (true) {
            val piece =
                db.compileStatement(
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

    fun create(body: String, group: String?): Long =
        writableDatabase.insertOrThrow(
            "notes",
            null,
            values(body).apply {
                put("uid", newIdentity())
                put("group_id", group)
            },
        )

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

    fun copy(id: Long, group: String?) = writableDatabase.atomic {
        create(readBody(this, id), group)
    }

    fun pin(e: Entry) =
        update(listOf(e.id), ContentValues().apply { put("pinned", if (e.pinned) 0 else 1) })

    fun move(ids: Collection<Long>, group: String?) =
        update(ids, ContentValues().apply { put("group_id", group) })

    fun trash(ids: Collection<Long>, deleted: Boolean) =
        update(ids, ContentValues().apply { put("deleted", if (deleted) 1 else 0) })

    private fun update(ids: Collection<Long>, fields: ContentValues) = writableDatabase.atomic {
        for (id in ids) check(update("notes", fields, "id=?", arrayOf(id.toString())) == 1)
    }

    fun delete(ids: Collection<Long>) = writableDatabase.atomic {
        for (id in ids) check(delete("notes", "id=? AND deleted=1", arrayOf(id.toString())) == 1)
    }
}
