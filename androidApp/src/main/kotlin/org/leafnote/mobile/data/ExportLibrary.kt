package org.leafnote.mobile.data

import java.io.OutputStream
import org.leafnote.mobile.core.ExportNames

/** The Markdown files work on their own. The index preserves identity and order across devices. */
fun Notebook.exportLibrary(output: OutputStream): Int = readableDatabase.atomic {
    data class Document(
        val uid: String,
        val title: String,
        val folder: String?,
        val file: String,
        val modified: Long,
        val pinned: Boolean,
    )
    val groups = linkedMapOf<String, String>()
    rawQuery("SELECT uid,name FROM groups_local ORDER BY name COLLATE NOCASE", null).use {
        while (it.moveToNext()) groups[it.getString(0)] = it.getString(1)
    }
    val documents = mutableListOf<Document>()
    val filenames = mutableMapOf<String?, ExportNames>()
    filenames[null] = ExportNames().apply { reserve(groups.values) }
    val db = this
    writeArchive(output) {
        db.rawQuery(
                """SELECT id,uid,title,group_id,modified,pinned FROM notes
               WHERE deleted=0 ORDER BY pinned DESC,modified DESC,id DESC""",
                null,
            )
            .use { rows ->
                while (rows.moveToNext()) {
                    val group: String? = rows.getString(3)
                    val filename =
                        filenames
                            .getOrPut(group) { ExportNames() }
                            .take(
                                java.text.Normalizer.normalize(
                                    rows.getString(2),
                                    java.text.Normalizer.Form.NFC,
                                ),
                                "md",
                            )
                    val path = "笔记/" + (groups[group]?.let { "$it/" } ?: "") + filename
                    text(path, this@exportLibrary.read(rows.getLong(0)))
                    documents.add(
                        Document(
                            rows.getString(1),
                            rows.getString(2),
                            group,
                            path,
                            rows.getLong(4),
                            rows.getInt(5) == 1,
                        )
                    )
                }
            }
        manifest(db, "leafnote") {
            name("folders").beginArray()
            groups.forEach { (id, label) ->
                beginObject()
                name("id").value(id)
                name("name").value(label)
                endObject()
            }
            endArray()
            name("notes").beginArray()
            for (doc in documents) {
                beginObject()
                name("id").value(doc.uid)
                name("title").value(doc.title)
                name("folderId").value(doc.folder)
                name("modifiedAt").value(doc.modified)
                name("pinned").value(doc.pinned)
                name("file").value(doc.file)
                endObject()
            }
            endArray()
        }
    }
    documents.size
}
