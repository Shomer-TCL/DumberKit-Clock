package org.fossify.clock.dialogs

import org.junit.Assert.assertEquals
import org.junit.Test

class ColumnDigitsTest {
    @Test
    fun returningToHoursDoesNotJoinTheDigitFromBeforeMovingAway() {
        val hours = Any()
        val digits = ColumnDigits<Any>()
        assertEquals("1", digits.append(hours, 1, 100L))
        digits.focusLost(hours)
        assertEquals("2", digits.append(hours, 2, 200L))
        assertEquals("23", digits.append(hours, 3, 300L))
    }
}
