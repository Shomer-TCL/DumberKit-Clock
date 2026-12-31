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

    @Test fun retainedAlarmUpdatesRequireSameIdentityAndEveryNonstateField() {
        val original = org.fossify.clock.models.Alarm(7, 485, 127, false, false, "", "", "Recurring")
        val enabled = original.copy(isEnabled = true)
        org.junit.Assert.assertTrue(isAlarmStateOnlyChange(original, enabled))
        org.junit.Assert.assertTrue(isAlarmStateOnlyChange(enabled, original))
        org.junit.Assert.assertTrue(isAlarmStateOnlyChange(original, original))
        for (different in listOf(
            enabled.copy(id = 8), enabled.copy(days = 64), enabled.copy(timeInMinutes = 486),
            enabled.copy(label = "Other"), enabled.copy(vibrate = true),
            enabled.copy(soundUri = "changed"), enabled.copy(soundTitle = "changed"),
            enabled.copy(oneShot = true)
        )) org.junit.Assert.assertFalse(isAlarmStateOnlyChange(original, different))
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
