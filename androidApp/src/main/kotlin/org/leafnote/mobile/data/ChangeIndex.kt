package org.leafnote.mobile.data

import android.database.sqlite.SQLiteDatabase
import java.util.UUID

internal fun newIdentity(): String = UUID.randomUUID().toString()

internal inline fun <T> SQLiteDatabase.atomic(block: SQLiteDatabase.() -> T): T {
    beginTransaction()
    try {
        val result = block()
        setTransactionSuccessful()
        return result
    } finally {
        endTransaction()
    }
}

/**
 * The cursor is local to one library. Device paths, permission grants and content never enter the
 * change index. A revision is committed with each mutation. Only the latest revision for an object
 * survives, including its deletion.
 */
internal object ChangeIndex {
    fun install(db: SQLiteDatabase) =
        with(db) {
            execSQL("CREATE TABLE library_identity (id TEXT PRIMARY KEY NOT NULL)")
            execSQL("INSERT INTO library_identity VALUES (?)", arrayOf(newIdentity()))
            execSQL(
                """CREATE TABLE changes (
                revision INTEGER PRIMARY KEY AUTOINCREMENT,
                kind TEXT NOT NULL, uid TEXT NOT NULL, changed INTEGER NOT NULL, removed INTEGER NOT NULL,
                UNIQUE(kind,uid)
            )"""
            )
        }

    private const val time = "CAST((julianday('now')-2440587.5)*86400000 AS INTEGER)"

    // Names and expressions come exclusively from schema declarations below.
    fun track(db: SQLiteDatabase, table: String, kind: String) =
        with(db) {
            // Foreign-key actions can override a nested INSERT OR REPLACE policy.
            // Replace explicitly inside the trigger so each revision also survives cascades.
            for (operation in listOf("INSERT", "UPDATE", "DELETE")) {
                val deleted = operation == "DELETE"
                val row = if (deleted) "OLD" else "NEW"
                execSQL(
                    """CREATE TRIGGER ${table}_$operation AFTER $operation ON $table BEGIN
                   DELETE FROM changes WHERE kind='$kind' AND uid=$row.uid;
                   INSERT INTO changes(kind,uid,changed,removed)
                   VALUES ('$kind', $row.uid, $time, ${if (deleted) 1 else 0}); END"""
                )
            }
        }
}
