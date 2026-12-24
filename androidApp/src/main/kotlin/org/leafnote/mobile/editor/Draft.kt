package org.leafnote.mobile

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.*
import androidx.compose.ui.text.TextRange
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.leafnote.mobile.core.NoteFiles

class Draft(val id: Long?, raw: String, val newGroup: String? = null) {
    // Keep a new, untouched editor local. A first successful write establishes its row exactly
    // once.
    private var row = id
    val state = TextFieldState(NoteFiles.editable(raw), TextRange(0))
    var saved = raw
        private set

    var status by mutableStateOf(if (id == null) "新笔记" else "已保存")
        private set

    fun text() = state.text.toString()

    suspend fun watch(commit: suspend () -> Unit) {
        val original = state.text
        var initial = true
        snapshotFlow { state.text }
            .collectLatest { latest ->
                // Only the timer may be cancelled. An undo during a write must still
                // schedule a new commit, even if it restores the original text.
                if (
                    initial && latest == original && latest.toString() == NoteFiles.editable(saved)
                ) {
                    initial = false
                    return@collectLatest
                }
                initial = false
                status = "编辑中"
                delay(450)
                commit()
            }
    }

    suspend fun persist(writes: Mutex, write: (Long?, String) -> Long): Boolean =
        withContext(NonCancellable) {
            writes.withLock {
                val snapshot = text()
                val previous = saved
                try {
                    saved =
                        withContext(Dispatchers.IO) {
                            val raw = NoteFiles.merge(previous, snapshot)
                            if (raw != previous && (row != null || raw.isNotBlank()))
                                row = write(row, raw)
                            raw
                        }
                    status =
                        when {
                            text() != snapshot -> "编辑中"
                            row == null -> "新笔记"
                            else -> "已保存"
                        }
                    true
                } catch (_: Exception) {
                    status = "保存失败"
                    false
                }
            }
        }
}
