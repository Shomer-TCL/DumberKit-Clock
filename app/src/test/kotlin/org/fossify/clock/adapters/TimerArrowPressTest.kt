package org.fossify.clock.adapters

import org.fossify.clock.dpad.OkPressKey
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TimerArrowPressTest {
    private val key = OkPressKey(code = 22, deviceId = 4, downTime = 1000)
    private val press = TimerArrowPress()

    @Test fun sameTimerAndPressRunsOnce() {
        press.down(key, 5, canceled = false)
        assertTrue(press.release(key, 5, canceled = false))
        assertFalse(press.release(key, 5, canceled = false))
    }

    @Test fun releaseOnOtherTimerNeverRetargets() {
        press.down(key, 5, canceled = false)
        assertFalse(press.release(key, 6, canceled = false))
        assertFalse(press.release(key, 5, canceled = false))
    }

    @Test fun rejectsOtherPhysicalKeyStream() {
        for (other in listOf(key.copy(code = 21), key.copy(deviceId = 3), key.copy(downTime = 1010))) {
            press.down(key, 5, canceled = false)
            assertFalse(press.release(other, 5, canceled = false))
        }
    }

    @Test fun missingSelectionAndCanceledEventsAreInert() {
        press.down(key, 5, canceled = true)
        assertFalse(press.release(key, 5, canceled = false))
        press.down(key, null, canceled = false)
        assertFalse(press.release(key, 5, canceled = false))
        press.down(key, 5, canceled = false)
        assertFalse(press.release(key, null, canceled = false))
        press.down(key, 5, canceled = false)
        assertFalse(press.release(key, 5, canceled = true))
    }
}
