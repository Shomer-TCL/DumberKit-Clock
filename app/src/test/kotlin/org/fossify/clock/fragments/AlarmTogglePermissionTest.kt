package org.fossify.clock.fragments

import org.junit.Assert.assertEquals
import org.junit.Test

class AlarmTogglePermissionTest {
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
