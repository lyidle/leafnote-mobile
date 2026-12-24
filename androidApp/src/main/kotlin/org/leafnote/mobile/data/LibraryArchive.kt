package org.leafnote.mobile.data

import android.database.sqlite.SQLiteDatabase
import android.util.JsonWriter
import java.io.OutputStream
import java.io.OutputStreamWriter
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/** Write only a deliberate content projection, never a copy of the device database. */
internal class LibraryArchive(private val output: ZipOutputStream) {
    fun text(path: String, body: String) {
        output.putNextEntry(ZipEntry(path))
        output.write(body.toByteArray(Charsets.UTF_8))
        output.closeEntry()
    }

    fun manifest(db: SQLiteDatabase, product: String, content: JsonWriter.() -> Unit) {
        output.putNextEntry(ZipEntry("library.json"))
        val json = JsonWriter(OutputStreamWriter(output, Charsets.UTF_8))
        json.beginObject()
        json.name("format").value("$product.library")
        json.name("version").value(1)
        json
            .name("libraryId")
            .value(
                db.compileStatement("SELECT id FROM library_identity").use {
                    it.simpleQueryForString()
                }
            )
        json
            .name("revision")
            .value(
                db.compileStatement("SELECT COALESCE(MAX(revision),0) FROM changes").use {
                    it.simpleQueryForLong()
                }
            )
        json.content()
        json.endObject()
        json.flush()
        output.closeEntry()
    }
}

internal inline fun writeArchive(output: OutputStream, content: LibraryArchive.() -> Unit) {
    ZipOutputStream(output.buffered()).use { zip ->
        zip.setLevel(3)
        LibraryArchive(zip).content()
    }
}
