package org.fossify.clock.fragments

import org.junit.Assert.assertEquals
import org.junit.Test

class TimeZoneSaveFocusTest {
    @Test fun clearingAllRowsTargetsTheVisibleAddRow() {
        assertEquals(TimeZoneSaveFocus.Target.AddRow, TimeZoneSaveFocus.choose(setOf("5"), 5, emptyList()))
    }

    @Test fun newlyAddedRowWinsAndRemovedAnchorFallsBackToRemainingRow() {
        val before = setOf("5", "8")
        assertEquals(TimeZoneSaveFocus.Target.Zone(9), TimeZoneSaveFocus.choose(before, 5, listOf(8, 9)))
        assertEquals(TimeZoneSaveFocus.Target.Zone(8), TimeZoneSaveFocus.choose(before, 5, listOf(8)))
        assertEquals(TimeZoneSaveFocus.Target.Zone(5), TimeZoneSaveFocus.choose(before, 5, listOf(8, 5)))
    }
}
