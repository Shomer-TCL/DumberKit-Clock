package org.fossify.clock.services

import org.fossify.clock.helpers.Stopwatch.State
import org.junit.Assert.*
import org.junit.Test

class StopwatchServiceAdmissionTest {
    @Test fun returnedToVisibleAppNeverNeedsForegroundReminder() {
        for (state in State.entries) assertFalse(shouldKeepStopwatchService(state, appVisible = true))
    }

    @Test fun onlyRunningStopwatchMayPostFromBackground() {
        assertTrue(shouldKeepStopwatchService(State.RUNNING, appVisible = false))
        assertFalse(shouldKeepStopwatchService(State.PAUSED, appVisible = false))
        assertFalse(shouldKeepStopwatchService(State.STOPPED, appVisible = false))
    }
}
