package org.fossify.clock.extensions

import org.junit.Assert.*
import org.junit.Test

class AlarmSummaryTextTest {
    @Test fun unavailableReadIsDifferentFromNoUpcomingAlarm() {
        assertNull(alarmSummaryText<Int>(null) { error("must not run") })
        assertEquals("", alarmSummaryText(emptyList<Int>()) { error("must not run") })
        assertEquals("Tue 08:40", alarmSummaryText(listOf(1)) { "Tue 08:40" })
    }

    @Test fun failedFormattingDoesNotPublishAnEmptySummary() {
        assertNull(alarmSummaryText(listOf(1)) { error("synthetic") })
    }
}
