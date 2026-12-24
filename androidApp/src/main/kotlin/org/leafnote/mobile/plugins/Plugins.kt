package org.leafnote.mobile.plugins

import android.app.Application
import android.net.Uri
import android.util.AtomicFile
import androidx.compose.runtime.*
import androidx.lifecycle.*
import java.io.InputStream
import java.net.URL
import javax.net.ssl.HttpsURLConnection
import kotlinx.coroutines.*
import org.leafnote.mobile.core.*

enum class Edit {
    Subscribe,
    Toggle,
    Remove,
}

class Plugins(app: Application) : AndroidViewModel(app) {
    private val file = AtomicFile(app.filesDir.resolve("plugins.tsv"))
    val center = PluginCenter()
    var status by mutableStateOf("")
        private set

    var busy by mutableStateOf(false)
        private set

    var revision by mutableIntStateOf(0)
        private set

    private var healthy = false

    init {
        run("无法读取插件库，已保留原文件") {
            val initial =
                withContext(Dispatchers.IO) {
                    val builtIn = readBundled()
                    val saved =
                        try {
                            file.readFully().decodeToString(throwOnInvalidSequence = true)
                        } catch (e: java.io.FileNotFoundException) {
                            if (file.baseFile.exists()) throw e else ""
                        }
                    builtIn to saved
                }
            check(center.refresh(initial.first, false) && center.restore(initial.second))
            healthy = true
        }
    }

    private fun readBundled() = getApplication<Application>().assets.open("catalog.tsv").catalog()

    fun bundled() = loadCatalog(false, "已恢复内置目录", ::readBundled)

    fun refresh() = loadCatalog(false, "已刷新社区目录", ::download)

    fun importCatalog(uri: Uri) =
        loadCatalog(true, "已读入本地目录") {
            requireNotNull(getApplication<Application>().contentResolver.openInputStream(uri))
                .catalog()
        }

    private fun loadCatalog(local: Boolean, message: String, read: () -> String) {
        if (!healthy) return
        run("目录不可用，已保留当前列表") {
            val data = withContext(Dispatchers.IO) { read() }
            check(center.refresh(data, local))
            status = message
        }
    }

    fun change(id: String, edit: Edit) {
        if (!healthy) return
        run("未保存更改，请检查版本、来源和存储空间") {
            val copy = PluginCenter()
            check(copy.restore(center.snapshot()))
            val updated = center.installed(id)
            val changed =
                when (edit) {
                    Edit.Subscribe -> center.subscribe(id)
                    Edit.Toggle -> center.toggle(id)
                    Edit.Remove -> center.remove(id)
                }
            check(changed)
            val snapshot = center.snapshot()
            try {
                withContext(Dispatchers.IO + NonCancellable) {
                    val stream = file.startWrite()
                    try {
                        stream.write(snapshot.encodeToByteArray())
                        file.finishWrite(stream)
                    } catch (error: Exception) {
                        file.failWrite(stream)
                        throw error
                    }
                }
            } catch (e: Exception) {
                center.restore(copy.snapshot())
                throw e
            }
            status =
                when (edit) {
                    Edit.Subscribe -> if (updated) "已更新" else "已订阅，请在「已安装」中启用"
                    Edit.Toggle -> if (center.enabled(id)) "已启用" else "已停用"
                    Edit.Remove -> "已卸载"
                }
        }
    }

    private fun run(failure: String, work: suspend () -> Unit) {
        if (busy) return
        busy = true
        status = ""
        viewModelScope.launch {
            try {
                work()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                status = failure
            } finally {
                revision++
                busy = false
            }
        }
    }

    private fun download(): String {
        val connection = URL(CATALOG_URL).openConnection() as HttpsURLConnection
        try {
            connection.connectTimeout = 6500
            connection.readTimeout = 8000
            connection.instanceFollowRedirects = false
            check(connection.responseCode == 200)
            return connection.inputStream.catalog()
        } finally {
            connection.disconnect()
        }
    }

    private fun InputStream.catalog() = use {
        val bytes = ByteArray(CATALOG_LIMIT + 1)
        var n = 0
        while (n < bytes.size) {
            val count = read(bytes, n, bytes.size - n)
            if (count < 0) break
            n += count
        }
        require(n <= CATALOG_LIMIT)
        bytes.decodeToString(0, n, throwOnInvalidSequence = true)
    }
}
