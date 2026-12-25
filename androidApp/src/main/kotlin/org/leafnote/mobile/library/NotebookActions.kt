package org.leafnote.mobile.library

import android.database.sqlite.SQLiteConstraintException
import androidx.compose.runtime.*
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.*
import org.leafnote.mobile.data.*

internal class NotebookActions(
    private val db: Notebook,
    private val writes: Mutex,
    private val tasks: CoroutineScope,
    private val selected: () -> String,
    private val refresh: (String?) -> Unit,
    private val notice: (String) -> Unit,
) {
    var changing by mutableStateOf(false)
        private set

    fun pin(e: Entry) = modify { db.pin(e) }

    fun duplicate(e: Entry) = modify("已创建副本") { db.copy(e.id, e.groupId) }

    fun move(ids: Collection<Long>, folder: String?) = modify("笔记已移动") { db.move(ids, folder) }

    fun delete(ids: Collection<Long>) = modify("已永久删除") { db.delete(ids) }

    fun rename(folder: NotebookGroup?, label: String, moving: List<Long>?) {
        var target: String? = null
        modify(after = { if (folder == null) target else null }) {
            target =
                db.writableDatabase.atomic {
                    db.saveGroup(folder?.id, label).also { if (moving != null) db.move(moving, it) }
                }
        }
    }

    fun remove(folder: NotebookGroup) =
        modify("分组已删除，笔记已保留", { if (selected() == folder.id) ALL_NOTES else null }) {
            db.removeGroup(folder.id)
        }

    private fun modify(done: String? = null, after: () -> String? = { null }, change: () -> Unit) {
        if (changing) return
        changing = true
        tasks.launch {
            try {
                writes.withLock { withContext(Dispatchers.IO) { change() } }
                refresh(after())
                if (done != null) notice(done)
            } catch (e: CancellationException) {
                throw e
            } catch (_: SQLiteConstraintException) {
                notice("分组名称已存在或分组已更改")
            } catch (_: Exception) {
                notice("无法更改笔记库")
            } finally {
                changing = false
            }
        }
    }
}
