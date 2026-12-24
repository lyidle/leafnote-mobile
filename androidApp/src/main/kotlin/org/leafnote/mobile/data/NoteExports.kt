package org.leafnote.mobile.data

import android.content.ContentResolver
import android.net.Uri
import androidx.compose.runtime.*
import kotlinx.coroutines.*

internal class NoteExports(
    private val db: Notebook,
    private val resolver: ContentResolver,
    private val tasks: CoroutineScope,
    private val notice: (String) -> Unit,
) {
    var exportingLibrary by mutableStateOf(false)
        private set

    var markdown: String? = null

    fun export(uri: Uri) {
        val raw = markdown ?: return
        markdown = null
        save(uri) {
            it.write(raw.encodeToByteArray())
            "已导出 Markdown"
        }
    }

    fun archive(uri: Uri) {
        if (exportingLibrary) return
        exportingLibrary = true
        save(uri, library = true) { "已导出 ${db.exportLibrary(it)} 篇 Markdown 笔记" }
    }

    private fun save(uri: Uri, library: Boolean = false, write: (java.io.OutputStream) -> String) {
        tasks.launch {
            try {
                val done =
                    withContext(Dispatchers.IO) {
                        requireNotNull(resolver.openOutputStream(uri, "wt")).use(write)
                    }
                notice(done)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                notice("导出失败，请检查可用空间和文件权限")
            } finally {
                if (library) exportingLibrary = false
            }
        }
    }
}
