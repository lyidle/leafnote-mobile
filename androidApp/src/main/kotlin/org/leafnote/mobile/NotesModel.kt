package org.leafnote.mobile

import android.app.Application
import android.net.Uri
import androidx.compose.runtime.*
import androidx.lifecycle.*
import java.time.*
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.leafnote.mobile.core.*
import org.leafnote.mobile.data.*

enum class Page {
    Shelf,
    Document,
    Settings,
    Plugins,
    License,
}

class NotesModel(app: Application) : AndroidViewModel(app) {
    private val db = Notebook(app)
    private val resolver = app.contentResolver
    private val writes = Mutex()
    private var filterJob: Job? = null
    private var auto: Job? = null
    var page by mutableStateOf(Page.Shelf)
    var draft by mutableStateOf<Draft?>(null)
        private set

    var rows by mutableStateOf<List<Entry>>(emptyList())
        private set

    var searching by mutableStateOf(false)
    var query by mutableStateOf("")
        private set

    var trash by mutableStateOf(false)
        private set

    var loading by mutableStateOf(true)
        private set

    var opening by mutableStateOf(false)
        private set

    var message by mutableStateOf<String?>(null)
    var exporting: String? = null

    init {
        search("")
    }

    fun search(q: String, deleted: Boolean = trash) {
        val changed = query != q
        query = q
        if (trash != deleted) {
            rows = emptyList()
            loading = true
        }
        trash = deleted
        filterJob?.cancel()
        filterJob = viewModelScope.launch {
            if (changed) delay(150)
            try {
                rows = withContext(Dispatchers.IO) { db.list(deleted, q) }
                loading = false
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                loading = false
                message = "无法读取笔记库"
            }
        }
    }

    fun blank() = create("")

    fun from(plugin: Plugin) {
        val now = LocalDateTime.now()
        create(
            renderTemplate(
                plugin.content,
                now.toLocalDate().toString(),
                now.format(DateTimeFormatter.ofPattern("HH:mm")),
            )
        )
    }

    private fun create(body: String) = openDocument { Draft(db.create(body), body) }

    fun import(uri: Uri) = openDocument {
        val body = resolver.readTextFile(uri, NOTE_LIMIT)
        Draft(db.create(body), body)
    }

    fun edit(e: Entry) = openDocument(created = false) { Draft(e.id, db.read(e.id)) }

    private fun openDocument(created: Boolean = true, read: () -> Draft) {
        if (opening) return
        opening = true
        viewModelScope.launch {
            try {
                val note = withContext(Dispatchers.IO) { read() }
                if (created) {
                    searching = false
                    search("", false)
                }
                draft = note
                page = Page.Document
                auto?.cancel()
                auto = launch { note.watch { persist(note) } }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                message = "无法打开笔记，请检查文件权限、UTF-8 编码和 2 MiB 大小限制"
            } finally {
                opening = false
            }
        }
    }

    private suspend fun persist(note: Draft): Boolean =
        note.persist(writes, db::write).also { saved ->
            if (!saved) message = "保存失败，请检查空间或导出副本"
        }

    fun flush(leave: Boolean = false) {
        val note = draft ?: return
        viewModelScope.launch(start = CoroutineStart.UNDISPATCHED) {
            val before = note.text()
            if (persist(note) && leave && note === draft && before == note.text()) {
                auto?.cancel()
                draft = null
                page = Page.Shelf
                search(query)
            }
        }
    }

    fun export(uri: Uri) {
        val raw = exporting ?: return
        exporting = null
        viewModelScope.launch {
            message =
                try {
                    withContext(Dispatchers.IO) {
                        requireNotNull(resolver.openOutputStream(uri, "wt")).use {
                            it.write(raw.encodeToByteArray())
                        }
                    }
                    "已导出 Markdown"
                } catch (_: Exception) {
                    "无法导出，请检查目标位置"
                }
        }
    }

    fun pin(e: Entry) = modify { db.pin(e) }

    fun move(e: Entry) {
        val remove = !trash
        modify { db.trash(e, remove) }
    }

    fun delete(e: Entry) = modify { db.delete(e) }

    private fun modify(change: () -> Unit) {
        viewModelScope.launch {
            try {
                writes.withLock { withContext(Dispatchers.IO) { change() } }
                search(query)
            } catch (_: Exception) {
                message = "无法更改这篇笔记"
            }
        }
    }
}
