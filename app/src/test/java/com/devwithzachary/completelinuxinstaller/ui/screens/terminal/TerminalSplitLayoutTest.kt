package com.devwithzachary.completelinuxinstaller.ui.screens.terminal

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TerminalSplitLayoutTest {

    @Test
    fun defaultSplitModeForWidth_selectsHorizontalForTabletsAndVerticalForPhones() {
        assertEquals(TerminalSplitMode.HORIZONTAL, defaultSplitModeForWidth(isMediumOrExpanded = true))
        assertEquals(TerminalSplitMode.VERTICAL, defaultSplitModeForWidth(isMediumOrExpanded = false))
    }

    @Test
    fun adjustSplitRatio_clampsToBoundsAndHandlesZeroSize() {
        assertEquals(0.6f, adjustSplitRatio(0.5f, 100f, 1000f), 0.001f)
        assertEquals(0.75f, adjustSplitRatio(0.5f, 500f, 1000f), 0.001f)
        assertEquals(0.25f, adjustSplitRatio(0.5f, -500f, 1000f), 0.001f)
        assertEquals(0.5f, adjustSplitRatio(0.5f, 100f, 0f), 0.001f)
    }

    @Test
    fun reconcileSplitSessions_handlesValidClosedAndEmptyLists() {
        assertEquals(
            Pair("s1", "s2"),
            reconcileSplitSessions(listOf("s1", "s2", "s3"), "s1", "s2", "s3")
        )
        assertEquals(
            Pair("s1", "s3"),
            reconcileSplitSessions(listOf("s1", "s3"), "s1", "s2", "s3")
        )
        val single = reconcileSplitSessions(listOf("s1"), "s1", "s2", "s1")
        assertEquals("s1", single.first)
        assertNull(single.second)

        val empty = reconcileSplitSessions(emptyList(), "s1", "s2", "s1")
        assertNull(empty.first)
        assertNull(empty.second)
    }
}
