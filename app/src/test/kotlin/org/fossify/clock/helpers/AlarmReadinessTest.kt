package org.fossify.clock.helpers

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AlarmReadinessTest {
    @Test
    fun android11ShowsNoWarningsForUnavailableSpecialPermissions() {
        val readiness = assessAlarmReadiness(30, false, true, false, false)
        assertEquals(AlarmAccess.NOT_REQUIRED, readiness.exactAlarms)
        assertEquals(AlarmAccess.ALLOWED, readiness.notifications)
        assertEquals(AlarmAccess.NOT_REQUIRED, readiness.fullScreenAlerts)
        assertNull(readiness.nextSetting)
    }

    @Test
    fun android12And12LExposeExactAlarmSettingsWhenBlocked() {
        for (sdk in 31..32) {
            val readiness = assessAlarmReadiness(sdk, false, false, false, false)
            assertEquals(AlarmAccess.BLOCKED, readiness.exactAlarms)
            assertEquals(AlarmReadinessSetting.EXACT_ALARMS, readiness.nextSetting)
        }
    }

    @Test
    fun android13DoesNotSuggestGrantingTheExactAlarmSpecialPermission() {
        val readiness = assessAlarmReadiness(33, false, true, false, false)
        assertEquals(AlarmAccess.BLOCKED, readiness.exactAlarms)
        assertEquals(AlarmAccess.NOT_REQUIRED, readiness.fullScreenAlerts)
        assertNull(readiness.nextSetting)
    }

    @Test
    fun appNotificationSettingsComeBeforeChannelAndFullScreenSettings() {
        val readiness = assessAlarmReadiness(34, true, false, true, false)
        assertEquals(AlarmAccess.BLOCKED, readiness.notifications)
        assertEquals(AlarmAccess.BLOCKED, readiness.fullScreenAlerts)
        assertEquals(AlarmReadinessSetting.APP_NOTIFICATIONS, readiness.nextSetting)
    }

    @Test
    fun blockedAlarmChannelHasItsOwnSettings() {
        val readiness = assessAlarmReadiness(34, true, true, true, false)
        assertEquals(AlarmAccess.BLOCKED, readiness.notifications)
        assertEquals(AlarmReadinessSetting.ALARM_CHANNEL, readiness.nextSetting)
    }

    @Test
    fun android14FullScreenSettingsAreOnlyOfferedWhenNeeded() {
        val blocked = assessAlarmReadiness(34, true, true, false, false)
        assertEquals(AlarmReadinessSetting.FULL_SCREEN_ALERTS, blocked.nextSetting)
        val allowed = assessAlarmReadiness(34, true, true, false, true)
        assertEquals(AlarmAccess.ALLOWED, allowed.fullScreenAlerts)
        assertNull(allowed.nextSetting)
    }
}
