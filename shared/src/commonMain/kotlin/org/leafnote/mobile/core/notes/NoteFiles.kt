package org.leafnote.mobile.core

const val NOTE_LIMIT = 2 * 1024 * 1024

/** The body is always stored as imported until the user actually edits it. */
object NoteFiles {
    fun editable(raw: String) = raw.removePrefix("\uFEFF").replace("\r\n", "\n").replace('\r', '\n')

    fun valid(raw: String) =
        '\u0000' !in raw && raw.length <= NOTE_LIMIT && raw.encodeToByteArray().size <= NOTE_LIMIT

    fun merge(raw: String, edited: String): String {
        if (editable(raw) == edited) return raw
        val prefix = if (raw.startsWith('\uFEFF')) "\uFEFF" else ""
        val newline =
            when {
                "\r\n" in raw -> "\r\n"
                '\r' in raw -> "\r"
                else -> "\n"
            }
        return prefix + editable(edited).replace("\n", newline)
    }

    fun title(body: String): String {
        val first =
            body
                .removePrefix("\uFEFF")
                .lineSequence()
                .map { it.trim().trimStart('#').trim() }
                .firstOrNull { it.isNotBlank() } ?: return "未命名"
        return first.limit(72)
    }

    fun fileName(name: String): String {
        val clean =
            name
                .map { c -> if (c.isISOControl() || c in "\\/:*?\"<>|") '_' else c }
                .joinToString("")
                .trim(' ', '.')
                .limit(56)
                .ifBlank { "未命名" }
        val reserved = clean.substringBefore('.').uppercase() in reservedNames
        return (if (reserved) "_$clean" else clean) + ".md"
    }

    private val reservedNames =
        setOf("CON", "PRN", "AUX", "NUL") + (1..9).flatMap { listOf("COM$it", "LPT$it") }

    private fun String.limit(count: Int): String =
        if (length <= count) this
        else take(if (this[count - 1].isHighSurrogate()) count - 1 else count)
}
