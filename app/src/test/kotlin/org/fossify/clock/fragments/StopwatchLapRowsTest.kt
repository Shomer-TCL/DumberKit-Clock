package org.fossify.clock.fragments

import org.fossify.clock.helpers.SORT_BY_LAP
import org.fossify.clock.helpers.SORT_BY_LAP_TIME
import org.fossify.clock.models.Lap
import org.fossify.commons.helpers.SORT_DESCENDING
import org.junit.Assert.*
import org.junit.Test

class StopwatchLapRowsTest {
    @Test fun sortUsesItsOwnSnapshotWithoutMutatingSavedLaps() {
        val original = listOf(Lap(2, 1000, 3000), Lap(1, 2000, 2000))
        val live = Lap(Int.MAX_VALUE, 500, 3500)
        assertEquals(listOf(Int.MAX_VALUE, 2, 1), stopwatchLapRows(original, live, SORT_BY_LAP_TIME).map { it.id })
        assertEquals(listOf(2, 1), stopwatchLapRows(original, null, SORT_BY_LAP or SORT_DESCENDING).map { it.id })
        assertEquals(listOf(2, 1), original.map { it.id })
    }

    @Test fun liveLapRowIsNotInsertedUntilAtLeastOneLapExists() {
        assertTrue(stopwatchLapRows(emptyList(), Lap(Int.MAX_VALUE, 100, 100), SORT_BY_LAP).isEmpty())
    }
}
