package org.fossify.clock.helpers

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class AlarmRegistrationTest {
    @Test fun rejectedAlarmDoesNotScheduleANotice() {
        var noticeCalled = false
        val result = registerAlarmAndNotice({ throw SecurityException() }, { noticeCalled = true })
        assertEquals(AlarmRegistration.FAILED, result)
        assertFalse(noticeCalled)
    }

    @Test fun optionalNoticeFailureDoesNotMisreportTheAlarmAsAbsent() {
        val result = registerAlarmAndNotice({}, { error("optional notice unavailable") })
        assertEquals(AlarmRegistration.ALARM_ONLY, result)
    }

    @Test fun successfulRegistrationCallsAlertBeforeNotice() {
        val order = mutableListOf<String>()
        val result = registerAlarmAndNotice({ order += "alarm" }, { order += "notice" })
        assertEquals(listOf("alarm", "notice"), order)
        assertEquals(AlarmRegistration.COMPLETE, result)
    }
}
