package org.fossify.clock.fragments

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TimerInitialFocusTest {
    @Test fun retryCannotStealFocusAfterNavigationOrAfterViewReplacement() {
        assertFalse(mayMoveInitialTimerFocus(true, true, false))
        assertFalse(mayMoveInitialTimerFocus(false, true, true))
        assertFalse(mayMoveInitialTimerFocus(true, false, true))
    }

    @Test fun firstTransitionStillMovesFromTheFocusedAddRow() {
        assertTrue(mayMoveInitialTimerFocus(true, true, true))
    }
}
