package org.fossify.clock.services

import org.fossify.clock.models.Timer
import org.fossify.clock.models.TimerState
import org.junit.Assert.*
import org.junit.Test

class TimerNotificationRowsTest {
    @Test fun missingDatabaseSnapshotIsNotAnEmptyTimerList() {
        assertNull(timerNotificationRows(Result.failure(IllegalStateException("synthetic"))))
        assertEquals(emptyList<Timer>(), timerNotificationRows(Result.success(emptyList())))
    }

    @Test fun staleOrInvalidRowsCannotOwnRunningNotification() {
        val base = Timer(3, 20, TimerState.Running(20_000, 12_000), false, "", "", "", 24)
        val rows = listOf(base.copy(id = null), base.copy(id = 0), base.copy(id = 9, state = TimerState.Finished), base)
        assertEquals(listOf(base), timerNotificationRows(Result.success(rows)))
    }
}
