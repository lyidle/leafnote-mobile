package org.leafnote.mobile.data

import android.app.Activity
import android.app.Instrumentation
import android.database.sqlite.SQLiteDatabase
import android.os.Bundle
import java.io.*
import java.util.UUID
import java.util.zip.ZipInputStream
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.sync.Mutex
import org.json.JSONObject
import org.leafnote.mobile.Draft
import org.leafnote.mobile.core.*

/** Run with android-qa on the isolated development emulator, never against the user's library. */
class LibraryChecks : Instrumentation() {
    override fun onCreate(arguments: Bundle?) {
        super.onCreate(arguments)
        start()
    }

    private fun <T> withDatabase(name: String, block: (Notebook) -> T): T {
        val db = Notebook(targetContext, name)
        try {
            return block(db)
        } finally {
            db.close()
        }
    }

    override fun onStart() {
        val name = "check-${UUID.randomUUID()}.db"
        val results = Bundle()
        val outcome = runCatching {
            check(targetContext.packageName.endsWith(".dev"))
            verifyUpgrade()
            withDatabase(name) { db -> verify(db) }
            withDatabase(name) { db ->
                check(db.readableDatabase.value("PRAGMA integrity_check") == "ok")
                db.readableDatabase.rawQuery("PRAGMA foreign_key_check", null).use {
                    check(!it.moveToFirst())
                }
                check(
                    db.readableDatabase
                        .value("SELECT count(*) FROM changes WHERE removed=1")
                        .toInt() > 0
                )
            }
            check(targetContext.deleteDatabase(name))
        }
        results.putString(
            "library_checks",
            outcome.exceptionOrNull()?.stackTraceToString()?.take(2000) ?: "passed",
        )
        finish(if (outcome.isSuccess) Activity.RESULT_OK else Activity.RESULT_CANCELED, results)
    }

    private fun SQLiteDatabase.value(sql: String) =
        compileStatement(sql).use { it.simpleQueryForString() }

    private fun archive(db: Notebook): Pair<JSONObject, Map<String, String>> {
        val bytes = ByteArrayOutputStream()
        db.exportLibrary(bytes)
        val parts = linkedMapOf<String, String>()
        ZipInputStream(ByteArrayInputStream(bytes.toByteArray())).use { zip ->
            while (true) {
                val part = zip.nextEntry ?: break
                check(!part.name.startsWith("/") && ".." !in part.name.split('/'))
                check(parts.put(part.name, zip.readBytes().decodeToString()) == null)
            }
        }
        val manifest = JSONObject(parts.getValue("library.json"))
        check(manifest.getString("format") == "leafnote.library" && manifest.getInt("version") == 1)
        val sql = db.readableDatabase
        check(manifest.getString("libraryId") == sql.value("SELECT id FROM library_identity"))
        check(
            manifest.getLong("revision") == sql.value("SELECT MAX(revision) FROM changes").toLong()
        )
        return manifest to parts
    }

    private fun checkMultipleFiles(db: Notebook) = runBlocking {
        val folder = db.saveGroup(null, "收集")
        val summary =
            db.importFiles(listOf("A", "B", "C", "D"), folder) {
                when (it) {
                    "B" -> throw IOException("No access")
                    "C" -> "invalid\u0000character"
                    else -> "# " + it
                }
            }
        check(summary == ImportSummary(2, 2, false))
        val draft = Draft(null, "", folder)
        val mutex = Mutex()
        suspend fun flush() =
            draft.persist(mutex) { id, raw ->
                if (id == null) db.create(raw, draft.newGroup)
                else {
                    db.write(id, raw)
                    id
                }
            }
        check(flush())
        check(db.shelf(folder, "", NoteOrder.Title).rows.size == 2)
        draft.state.edit { replace(0, 0, "new") }
        check(flush())
        draft.state.edit { replace(3, 3, " note") }
        check(flush())
        check(db.shelf(folder, "", NoteOrder.Title).rows.size == 3)
        check(db.shelf(folder, "new note", NoteOrder.Latest).rows.size == 1)
    }

