package org.leafnote.mobile.bridge

import org.leafnote.mobile.core.*

internal class Product {
    fun apply(item: Plugin, now: String): String =
        renderTemplate(item.content, now.substringBefore(' '), now.substringAfter(' '))

    fun request(op: String, a: String, b: String, n: Long): String =
        when (op) {
            "valid" -> NoteFiles.valid(a).flag()
            "open" -> NoteFiles.editable(a)
            "merge" -> NoteFiles.merge(a, b)
            "title" -> NoteFiles.title(a)
            "filename" -> NoteFiles.fileName(a)
            "toggleTask" -> Markdown.toggle(a, n.toInt())
            "blocks" ->
                Markdown.blocks(a).joinToString("\n") {
                    listOf(
                            it.type,
                            it.offset,
                            it.level,
                            it.checked.flag(),
                            it.text.cell(),
                            it.language.cell(),
                        )
                        .joinToString("\t")
                }
            else -> error("Unknown operation")
        }
}
