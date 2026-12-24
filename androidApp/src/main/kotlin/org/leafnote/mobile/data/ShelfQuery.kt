package org.leafnote.mobile.data

import android.content.ContentValues
import org.leafnote.mobile.core.CollectionRules

data class Entry(
    val id: Long,
    val title: String,
    val snippet: String,
    val modified: Long,
    val pinned: Boolean,
    val groupId: String?,
    val group: String?,
)

data class NotebookGroup(val id: String, val name: String, val count: Int)

enum class NoteOrder(val label: String, internal val clause: String) {
    Latest("修改时间", "n.modified DESC"),
    Title("标题", "n.title COLLATE NOCASE"),
    Oldest("最早修改", "n.modified"),
}

const val ALL_NOTES = "all"
const val UNGROUPED = "none"
const val TRASH = "trash"

data class ShelfData(
    val rows: List<Entry> = emptyList(),
    val groups: List<NotebookGroup> = emptyList(),
) {
    fun name(id: String) = groups.find { it.id == id }?.name ?: "全部笔记"
}

fun Notebook.shelf(scope: String, filter: String, order: NoteOrder): ShelfData {
    val db = readableDatabase
    val groups = buildList {
        db.rawQuery(
                """SELECT count(*),coalesce(sum(deleted),0),
               coalesce(sum(CASE WHEN deleted=0 AND group_id IS NULL THEN 1 ELSE 0 END),0) FROM notes""",
                null,
            )
            .use {
                check(it.moveToFirst())
                add(NotebookGroup(ALL_NOTES, "全部笔记", it.getInt(0) - it.getInt(1)))
                add(NotebookGroup(UNGROUPED, "未分类", it.getInt(2)))
                add(NotebookGroup(TRASH, "回收站", it.getInt(1)))
            }
        db.rawQuery(
                """SELECT g.uid,g.name,count(n.id) FROM groups_local g
                LEFT JOIN notes n ON g.uid=n.group_id AND n.deleted=0
                GROUP BY g.uid ORDER BY g.name COLLATE NOCASE""",
                null,
            )
            .use {
                while (it.moveToNext()) add(
                    NotebookGroup(it.getString(0), it.getString(1), it.getInt(2))
                )
            }
    }
    val query = filter.trim().take(160)
    val args = mutableListOf(if (scope == TRASH) "1" else "0")
    val condition = buildString {
        when (scope) {
            UNGROUPED -> append(" AND n.group_id IS NULL")
            ALL_NOTES,
            TRASH -> Unit
            else -> {
                append(" AND n.group_id=?")
                args.add(scope)
            }
        }
        if (query.isNotBlank()) {
            append(" AND instr(lower(n.body),lower(?)) > 0")
            args.add(query)
        }
    }
    val rows =
        db.rawQuery(
                """SELECT n.id,n.title,substr(n.body,1,160),n.modified,n.pinned,n.group_id,g.name FROM notes n
           LEFT JOIN groups_local g ON g.uid=n.group_id WHERE n.deleted=?$condition
           ORDER BY n.pinned DESC,${order.clause},n.id DESC""",
                args.toTypedArray(),
            )
            .use { cursor ->
                buildList {
                    while (cursor.moveToNext()) {
                        val title = cursor.getString(1)
                        add(
                            Entry(
                                cursor.getLong(0),
                                title,
                                noteSummary(cursor.getString(2), title),
                                cursor.getLong(3),
                                cursor.getInt(4) != 0,
                                cursor.getString(5),
                                cursor.getString(6),
                            )
                        )
                    }
                }
            }
    return ShelfData(rows, groups)
}

fun Notebook.saveGroup(id: String?, name: String): String {
    val fields = ContentValues().apply { put("name", requireNotNull(CollectionRules.name(name))) }
    val uid = id ?: newIdentity()
    if (id == null) {
        fields.put("uid", uid)
        writableDatabase.insertOrThrow("groups_local", null, fields)
    } else {
        check(writableDatabase.update("groups_local", fields, "uid=?", arrayOf(id)) == 1)
    }
    return uid
}

fun Notebook.removeGroup(id: String) {
    check(writableDatabase.delete("groups_local", "uid=?", arrayOf(id)) == 1)
}
