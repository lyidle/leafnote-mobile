package org.leafnote.mobile.data

import org.leafnote.mobile.core.NoteFiles

private val bullet = Regex("^([-+*] +|[0-9]+[.)] +)(\\[[ xX]](?: +|$))?")
private val emphasis = Regex("(\\*\\*|__|~~)([^\\n]+?)\\1")

/** Accept the bounded prefix from SQLite. Leave the original Markdown untouched. */
internal fun noteSummary(prefix: String, title: String): String =
    NoteFiles.editable(prefix)
        .trimStart('#', ' ', '\t', '\n')
        .removePrefix(title)
        .lineSequence()
        .map { line -> line.trimStart().trimStart('>', '#').trim() }
        .filterNot { it.startsWith("~~~") || it.startsWith("```") }
        .map { it.replaceFirst(bullet, "").replace(emphasis, "$2").trim() }
        .filter { it.isNotBlank() }
        .joinToString(" · ")
