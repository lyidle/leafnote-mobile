package org.leafnote.mobile.core

import kotlin.test.*

class CollectionRulesTest {
    @Test
    fun collectionNamesArePortable() {
        assertEquals("日常 2026", CollectionRules.name("  日常 2026  "))
        for (bad in
            listOf(
                "",
                ".",
                "..",
                "全部笔记",
                " 未分类 ",
                "a/b",
                "a\\b",
                "a\nb",
                "a:b",
                "con.txt",
                "AUX",
                "LPT2.x",
                "a.",
                "x".repeat(65),
            )) {
            assertNull(CollectionRules.name(bad), bad)
        }
    }

    @Test
    fun exportsKeepDuplicateNamesAndNeverEscapeTheirFolder() {
        val names = ExportNames()
        names.reserve(listOf("Work.md"))
        assertEquals("work (2).md", names.take("work", "md"))
        assertNull(CollectionRules.name("lpt¹"))
        assertEquals("春天.md", names.take("春天", "md"))
        assertEquals("春天 (2).md", names.take("春天", "md"))
        assertEquals("ABC.lrc", names.take("ABC", "lrc"))
        assertEquals("abc (2).lrc", names.take("abc", "lrc"))
        assertEquals("_CON.md", names.take("CON", "md"))
        assertFalse('/' in names.take("../../a", "md"))
        assertFalse(
            names.take("a".repeat(63) + "🎧", "md").removeSuffix(".md").last().isHighSurrogate()
        )
    }
}
