package org.fossify.clock.dpad

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StopwatchCenterPressTest {
    private val key = OkPressKey(23, 1, 100)
    private val screen = Any()
    private enum class State { Stopped, Running }

    @Test fun matchingReleaseCommitsOnce() {
        val press = StopwatchCenterPress()
        press.down(key, screen, State.Stopped, canceled = false)
        assertTrue(press.release(key, screen, State.Stopped, canceled = false))
        assertFalse(press.release(key, screen, State.Stopped, canceled = false))
    }

    @Test fun cancelledInterruptedOrChangedCommandCannotActOnRelease() {
        val press = StopwatchCenterPress()
        press.down(key, screen, State.Stopped, canceled = true)
        assertFalse(press.release(key, screen, State.Stopped, canceled = false))
        press.down(key, screen, State.Stopped, canceled = false)
        press.cancel()
        assertFalse(press.release(key, screen, State.Stopped, canceled = false))
        press.down(key, screen, State.Stopped, canceled = false)
        assertFalse(press.release(key, screen, State.Running, canceled = false))
        press.down(key, screen, State.Stopped, canceled = false)
        assertFalse(press.release(key, Any(), State.Stopped, canceled = false))
    }
}
