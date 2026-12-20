package org.fossify.clock.dpad

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OkPressTest {
    private val press = OkPress()
    private val key = OkPressKey(code = 23, deviceId = 1, downTime = 1000)
    private val first = Any()

    @Test
    fun sameRowClickIsConsumedExactlyOnce() {
        press.begin(key, first, null)
        assertTrue(press.release(key, first, null, canceled = false))
        assertFalse(press.release(key, first, null, canceled = false))
    }

    @Test
    fun holdRunsOnceAndSuppressesRelease() {
        press.begin(key, first, null)
        assertTrue(press.repeat(key, first, null))
        assertFalse(press.repeat(key, first, null))
        assertFalse(press.release(key, first, null, canceled = false))
    }

    @Test
    fun changingRowsBeforeRepeatDoesNotRetargetOrRevivePress() {
        press.begin(key, first, null)
        assertFalse(press.repeat(key, Any(), null))
        assertFalse(press.release(key, first, null, canceled = false))
    }

    @Test
    fun recycledAlarmViewWithNewBindingCannotBeClicked() {
        val originalBinding = Any()
        press.begin(key, first, originalBinding)
        assertFalse(press.release(key, first, Any(), canceled = false))
        press.begin(key, first, originalBinding)
        assertTrue(press.release(key, first, originalBinding, canceled = false))
    }

    @Test
    fun keyDeviceAndDownTimeMustAllMatch() {
        for (wrong in listOf(key.copy(code = 66), key.copy(deviceId = 2), key.copy(downTime = 999))) {
            press.begin(key, first, null)
            assertFalse(press.release(wrong, first, null, canceled = false))
        }
    }

    @Test
    fun canceledAndInterruptedPressesCannotClick() {
        press.begin(key, first, null)
        assertFalse(press.release(key, first, null, canceled = true))
        press.begin(key, first, null)
        press.cancel()
        assertFalse(press.active)
        assertFalse(press.release(key, first, null, canceled = false))
    }
}
