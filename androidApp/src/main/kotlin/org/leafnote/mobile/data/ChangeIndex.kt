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
    fun install(db: SQLiteDatabase, table: String) =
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
            execSQL("ALTER TABLE $table ADD COLUMN uid TEXT")
            // Assign identities once to the in-development library. Local row IDs and URIs may
            // change.
            execSQL(
                """UPDATE $table SET uid=lower(hex(randomblob(4))||'-'||hex(randomblob(2))||'-4'||
               substr(hex(randomblob(2)),2)||'-'||substr('89ab',1+(random() & 3),1)||
               substr(hex(randomblob(2)),2)||'-'||hex(randomblob(6)))"""
            )
            execSQL("CREATE UNIQUE INDEX identity_$table ON $table(uid)")
            execSQL(
                """CREATE TRIGGER ${table}_require_id BEFORE INSERT ON $table WHEN NEW.uid IS NULL
               BEGIN SELECT RAISE(ABORT, 'Missing identity'); END"""
            )
            execSQL(
                """CREATE TRIGGER ${table}_immutable BEFORE UPDATE OF uid ON $table
               BEGIN SELECT RAISE(ABORT, 'Immutable identity'); END"""
            )
        }

    private const val time = "CAST((julianday('now')-2440587.5)*86400000 AS INTEGER)"

    // Names and expressions come exclusively from schema declarations below.
    fun track(db: SQLiteDatabase, table: String, kind: String) =
        with(db) {
            execSQL(
                "INSERT INTO changes(kind,uid,changed,removed) SELECT '$kind',uid,$time,0 FROM $table"
            )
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
