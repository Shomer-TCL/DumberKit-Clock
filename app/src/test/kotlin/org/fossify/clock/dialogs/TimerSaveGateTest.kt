package org.fossify.clock.dialogs

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TimerSaveGateTest {
    @Test fun secondSaveWhileInsertIsOutstandingCannotSubmitANewTimer() {
        val gate = TimerSaveGate()
        assertTrue(gate.tryStart())
        assertFalse(gate.tryStart())
        assertFalse(gate.tryStart())
    }

    @Test fun onlyFailureReopensAdmissionForADeliberateRetry() {
        val gate = TimerSaveGate()
        assertTrue(gate.tryStart())
        assertFalse(gate.tryStart())
        gate.allowRetry()
        assertTrue(gate.tryStart())
        assertFalse(gate.tryStart())
    }
}
