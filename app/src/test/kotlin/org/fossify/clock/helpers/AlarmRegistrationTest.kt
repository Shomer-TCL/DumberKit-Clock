package org.fossify.clock.helpers

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class AlarmRegistrationTest {
    @Test fun expiredOrMalformedRestoredAlarmCannotReachScheduler() {
        org.junit.Assert.assertNull(futureAlarmTrigger(480, 2999L, 3000L))
        org.junit.Assert.assertNull(futureAlarmTrigger(480, 3000L, 3000L))
        org.junit.Assert.assertNull(futureAlarmTrigger(-1, 3001L, 3000L))
        org.junit.Assert.assertNull(futureAlarmTrigger(1440, 3001L, 3000L))
        org.junit.Assert.assertEquals(3001L, futureAlarmTrigger(480, 3001L, 3000L))
    }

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
