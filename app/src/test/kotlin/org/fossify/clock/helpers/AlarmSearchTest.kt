package org.fossify.clock.helpers

import org.junit.Assert.*
import org.junit.Test

class AlarmSearchTest {
    @Test fun nextChoosesActualFutureOccurrenceWithoutGlobalSystemAlarm() {
        val expired = UpcomingAppAlarm(4, 999, "a")
        val later = UpcomingAppAlarm(5, 1100, "b")
        val snoozed = UpcomingAppAlarm(9, 1003, "c")
        assertNull(earliestAppAlarm(emptyList(), 1000))
        assertNull(earliestAppAlarm(listOf(expired), 1000))
        assertEquals(snoozed, earliestAppAlarm(listOf(later, expired, snoozed), 1000))
        assertEquals(later, earliestAppAlarm(listOf(later.copy(id = 6), later), 1000))
    }

    @Test fun noonMidnightAndMalformedFiltersAreDistinguished() {
        assertTrue(matchesAlarmClockTime(5, 12, 5, false))
        assertTrue(matchesAlarmClockTime(12 * 60 + 5, 12, 5, true))
        assertFalse(matchesAlarmClockTime(12 * 60 + 5, 12, 5, false))
        assertTrue(matchesAlarmClockTime(18 * 60 + 5, 18, 5, true))
        assertFalse(matchesAlarmClockTime(18 * 60 + 5, 18, 5, false))
        assertFalse(matchesAlarmClockTime(5, -1, null, null))
        assertFalse(matchesAlarmClockTime(5, null, 60, null))
    }
}
