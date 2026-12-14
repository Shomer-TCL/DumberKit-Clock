package org.fossify.clock.dialogs

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PickerDurationSecondsTest {
    @Test fun timerEditRejectsAllZeroButAcceptsOneSecondAndLonger() {
        assertNull(pickerDurationSeconds(0, 0, 0, true))
        assertEquals(1, pickerDurationSeconds(0, 0, 1, true))
        assertEquals(3723, pickerDurationSeconds(1, 2, 3, true))
    }

    @Test fun ordinaryPickerWithoutTimerMinimumPreservesZero() {
        assertEquals(0, pickerDurationSeconds(0, 0, 0, false))
    }
}
