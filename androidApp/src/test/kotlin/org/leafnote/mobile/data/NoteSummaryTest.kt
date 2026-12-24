package org.leafnote.mobile.data

import kotlin.test.*

class NoteSummaryTest {
    @Test
    fun stripsOnlyPresentationMarkup() {
        val body = "\uFEFF# 旅行\r\n## 出发前\n- [x] **相机**\n- [ ]\n> 写信\n1. C#\nA_B"
        assertEquals("出发前 · 相机 · 写信 · C# · A_B", noteSummary(body, "旅行"))
        assertEquals("", noteSummary("# 一句话", "一句话"))
    }
}
