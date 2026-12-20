package org.fossify.clock.helpers

import org.fossify.clock.extensions.SkippedAlarm
import org.fossify.clock.extensions.futureMatchingSnooze
import org.junit.Assert.*
import org.junit.Test

class AlarmSnoozeTest {
    @Test fun matchingFutureSnoozeSurvivesReRegistrationButExpiredOrEditedRecordDoesNot() {
        val signature = "a".repeat(64)
        val record = SkippedAlarm(signature, 360_000L)
        assertEquals(360_000L, futureMatchingSnooze(SkippedAlarm.decode(record.encode()), signature, 300_000L))
        assertNull(futureMatchingSnooze(record, signature, 360_000L))
        assertNull(futureMatchingSnooze(record, "b".repeat(64), 300_000L))
    }

    @Test fun onlyPositiveSnoozeDurationsProduceFutureTriggers() {
        assertEquals(181_000L, snoozeTrigger(1000L, 3))
        assertNull(snoozeTrigger(1000L, -1))
        assertNull(snoozeTrigger(1000L, 0))
        assertNull(snoozeTrigger(Long.MAX_VALUE, 1))
        assertEquals(1, snoozeMinutesFromPicker(0))
        assertEquals(4, snoozeMinutesFromPicker(245))
    }
}
