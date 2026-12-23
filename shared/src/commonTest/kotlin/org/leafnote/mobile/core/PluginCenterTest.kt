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
