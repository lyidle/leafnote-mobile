package org.leafnote.mobile

import android.app.Application
import android.content.Context
import android.net.Uri
import androidx.compose.runtime.*
import androidx.lifecycle.*
import java.time.*
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Mutex
import org.leafnote.mobile.core.*
import org.leafnote.mobile.data.*
import org.leafnote.mobile.library.NotebookActions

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

    private val prefs = app.getSharedPreferences("shelf", Context.MODE_PRIVATE)
    var grid by mutableStateOf(prefs.getBoolean("grid", true))
        private set

    var sort by
        mutableStateOf(
            NoteOrder.entries.find { it.name == prefs.getString("order", null) } ?: NoteOrder.Latest
        )
        private set

    var shelf by mutableStateOf(ShelfData())
        private set

    var scope by mutableStateOf(ALL_NOTES)
        private set

    val rows
        get() = shelf.rows

    val trash
        get() = scope == TRASH

    private val targetGroup
        get() = scope.takeUnless { it == ALL_NOTES || it == UNGROUPED || it == TRASH }

    var searching by mutableStateOf(false)
    var query by mutableStateOf("")
        private set

    var loading by mutableStateOf(true)
        private set

    var opening by mutableStateOf(false)
        private set

    var message by mutableStateOf<String?>(null)

    internal val exports = NoteExports(db, resolver, viewModelScope) { message = it }
    internal val actions =
        NotebookActions(
            db,
            writes,
            viewModelScope,
            selected = { scope },
            refresh = { next -> if (next != null) group(next) else search(query) },
            notice = { message = it },
        )

    init {
        // Close after pending I/O (including a non-cancellable draft commit) has finished.
        viewModelScope.coroutineContext.job.invokeOnCompletion { db.close() }
        search("")
    }

    fun changeView() {
        grid = !grid
        prefs.edit().putBoolean("grid", grid).apply()
    }

    fun order(value: NoteOrder) {
        sort = value
        prefs.edit().putString("order", value.name).apply()
        search(query)
    }

    fun group(value: String) {
        searching = false
        scope = value
        shelf = shelf.copy(rows = emptyList())
        loading = true
        search("")
    }

    fun search(q: String) {
        val term = q.take(160)
        val changed = query != term
        query = term
        val folder = scope
        val order = sort
        filterJob?.cancel()
        filterJob = viewModelScope.launch {
            if (changed && term.isNotBlank()) delay(150)
            try {
                shelf = withContext(Dispatchers.IO) { db.shelf(folder, term, order) }
                loading = false
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                loading = false
                message = "无法读取笔记库"
            }
        }
    }

    fun blank() {
        val folder = targetGroup
        openDocument { Draft(null, "", folder) }
    }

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

    private fun create(body: String) {
        val folder = targetGroup
        openDocument { Draft(db.create(body, folder), body) }
    }

    fun importFiles(uris: List<Uri>) {
        if (uris.isEmpty() || opening) return
        val folder = targetGroup
        val files = uris.distinct()
        if (files.size == 1) {
            openDocument {
                val body = resolver.readTextFile(files.first(), NOTE_LIMIT)
                Draft(db.create(body, folder), body)
            }
            return
        }
        val initialScope = scope
        opening = true
        viewModelScope.launch {
            try {
                val summary =
                    withContext(Dispatchers.IO) {
                        db.importFiles(files, folder) { resolver.readTextFile(it, NOTE_LIMIT) }
                    }
                if (summary.added > 0 && scope == initialScope) {
                    searching = false
                    if (trash) scope = ALL_NOTES
                    search("")
                } else search(query)
                message = summary.description()
            } finally {
                opening = false
            }
        }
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
                    if (trash) scope = ALL_NOTES
                    search("")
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
        note
            .persist(writes) { id, raw ->
                if (id == null) db.create(raw, note.newGroup)
                else {
                    db.write(id, raw)
                    id
                }
            }
            .also { saved ->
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
}
