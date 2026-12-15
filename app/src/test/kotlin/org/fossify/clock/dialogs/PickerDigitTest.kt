package org.fossify.clock.dialogs

import android.view.KeyEvent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PickerDigitTest {
    @Test fun bothPhysicalDigitRangesProduceTheSameValues() {
        for (digit in 0..9) {
            assertEquals(digit, pickerDigit(KeyEvent.KEYCODE_0 + digit))
            assertEquals(digit, pickerDigit(KeyEvent.KEYCODE_NUMPAD_0 + digit))
        }
    }

    @Test fun keypadEnterAndOperatorsAreNotDigits() {
        assertNull(pickerDigit(KeyEvent.KEYCODE_NUMPAD_ENTER))
        assertNull(pickerDigit(KeyEvent.KEYCODE_NUMPAD_ADD))
        assertNull(pickerDigit(KeyEvent.KEYCODE_DPAD_CENTER))
    }
}
