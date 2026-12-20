package org.fossify.clock.helpers

import org.junit.Assert.*
import org.junit.Test

class TimerRunOwnershipTest {
    @Test fun oldCompletionAndSilenceCannotOwnReplacement() {
        val runs = TimerRunOwnership()
        val old = runs.begin(7, 12_000, 10_000)
        old.elapsed()
        val replacement = runs.begin(7, 6000, 22_000)
        assertFalse(runs.owns(7, old))
        runs.forgetRun(7, old)
        assertTrue(runs.owns(7, replacement))
        assertFalse(replacement.finished)
    }

    @Test fun pendingFinishedActionsAreIndependentPerTimerAndInvalidatedByReset() {
        val runs = TimerRunOwnership()
        val first = runs.checkpoint(1)
        val second = runs.checkpoint(2)
        runs.clear(1)
        assertFalse(runs.isCurrent(1, first))
        assertTrue(runs.isCurrent(2, second))
        assertFalse(runs.isCurrent(2, second))
    }

    @Test fun removingExpiredReminderDoesNotCancelPendingActionOnFinishedRow() {
        val runs = TimerRunOwnership()
        val finished = runs.begin(8, 4000, 1000).apply { elapsed() }
        val pending = runs.checkpoint(8)
        runs.forgetRun(8, finished)
        assertNull(runs.current(8))
        assertTrue(runs.isCurrent(8, pending))
    }

    @Test fun monotonicPauseUsesExactTimeBetweenUiTicks() {
        val run = TimerRunOwnership().begin(3, 10_000, 20_000)
        assertEquals(7521L, run.remaining(22_479))
        assertEquals(10_000L, run.remaining(19_000))
        assertEquals(0L, run.remaining(30_022))
    }
}
