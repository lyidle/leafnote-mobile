package org.leafnote.mobile.ui

import kotlin.test.*

class SegmentsTest {
    @Test
    fun equalWidthsWhenEveryLabelFits() {
        assertEquals(listOf(0f, 0.5f, 1f), segmentEdges(320, listOf(80, 134)))
    }

    @Test
    fun longerLabelBorrowsRoomWithoutOverlappingNeighbours() {
        val widths = listOf(88, 48, 48)
        val edges = segmentEdges(242, widths)
        assertEquals(0f, edges.first())
        assertEquals(1f, edges.last(), 0.00001f)
        for (i in widths.indices) {
            assertTrue((edges[i + 1] - edges[i]) * 242 >= widths[i])
        }
    }

    @Test
    fun oversizedTextKeepsEveryChoiceReachable() {
        val edges = segmentEdges(215, listOf(126, 121, 122))
        assertTrue(edges.zipWithNext().all { (l, r) -> l < r })
        assertEquals(1f, edges.last(), 0.00001f)
    }
}
