package org.leafnote.mobile.core

import kotlin.test.*

class NotesTest {
    @Test
    fun markdownHonorsOffsetsAndFences() {
        val text = "😀 早上\r\n  - [ ] 真实\r\n~~~~rust\n~~~\n- [ ] 代码\n~~~~\n* [X] 完成"
        val lines = Markdown.blocks(text)
        assertEquals(listOf("text", "task", "code", "task"), lines.map { it.type })
        assertTrue(lines.last().checked)
        assertEquals("rust", lines[2].language)
        assertEquals(text.replace("[ ] 真实", "[x] 真实"), Markdown.toggle(text, lines[1].offset))
        assertEquals(text, Markdown.toggle(text, text.lastIndexOf("[ ]") + 1))
        assertEquals("code", Markdown.blocks(Markdown.fence("示例")).single().type)
        assertEquals(6, Markdown.blocks("###### 末级").first().level)
    }

    @Test
    fun importsRoundTripAndExportNamesAreSafe() {
        val raw = "\uFEFF# 笔记\r\n第二行\n第三行"
        assertEquals(raw, NoteFiles.merge(raw, NoteFiles.editable(raw)))
        assertEquals("\uFEFF追加\r\n", NoteFiles.merge(raw, "追加\n"))
        assertEquals("笔记", NoteFiles.title(raw))
        assertEquals("_AUX.md", NoteFiles.fileName("AUX"))
        assertFalse('/' in NoteFiles.fileName("../a"))
        assertFalse(NoteFiles.valid("a\u0000b"))
        assertFalse(NoteFiles.valid("界".repeat(NOTE_LIMIT / 3 + 1)))
        assertFalse(NoteFiles.title("a".repeat(71) + "😀").last().isHighSurrogate())
    }
}
