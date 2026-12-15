package org.fossify.clock.helpers

import java.util.Calendar
import org.junit.Assert.assertEquals
import org.junit.Test

class AlarmWeekdayBitsTest {
    @Test fun repeatedWeekdayDoesNotSelectAnotherDay() {
        assertEquals(
            getBitForCalendarDay(Calendar.MONDAY),
            getBitsForCalendarDays(listOf(Calendar.MONDAY, Calendar.MONDAY)),
        )
    }

    @Test fun distinctWeekdaysStaySelectedAndUnknownValuesRemainIgnored() {
        val expected = getBitForCalendarDay(Calendar.FRIDAY) or getBitForCalendarDay(Calendar.SUNDAY)
        assertEquals(expected, getBitsForCalendarDays(listOf(Calendar.SUNDAY, 0, Calendar.FRIDAY)))
        assertEquals(0, getBitsForCalendarDays(emptyList()))
    }
}
