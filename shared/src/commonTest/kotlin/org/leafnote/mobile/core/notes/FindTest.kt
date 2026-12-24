package org.leafnote.mobile.core

import kotlin.test.*

class FindTest {
    @Test
    fun exactOffsetsIgnoreCaseAndKeepTheOriginalText() {
        val source = "# 🌕\n夜市 [[Ab]]\n**AB**"
        val all = NoteFind.results(source, "ab")
        assertEquals(listOf("Ab", "AB"), all.map { it.match })
        assertEquals("夜市 [[", all.first().before)
        assertEquals("]]", all.first().after)
        for (hit in all) assertEquals(hit.match, source.substring(hit.offset, hit.offset + 2))
        assertEquals(1, NoteFind.results(source, "[[").size)
        assertTrue(NoteFind.results(source, "  ").isEmpty())
    }

    @Test
    fun boundedResultsRespectUtf16AndNewlines() {
        val near = "📝" + "b".repeat(29) + "ask" + "c".repeat(47) + "📝"
        val hit = NoteFind.results(near, "ASK").single()
        assertEquals("b".repeat(29), hit.before)
        assertEquals("c".repeat(47), hit.after)
        assertEquals(NoteFind.LIMIT + 1, NoteFind.results("a".repeat(6000), "a").size)
    }
}
