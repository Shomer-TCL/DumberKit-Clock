package org.fossify.clock.helpers

import org.fossify.clock.models.Alarm
import org.junit.Assert.*
import org.junit.Test

class AlarmChooserOwnershipTest {
    private val row = Alarm(7, 450, TODAY_BIT, true, false, "", "", "Work")

    @Test fun chooserSelectionRequiresTheSameEnabledSnapshot() {
        assertTrue(canSkipAlarmRow(row.copy(), row))
        assertFalse(canSkipAlarmRow(row.copy(timeInMinutes = 500), row))
        assertFalse(canSkipAlarmRow(row.copy(id = 8), row))
        assertFalse(canSkipAlarmRow(row.copy(isEnabled = false), row))
    }

    @Test fun ordinaryIdSelectedPathStillRequiresAnEnabledRow() {
        assertTrue(canSkipAlarmRow(row, null))
        assertFalse(canSkipAlarmRow(row.copy(isEnabled = false), null))
    }
}
