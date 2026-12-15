package org.fossify.clock.fragments

import org.junit.Assert.assertEquals
import org.junit.Test

class AlarmTogglePermissionTest {
    @Test fun oneTimeAlarmDayChangesOnlyInAnAcceptedDraft() {
        val previous = org.fossify.clock.models.Alarm(7, 485, -2, false, false, "", "", "Order")
        val enabled = alarmToggleDraft(previous, previous, true, 480)!!
        assertEquals(-1, enabled.days)
        assertEquals(true, enabled.isEnabled)
        assertEquals(-2, previous.days)
        assertEquals(-2, alarmToggleDraft(previous, previous, true, 490)?.days)
    }

    @Test fun aLaterEditOrMissingRowCannotBeOverwrittenByAnEarlierPermissionResult() {
        val previous = org.fossify.clock.models.Alarm(7, 485, -2, false, false, "", "", "Order")
        org.junit.Assert.assertNull(alarmToggleDraft(previous, previous.copy(label = "New"), true, 480))
        org.junit.Assert.assertNull(alarmToggleDraft(previous, null, true, 480))
        org.junit.Assert.assertNull(alarmToggleDraft(previous, previous, false, 480))
    }

    @Test fun disablingNeverPromptsAndAppliesImmediately() {
        val events = mutableListOf<String>()
        dispatchAlarmToggle(
            enabling = false,
            requestPermission = { error("Disable must not request notification access") },
            applyToggle = { events += "apply" },
            onDenied = { events += "denied" },
        )
        assertEquals(listOf("apply"), events)
    }

    @Test fun enablingWaitsAndOnlyAppliesOnGrant() {
        val events = mutableListOf<String>()
        val replies = mutableListOf<(Boolean) -> Unit>()
        repeat(2) {
            dispatchAlarmToggle(true, { replies += it }, { events += "apply" }, { events += "denied" })
        }
        assertEquals(emptyList<String>(), events)
        replies[0](false)
        replies[1](true)
        assertEquals(listOf("denied", "apply"), events)
    }
}
