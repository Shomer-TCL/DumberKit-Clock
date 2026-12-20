package org.fossify.clock.helpers

import org.fossify.clock.models.Alarm
import org.junit.Assert.*
import org.junit.Test

class ExactAlarmDeletionTest {
    private val alarm = Alarm(2, 390, TODAY_BIT, true, false, "", "", "Morning")

    @Test fun changedOrMissingRowCannotBeDeleted() {
        assertFalse(deleteExactAlarmRow(alarm, alarm.copy(label = "New"), { error("must not delete") }, { error("must not cancel") }))
        assertFalse(deleteExactAlarmRow(alarm, null, { error("must not delete") }, { error("must not cancel") }))
    }

    @Test fun aRejectedWriteCannotCancelAnAlarm() {
        assertFalse(deleteExactAlarmRow(alarm, alarm.copy(), { false }, { error("must not cancel") }))
    }

    @Test fun successfulDeleteHasOrderedEffectsOnExactRows() {
        val calls = mutableListOf<String>()
        assertTrue(deleteExactAlarmRow(alarm, alarm.copy(), { calls.add("delete:${it.id}") }, { calls.add("cancel:${it.id}") }))
        assertEquals(listOf("delete:2", "cancel:2"), calls)
    }
}
