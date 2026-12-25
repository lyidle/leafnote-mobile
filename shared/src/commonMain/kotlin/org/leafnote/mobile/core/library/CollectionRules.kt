package org.leafnote.mobile.core

/** Names must work in the desktop library as well as the mobile database. */
object CollectionRules {
    private const val invalid = "\\/:*?\"<>|"
    private val reserved =
        setOf("CON", "PRN", "AUX", "NUL", "CONIN$", "CONOUT$") +
            ((1..9).map { it.toString() } + listOf("¹", "²", "³")).flatMap {
                listOf("COM$it", "LPT$it")
            }

    fun name(input: String): String? =
        input.trim().takeIf {
            it.length in 1..64 &&
                it != "全部笔记" &&
                it != "未分类" &&
                !it.endsWith('.') &&
                it.none(::forbidden) &&
                !reserved(it)
        }

    internal fun forbidden(c: Char) = c.isISOControl() || c in invalid

    internal fun reserved(text: String) =
        text.substringBefore('.').trimEnd().uppercase() in reserved
}

/** One allocator per folder. Preserve both files on case-insensitive volumes. */
class ExportNames {
    private val used = mutableSetOf<String>()
    private val next = mutableMapOf<String, Int>()

    fun reserve(names: Collection<String>) {
        for (name in names) used.add(name.lowercase())
    }

    fun take(input: String, extension: String): String {
        require(extension.isNotBlank() && extension.all { it in 'a'..'z' || it in '0'..'9' })
        val title =
            input
                .take(64)
                .dropLastWhile { it.isHighSurrogate() }
                .map { if (CollectionRules.forbidden(it)) '_' else it }
                .joinToString("")
                .trim(' ', '.')
                .ifBlank { "未命名" }
        val base = if (CollectionRules.reserved(title)) "_$title" else title
        val key = "$base.$extension".lowercase()
        var n = next[key] ?: 1
        while (true) {
            val suffix = if (n == 1) "" else " ($n)"
            val file = "$base$suffix.$extension"
            n++
            if (used.add(file.lowercase())) {
                next[key] = n
                return file
            }
        }
    }
}
