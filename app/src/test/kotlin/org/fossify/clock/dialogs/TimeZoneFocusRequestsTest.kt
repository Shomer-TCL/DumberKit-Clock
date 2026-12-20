package org.fossify.clock.dialogs

import org.junit.Assert.*
import org.junit.Test

class TimeZoneFocusRequestsTest {
    @Test fun delayedInitialHolderDoesNotPullFocusAfterTheUserMoves() {
        val gate = TimeZoneFocusRequests()
        val initial = gate.begin()
        var effects = 0
        val delayed = { if (gate.isCurrent(initial)) effects++ }
        gate.cancel()
        delayed()
        assertEquals(0, effects)
    }

    @Test fun deliberateReturnUsesNewOwnershipAndCanBeCanceled() {
        val gate = TimeZoneFocusRequests()
        val initial = gate.begin()
        val returning = gate.begin()
        assertFalse(gate.isCurrent(initial))
        assertTrue(gate.isCurrent(returning))
        gate.cancel()
        assertFalse(gate.isCurrent(returning))
    }
}
