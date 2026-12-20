package org.fossify.clock.dialogs

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class AlarmChoiceTextTest {
    @Test fun duplicateLabelsRetainTimeAndRepeatDetails() {
        assertEquals("Work\n07:30\nMon, Wed", alarmChoiceText("Work", "07:30", "Mon, Wed"))
        assertNotEquals(alarmChoiceText("Work", "07:30", "Mon"), alarmChoiceText("Work", "08:00", "Mon"))
        assertNotEquals(alarmChoiceText("Work", "07:30", "Mon"), alarmChoiceText("Work", "07:30", "Tue"))
    }

    @Test fun unlabeledAlarmsStillShowTheTimeAndDay() {
        assertEquals("07:30\nToday", alarmChoiceText("  ", "07:30", "Today"))
    }
}
