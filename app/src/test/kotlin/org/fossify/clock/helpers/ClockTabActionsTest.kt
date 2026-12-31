package org.fossify.clock.helpers

import org.junit.Assert.*
import org.junit.Test

class ClockTabActionsTest {
    @Test fun tabCycleIsBidirectionalAndWraps() {
        assertEquals(listOf(1, 2, 3, 0), (0..3).map { nextClockTab(it, 1) })
        assertEquals(listOf(3, 0, 1, 2), (0..3).map { nextClockTab(it, -1) })
    }

    @Test fun presetsAreExactAndRejectUnexpectedValues() {
        assertEquals(listOf(60, 300, 600, 900, 1800, 3600), clockTimerPresetMinutes.map { clockTimerPresetSeconds(it) })
        listOf(-1, 0, 2, 120, Int.MAX_VALUE).forEach { assertNull(clockTimerPresetSeconds(it)) }
    }

    @Test fun lapSummaryUsesOnlyCompletedDurations() {
        assertNull(completedLapSummary(emptyList()))
        assertEquals(CompletedLapSummary(1, 2500L, 2500L), completedLapSummary(listOf(2500L)))
        assertEquals(CompletedLapSummary(3, 300L, 550L), completedLapSummary(listOf(600L, 750L, 300L)))
    }

    @Test fun cleanWarmTabsDoNotRequeryUntilDirty() {
        assertFalse(warmTabNeedsRefresh(loaded = true, dirty = false))
        assertTrue(warmTabNeedsRefresh(loaded = true, dirty = true))
        assertTrue(warmTabNeedsRefresh(loaded = false, dirty = false))
        assertFalse(warmTabNeedsRefresh(loaded = false, dirty = true, inFlight = true))
    }

    @Test fun lapProjectionThrottlesOnlyRunningNonemptyList() {
        assertFalse(shouldProjectLapRows(0, true, 1000L))
        assertFalse(shouldProjectLapRows(2, true, 249L))
        assertTrue(shouldProjectLapRows(2, true, 250L))
        assertTrue(shouldProjectLapRows(2, false, 0L))
    }
}
