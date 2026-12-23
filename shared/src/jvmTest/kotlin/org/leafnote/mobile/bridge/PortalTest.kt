package org.leafnote.mobile.bridge

import kotlin.test.*

class PortalTest {
    private val portal = Portal()

    private fun run(op: String, a: String = "", b: String = "", n: Long = 0) =
        portal.request(op, a, b, n)

    @Test
    fun productionCatalogCanBeInstalledAndApplied() {
        val raw =
            checkNotNull(javaClass.getResourceAsStream("/catalog.tsv")).bufferedReader().use {
                it.readText()
            }
        assertEquals("1", run("load", raw))
        val plugins = run("list").lines()
        assertTrue(plugins.isNotEmpty())
        assertEquals(raw.lineSequence().count { it.isNotBlank() } - 1, plugins.size)
        for (item in plugins) {
            val cells = item.split('\t')
            assertEquals(11, cells.size)
            val id = cells.first()
            assertEquals("1", run("subscribe", id))
            assertEquals("", run("apply", id))
            assertEquals("1", run("toggle", id))
            val result = run("apply", id, "2026-12-23 18:30")
            assertTrue(result.isNotEmpty())
            assertFalse("{{date}}" in result || "{{time}}" in result)
        }
        val saved = run("snapshot")
        val copy = Portal()
        assertEquals("1", copy.request("restore", saved, "", 0))
        assertEquals(saved, copy.request("snapshot", "", "", 0))
    }

    @Test
    fun bridgeRoundTrip() {
        val text = "🍒\n- [ ] 示例\t%09\n"
        val fields = run("blocks", text).lines().single { it.startsWith("task\t") }.split('\t')
        assertEquals("示例%09%2509", fields[4])
        val checked = run("toggleTask", text, n = fields[1].toLong())
        assertEquals(text.replace("[ ]", "[x]"), checked)
        val raw = "\uFEFF" + text.replace("\n", "\r\n")
        assertEquals(raw, run("merge", raw, run("open", raw)))
    }
}
