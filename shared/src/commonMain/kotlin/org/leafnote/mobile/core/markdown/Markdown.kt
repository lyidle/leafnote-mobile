package org.leafnote.mobile.core

/** Character offsets use UTF-16 so checkbox edits line up with native text controls. */
class Block
internal constructor(
    val type: String,
    val text: String,
    val offset: Int,
    val level: Int = 0,
    val checked: Boolean = false,
    val language: String = "",
)

object Markdown {
    private val heading = Regex("^(#{1,6})[ \\t]+(.+)")
    private val task = Regex("^[-*+] +\\[([ xX])] +(.*)")
    private val list = Regex("^[-*+] +(.+)")

    fun blocks(body: String): List<Block> {
        val blocks = mutableListOf<Block>()
        var offset = 0
        var fence = ""
        var start = 0
        var language = ""
        val code = StringBuilder()
        fun finishCode() {
            blocks += Block("code", code.toString().removeSuffix("\n"), start, language = language)
            code.clear()
            fence = ""
        }
        while (offset < body.length) {
            val end = body.indexOf('\n', offset).let { if (it == -1) body.length else it }
            val raw = body.substring(offset, end).removeSuffix("\r")
            val line = raw.trimStart()
            val at = offset + raw.length - line.length
            if (fence.isNotEmpty()) {
                if (line.startsWith(fence) && line.trimEnd().all { it == fence.first() })
                    finishCode()
                else code.append(raw).append('\n')
            } else if (line.startsWith("~~~") || line.startsWith("```")) {
                fence = line.takeWhile { it == line.first() }
                language = line.substring(fence.length).trim().take(48)
                start = offset
            } else if (line.isNotBlank()) {
                blocks += lineBlock(line, at)
            }
            offset = end + 1
        }
        if (fence.isNotEmpty()) finishCode()
        return blocks
    }

    private fun lineBlock(line: String, at: Int): Block {
        heading.matchEntire(line)?.let {
            return Block("heading", it.groupValues[2], at, it.groupValues[1].length)
        }
        task.matchEntire(line)?.let {
            return Block(
                "task",
                it.groupValues[2],
                at + it.groups[1]!!.range.first,
                checked = it.groupValues[1] != " ",
            )
        }
        list.matchEntire(line)?.let {
            return Block("list", it.groupValues[1], at)
        }
        if (line.startsWith('>')) return Block("quote", line.drop(1).trimStart(), at)
        if (line.trimEnd() in setOf("---", "***", "___")) return Block("rule", "", at)
        return Block("text", line, at)
    }

    fun toggle(body: String, offset: Int): String {
        val block =
            blocks(body).firstOrNull { it.type == "task" && it.offset == offset } ?: return body
        return body.replaceRange(offset, offset + 1, if (block.checked) " " else "x")
    }

    fun fence(selection: String): String {
        var longest = 0
        var run = 0
        selection.forEach {
            run = if (it == '`') run + 1 else 0
            longest = maxOf(longest, run)
        }
        val delimiter = "`".repeat(maxOf(3, longest + 1))
        return "$delimiter\n$selection\n$delimiter"
    }
}
