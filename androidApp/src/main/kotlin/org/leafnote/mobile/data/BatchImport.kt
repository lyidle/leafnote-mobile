package org.leafnote.mobile.data

import android.database.sqlite.SQLiteException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

internal data class ImportSummary(val added: Int, val skipped: Int, val interrupted: Boolean) {
    fun description() = buildString {
        append("已导入 $added 篇笔记")
        if (skipped > 0) append("，跳过 $skipped 个不可用文件")
        if (interrupted) append("。写入失败，请检查存储空间")
    }
}

/** Read one file at a time. A revoked grant or malformed input must not lose good imports. */
internal suspend fun <T> Notebook.importFiles(
    files: List<T>,
    folder: String?,
    read: (T) -> String,
): ImportSummary {
    var added = 0
    var skipped = 0
    for (file in files) {
        currentCoroutineContext().ensureActive()
        val raw =
            try {
                read(file)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                skipped++
                continue
            }
        try {
            create(raw, folder)
            added++
        } catch (_: IllegalArgumentException) {
            skipped++
        } catch (_: SQLiteException) {
            return ImportSummary(added, skipped, true)
        }
    }
    return ImportSummary(added, skipped, false)
}
