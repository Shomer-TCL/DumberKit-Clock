package org.fossify.clock.dpad

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeDigitOwnershipTest {
    @Test fun digitReleaseNeedsItsOriginalPressAndHomeRow() {
        val press = OkPress()
        val row = Any()
        val digit = OkPressKey(8, 7, 100)
        assertFalse(press.release(digit, row, null, canceled = false))
        press.begin(digit, row, null)
        assertFalse(press.release(digit.copy(deviceId = 9), row, null, canceled = false))
        press.begin(digit, row, null)
        assertTrue(press.release(digit, row, null, canceled = false))
        assertFalse(press.release(digit, row, null, canceled = false))
    }

    @Test fun returningHomeAfterWindowLossCannotCommitOldDigit() {
        val press = OkPress()
        val row = Any()
        val digit = OkPressKey(9, 7, 100)
        press.begin(digit, row, null)
        press.cancel()
        assertFalse(press.release(digit, row, null, canceled = false))
    }
}