    private fun verifyUpgrade() {
        val name = "upgrade-${UUID.randomUUID()}.db"
        // Reproduce the previous on-disk columns with both live and removed rows.
        val before =
            withDatabase(name) { db ->
                val folder = db.saveGroup(null, "原分组")
                db.create("原笔记", folder)
                db.create("已移除", null)
                val sql = db.writableDatabase
                sql.execSQL("ALTER TABLE notes ADD COLUMN deleted INTEGER NOT NULL DEFAULT 0")
                sql.execSQL("UPDATE notes SET deleted=2 WHERE id=2")
                sql.version = 2
                sql.value("SELECT id FROM library_identity") to
                    sql.value("SELECT uid FROM notes WHERE id=1")
            }
        // An unknown marker must abort the entire upgrade without removing any rows.
        check(runCatching { withDatabase(name) { it.readableDatabase } }.isFailure)
        targetContext.openOrCreateDatabase(name, 0, null).use { sql ->
            check(sql.version == 2 && sql.value("SELECT count(*) FROM notes") == "2")
            sql.execSQL("UPDATE notes SET deleted=1 WHERE id=2")
        }
        var revision = ""
        repeat(2) {
            withDatabase(name) { db ->
                val sql = db.readableDatabase
                val row = db.shelf(ALL_NOTES, "", NoteOrder.Latest).rows.single()
                check(row.id == 1L && row.group == "原分组" && db.read(row.id) == "原笔记")
                check(sql.value("SELECT id FROM library_identity") == before.first)
                check(sql.value("SELECT uid FROM notes") == before.second)
                check(sql.value("SELECT count(*) FROM changes WHERE removed=1") == "1")
                sql.rawQuery("PRAGMA table_info(notes)", null).use { columns ->
                    while (columns.moveToNext()) check(columns.getString(1) != "deleted")
                }
                val current = sql.value("SELECT max(revision) FROM changes")
                if (it == 0) revision = current else check(current == revision)
            }
        }
        check(targetContext.deleteDatabase(name))
    }

    private fun verify(db: Notebook) {
        val sql = db.writableDatabase
        val id = db.create("删除样本", null)
        check(archive(db).first.getJSONArray("notes").length() == 1)
        val uid = sql.value("SELECT uid FROM notes WHERE id=$id")
        val folder = db.saveGroup(null, "第一组")
        val raw = "# 文档\r\n- [x] 任务\r\n" + "🎵".repeat(66000) + "\r\n**结束**"
        db.write(id, raw)
        check(db.read(id) == raw)
        db.move(listOf(id), folder)
        db.saveGroup(folder, "第二组")
        val note = db.shelf(folder, "结束", NoteOrder.Title).rows.single()
        check(note.group == "第二组")
        db.pin(note)
        val copy = db.copy(id, folder)
        val extra = db.create("# 额外", null)
        val removed = db.create("不应出现", null)
        val removedUid = sql.value("SELECT uid FROM notes WHERE id=$removed")
        db.delete(listOf(removed))
        check(runCatching { db.read(removed) }.isFailure)
        check(sql.value("SELECT removed FROM changes WHERE uid='$removedUid'") == "1")
        val original = sql.value("SELECT max(revision) FROM changes")
        check(runCatching { db.move(listOf(id, Long.MAX_VALUE), null) }.isFailure)
        check(sql.value("SELECT max(revision) FROM changes") == original)
        val (manifest, parts) = archive(db)
        val rows = manifest.getJSONArray("notes")
        check(rows.length() == 3 && parts.size == 4)
        val first = rows.getJSONObject(0)
        check(first.getString("id") == uid && first.getBoolean("pinned"))
        check(first.getString("folderId") == folder)
        check(parts.getValue(first.getString("file")) == raw)
        check(parts.values.none { it.contains("不应出现") })
        check(parts.values.count { it == raw } == 2)
        check(runCatching { db.delete(listOf(extra, removed)) }.isFailure)
        check(sql.value("SELECT max(revision) FROM changes") == original)
        check(db.read(extra) == "# 额外")
        db.delete(listOf(extra, copy))
        db.removeGroup(folder)
        check(db.shelf(UNGROUPED, "", NoteOrder.Latest).rows.single().id == id)
        check(sql.value("SELECT uid FROM notes WHERE id=$id") == uid)
        check(sql.value("SELECT count(*) FROM changes WHERE removed=1") == "4")
        check(sql.value("SELECT count(*) FROM changes WHERE kind='note'") == "4")
        check(db.create("新笔记", null) > removed)
        checkMultipleFiles(db)
    }
}
