package org.fossify.clock.extensions

import org.fossify.clock.helpers.getBitForCalendarDay
import org.fossify.clock.helpers.nextAlarmAfter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

class RecurringAlarmSkipTest {
    private val signature = "a".repeat(64)

    private fun utc(day: Int, hour: Int): Calendar = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
        clear()
        set(2026, Calendar.DECEMBER, day, hour, 0, 0)
    }

    @Test fun skippingOnlyWeekdaySchedulesFollowingWeekNotNever() {
        val now = utc(14, 6) // Monday before its 7:00 occurrence.
        val cutoff = SkippedAlarm(signature, utc(14, 7).timeInMillis)
        val days = getBitForCalendarDay(Calendar.MONDAY)
        assertEquals(utc(21, 7), nextAlarmAfter(420, days, recurrenceReference(now, cutoff, signature)))
    }

    @Test fun skippingTomorrowsOccurrencePreservesTheFollowingDayAndTheWeekdayMask() {
        val now = utc(14, 8)
        val cutoff = SkippedAlarm(signature, utc(15, 7).timeInMillis)
        val days = getBitForCalendarDay(Calendar.TUESDAY) or getBitForCalendarDay(Calendar.WEDNESDAY)
        assertEquals(utc(15, 7), nextAlarmAfter(420, days, now))
        assertEquals(utc(16, 7), nextAlarmAfter(420, days, recurrenceReference(now, cutoff, signature)))
        assertEquals(utc(14, 8), now)
    }

    @Test fun editedAndExpiredSkipRecordsDoNotSuppressCurrentSchedule() {
        val now = utc(16, 6)
        assertSame(now, recurrenceReference(now, SkippedAlarm(signature, utc(15, 7).timeInMillis), signature))
        assertSame(now, recurrenceReference(now, SkippedAlarm("b".repeat(64), utc(17, 7).timeInMillis), signature))
    }

    @Test fun savedRecordRoundTripsAndMalformedRecordsDoNotSuppressAlarms() {
        val record = SkippedAlarm(signature, utc(15, 7).timeInMillis)
        assertEquals(record, SkippedAlarm.decode(record.encode()))
        assertNull(SkippedAlarm.decode("bad"))
        assertNull(SkippedAlarm.decode("$signature:-1"))
    }

    @Test fun skippingTheSpringForwardOccurrenceDoesNotShiftTheFollowingWallClockTime() {
        val zone = TimeZone.getTimeZone("America/New_York")
        val before = Calendar.getInstance(zone).apply {
            clear()
            set(2026, Calendar.MARCH, 8, 1, 0, 0)
        }
        val nextDays = getBitForCalendarDay(Calendar.SUNDAY) or getBitForCalendarDay(Calendar.MONDAY)
        val spring = requireNotNull(nextAlarmAfter(150, nextDays, before))
        val cutoff = SkippedAlarm(signature, spring.timeInMillis)
        val following = requireNotNull(nextAlarmAfter(150, nextDays, recurrenceReference(before, cutoff, signature)))
        assertEquals(Calendar.MONDAY, following.get(Calendar.DAY_OF_WEEK))
        assertEquals(2, following.get(Calendar.HOUR_OF_DAY))
        assertEquals(30, following.get(Calendar.MINUTE))
    }
}
