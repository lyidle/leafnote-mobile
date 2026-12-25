package org.leafnote.mobile.data

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import org.leafnote.mobile.core.NoteFiles

class Notebook(context: Context, databaseName: String = "notes.db") :
    SQLiteOpenHelper(context, databaseName, null, 3) {
    override fun onConfigure(db: SQLiteDatabase) = db.setForeignKeyConstraintsEnabled(true)

    override fun onCreate(db: SQLiteDatabase) {
        ChangeIndex.install(db)
        db.execSQL(
            "CREATE TABLE groups_local(uid TEXT PRIMARY KEY NOT NULL, name TEXT UNIQUE COLLATE NOCASE NOT NULL)"
        )
        ChangeIndex.track(db, "groups_local", "folder")
        createNotes(db)
        indexNotes(db)
    }

    // SQLiteOpenHelper runs the upgrade in a transaction. Keep the library, folders and
    // original revisions intact. The existing DELETE trigger records each removed UUID.
    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        check(oldVersion == 2 && newVersion == 3)
        db.rawQuery(
                "SELECT 1 FROM notes WHERE deleted NOT IN (0,1) OR deleted IS NULL OR uid IS NULL LIMIT 1",
                null,
            )
            .use { check(!it.moveToFirst()) }
        db.execSQL("DELETE FROM notes WHERE deleted=1")
        db.execSQL("ALTER TABLE notes RENAME TO previous_notes")
        createNotes(db)
        val columns = "id,uid,title,body,modified,pinned,group_id"
        db.execSQL("INSERT INTO notes($columns) SELECT $columns FROM previous_notes")
        db.execSQL("DROP TABLE previous_notes")
        indexNotes(db)
    }

    private fun createNotes(db: SQLiteDatabase) {
        db.execSQL(
            """CREATE TABLE notes (
            id INTEGER PRIMARY KEY AUTOINCREMENT, uid TEXT NOT NULL UNIQUE,
            title TEXT NOT NULL, body TEXT NOT NULL, modified INTEGER NOT NULL,
            pinned INTEGER NOT NULL DEFAULT 0,
            group_id TEXT REFERENCES groups_local(uid) ON DELETE SET NULL
        )"""
        )
    }

    private fun indexNotes(db: SQLiteDatabase) {
        db.execSQL("CREATE INDEX shelf ON notes(pinned DESC,modified DESC)")
        db.execSQL("CREATE INDEX by_group ON notes(group_id,pinned DESC,modified DESC)")
        db.execSQL(
            """CREATE TRIGGER notes_immutable BEFORE UPDATE OF uid ON notes
            BEGIN SELECT RAISE(ABORT, 'Immutable identity'); END"""
        )
        ChangeIndex.track(db, "notes", "note")
    }

    fun read(id: Long): String = readBody(readableDatabase, id)

    private fun readBody(db: SQLiteDatabase, id: Long): String {
        // Keep every cursor row well below the Android cursor window size.
        val data = StringBuilder()
        var at = 1L
        while (true) {
            val piece =
                db.compileStatement("SELECT substr(body,?,65536) FROM notes WHERE id=?").use {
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
                "id=?",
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

    private fun update(ids: Collection<Long>, fields: ContentValues) = writableDatabase.atomic {
        for (id in ids) check(update("notes", fields, "id=?", arrayOf(id.toString())) == 1)
    }

    fun delete(ids: Collection<Long>) = writableDatabase.atomic {
        require(ids.isNotEmpty())
        for (id in ids) check(delete("notes", "id=?", arrayOf(id.toString())) == 1)
    }
}
