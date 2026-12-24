package org.leafnote.mobile.core

import kotlin.test.*

class PluginCenterTest {
    private val id = "studio.demo"
    private val catalog = buildString {
        appendLine("id\tversion\tauthor\tname\tdescription\tkind\tcontent")
        for (key in listOf(id, "studio.blue", "studio.sun")) appendLine(
            "$key\t1\tStudio\t示例\t测试\ttemplate\t# {{date}}\\n{{time}}"
        )
    }

    @Test
    fun catalogAcceptsLfAndCrLfButKeepsLastFeedOnBareCr() {
        val store = PluginCenter()
        val lf = catalog.removeSuffix("\n")
        val crlf = lf.replace("\n", "\r\n")
        for (text in listOf(lf, "$lf\n", crlf, "$crlf\r\n", catalog.replaceFirst("\n", "\r\n"))) {
            assertTrue(store.refresh(text, false))
            assertEquals(3, store.browse(false, "").size)
        }
        val previous = store.browse(false, "")
        val invalid =
            listOf(lf.replace("\n", "\r"), lf.replaceFirst("\n", "\r"), "$lf\r", "$lf\r\r\n")
        for (text in invalid) {
            assertFalse(store.refresh(text, true))
            assertEquals(previous, store.browse(false, ""))
        }
    }

    @Test
    fun sourceConflictsAffectOnlyDiscoveryAndClearAfterRemoval() {
        val store = PluginCenter()
        assertTrue(store.refresh(catalog.replace("studio.blue", "$id.extra"), false))
        assertTrue(store.subscribe("$id.extra"))
        assertTrue(store.subscribe(id))
        assertEquals(2, store.browse(true, "studio").size)
        assertEquals(id, store.browse(true, id).single().id)
        assertTrue(store.toggle(id))
        val saved = store.snapshot()
        val newer = catalog.replace("\t1\t", "\t2\t")
        val otherAuthor = newer.replace("\tStudio\t", "\tOther\t")
        for ((text, local) in listOf(catalog to true, newer to true, otherAuthor to false)) {
            assertTrue(store.refresh(text, local))
            val offer = store.status(store.browse(false, id).single())
            assertTrue(offer.conflict)
            assertFalse(offer.installed)
            assertFalse(offer.enabled)
            assertFalse(offer.update)
            assertFalse(store.subscribe(id))
            assertEquals(saved, store.snapshot())
            val installed = store.status(store.browse(true, id).single())
            assertTrue(installed.installed)
            assertTrue(installed.enabled)
            assertFalse(installed.conflict)
            assertFalse(installed.update)
            assertEquals("Studio", store.active(id)?.author)
        }
        assertTrue(store.toggle(id))
        assertTrue(store.remove(id))
        assertTrue(store.browse(true, id).isEmpty())
        assertTrue(store.installed("$id.extra"))
        val available = store.status(store.browse(false, id).single())
        assertFalse(available.conflict)
        assertFalse(available.installed)
        assertTrue(store.subscribe(id))
        assertFalse(store.enabled(id))
        assertEquals("Other", store.browse(true, id).single().author)
    }

    @Test
    fun returningToBundledPreservesLocalSubscriptionAndItsUpdateSource() {
        val store = PluginCenter()
        assertTrue(store.refresh(catalog, true))
        assertTrue(store.subscribe(id))
        assertTrue(store.toggle(id))
        val saved = store.snapshot()
        val newer = catalog.replace("\t1\t", "\t2\t")
        assertTrue(store.refresh(newer, false))
        assertTrue(store.status(store.browse(false, id).single()).conflict)
        assertFalse(store.subscribe(id))
        assertEquals(saved, store.snapshot())
        assertTrue(store.active(id)?.local == true)
        assertTrue(store.refresh(newer, true))
        assertTrue(store.status(store.browse(true, id).single()).update)
        assertTrue(store.subscribe(id))
        assertEquals(2, store.active(id)?.version)
    }

    @Test
    fun fullSnapshotFitsMobileReadersAndRestores() {
        val store = PluginCenter()
        val header = catalog.substringBefore('\n')
        val payload = "template\t" + "\\".repeat(8192)
        val fields = listOf("作".repeat(40), "名".repeat(48), "文".repeat(160)).joinToString("\t")
        repeat(64) { index ->
            val key = "studio." + index.toString().padStart(57, '0')
            val row = "$key\t2147483647\t$fields\t$payload"
            assertTrue(store.refresh("$header\n$row", true))
            assertTrue(store.subscribe(key))
        }
        val saved = store.snapshot()
        assertTrue(saved.encodeToByteArray().size <= 640 * 1024)
        val restored = PluginCenter()
        assertTrue(restored.restore(saved))
        assertEquals(64, restored.browse(true, "").size)
        assertEquals(saved, restored.snapshot())
    }

    @Test
    fun subscribeUpdateDisableAndUninstall() {
        val store = PluginCenter()
        assertTrue(store.refresh(catalog, false))
        assertEquals(3, store.browse(false, "").size)
        assertTrue(store.subscribe(id))
        assertNull(store.active(id))
        assertTrue(store.toggle(id))
        assertFalse(store.subscribe(id))
        val update = catalog.replace("\t1\t", "\t2\t")
        assertTrue(store.refresh(update, true))
        assertFalse(store.hasUpdate(id))
        assertFalse(store.subscribe(id))
        assertTrue(store.refresh(update, false))
        assertTrue(store.hasUpdate(id))
        assertTrue(store.status(store.browse(false, id).single()).update)
        assertTrue(store.status(store.browse(true, id).single()).update)
        assertTrue(store.subscribe(id))
        val restored = PluginCenter()
        assertTrue(restored.restore(store.snapshot()))
        assertEquals(2, restored.active(id)?.version)
        assertTrue(restored.toggle(id))
        assertNull(restored.active(id))
        assertTrue(restored.remove(id))
        assertEquals("", restored.snapshot())
    }

    @Test
    fun rejectsCodeDuplicatesDamagedStorageAndDowngrades() {
        val store = PluginCenter()
        assertTrue(store.refresh(catalog, true))
        assertFalse(store.refresh(catalog.replace("template", "exec"), true))
        assertFalse(store.refresh(catalog + catalog.lines()[1], true))
        assertFalse(store.refresh(catalog.replace(id, "../data"), false))
        assertFalse(store.refresh("x".repeat(CATALOG_LIMIT + 1), true))
        assertTrue(store.subscribe(id))
        val snapshot = store.snapshot()
        assertFalse(store.restore(snapshot + "\n" + snapshot))
        assertEquals(snapshot, store.snapshot())
        assertEquals(1, store.browse(true, id).size)
    }
}
