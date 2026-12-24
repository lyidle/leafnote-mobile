package org.leafnote.mobile

import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.test.*
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Mutex

class DraftTest {
    @Test
    fun preservesImportedBytesAndRetriesAnUnsuccessfulWrite() = runBlocking {
        val note = Draft(12, "\uFEFFTitle\r\n")
        val writes = Mutex()
        assertTrue(note.persist(writes) { _, _ -> fail("No changes") })
        note.state.setTextAndPlaceCursorAtEnd("标题\n")
        assertFalse(note.persist(writes) { _, _ -> error("Disk full") })
        assertEquals("保存失败", note.status)
        assertEquals("\uFEFFTitle\r\n", note.saved)
        var stored = ""
        assertTrue(
            note.persist(writes) { id, raw ->
                assertEquals(12L, id)
                stored = raw
                requireNotNull(id)
            }
        )
        assertEquals("\uFEFF标题\r\n", stored)
        assertEquals(stored, note.saved)
        assertEquals("已保存", note.status)
    }

    @Test
    fun undoWhileSavingIsNotOverwrittenByAnOlderSnapshot() = runBlocking {
        val note = Draft(2, "original")
        val writes = Mutex()
        val started = CompletableDeferred<Unit>()
        val finish = CountDownLatch(1)
        val events = mutableListOf<String>()
        note.state.setTextAndPlaceCursorAtEnd("edited")
        val pending = async {
            note.persist(writes) { id, raw ->
                started.complete(Unit)
                check(finish.await(8, TimeUnit.SECONDS))
                events.add(raw)
                requireNotNull(id)
            }
        }
        try {
            withTimeout(5000) { started.await() }
            note.state.setTextAndPlaceCursorAtEnd("original")
        } finally {
            finish.countDown()
        }
        assertTrue(
            note.persist(writes) { id, raw ->
                events.add(raw)
                requireNotNull(id)
            }
        )
        assertTrue(pending.await())
        assertEquals(listOf("edited", "original"), events)
        assertEquals("original", note.saved)
        assertEquals("已保存", note.status)
    }

    @Test
    fun newDraftOnlyAllocatesAfterWritingTextAndReusesItsId() = runBlocking {
        val note = Draft(null, "", "group")
        val writes = Mutex()
        assertTrue(note.persist(writes) { _, _ -> fail("Empty drafts must not create rows") })
        note.state.setTextAndPlaceCursorAtEnd("  ")
        assertTrue(note.persist(writes) { _, _ -> fail("Whitespace must not create rows") })
        note.state.setTextAndPlaceCursorAtEnd("first")
        assertFalse(
            note.persist(writes) { id, _ ->
                assertNull(id)
                error("Storage full")
            }
        )
        assertTrue(
            note.persist(writes) { id, raw ->
                assertNull(id)
                assertEquals("group", note.newGroup)
                assertEquals("first", raw)
                91L
            }
        )
        note.state.setTextAndPlaceCursorAtEnd("second")
        assertTrue(
            note.persist(writes) { id, raw ->
                assertEquals("second", raw)
                assertEquals(91L, id)
                requireNotNull(id)
            }
        )
        assertTrue(note.persist(writes) { _, _ -> fail("Unchanged drafts must not write") })
    }
}
