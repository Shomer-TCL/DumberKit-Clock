package org.fossify.clock.dialogs

import org.junit.Assert.assertEquals
import org.junit.Test

class NumberColumnRangeTest {
    @Test fun invalidCompleteHourRejectsAndRestoresValueBeforeThePreview() {
        val entry = ColumnDigits<Any>()
        val hours = Any()
        assertEquals(ColumnDigits.Action.PREVIEW, entry.appendNumber(hours, 2, 10L, 8).action(0, 23))
        val invalid = entry.appendNumber(hours, 9, 11L, 2)
        assertEquals(ColumnDigits.Action.REJECT, invalid.action(0, 23))
        assertEquals(8, invalid.originalValue)
        entry.clear()
        assertEquals(ColumnDigits.Action.ACCEPT, entry.appendNumber(hours, 7, 12L, 8).action(0, 23))
    }

    @Test fun validLeadingZeroAndTimeoutPreserveExistingInputBehavior() {
        val entry = ColumnDigits<Any>()
        val hours = Any()
        assertEquals(ColumnDigits.Action.WAIT_PREFIX, entry.appendNumber(hours, 0, 1L, 8).action(1, 12))
        assertEquals(ColumnDigits.Action.ACCEPT, entry.appendNumber(hours, 7, 2L, 8).action(1, 12))
        entry.clear()
        assertEquals(ColumnDigits.Action.PREVIEW, entry.appendNumber(hours, 2, 4L, 8).action(0, 23))
        val later = entry.appendNumber(hours, 9, 2000L, 2)
        assertEquals(ColumnDigits.Action.ACCEPT, later.action(0, 23))
        assertEquals(2, later.originalValue)
    }
}
