package org.fossify.clock.helpers

import org.fossify.clock.models.Timer
import org.fossify.clock.models.TimerState
import org.fossify.commons.helpers.EVERY_DAY_BIT
import org.junit.Assert.*
import org.junit.Test

class BackupConfigurationValidationTest {
    @Test fun alarmAcceptsLocalClockBoundariesAndLegalDaySelections() {
        assertTrue(isRestorableAlarmTime(0, TODAY_BIT))
        assertTrue(isRestorableAlarmTime(1439, TOMORROW_BIT))
        assertTrue(isRestorableAlarmTime(60, EVERY_DAY_BIT))
        assertTrue(isRestorableAlarmTime(60, EVERY_DAY_BIT and -EVERY_DAY_BIT))
    }

    @Test fun alarmRejectsTimesThatWouldNormalizeAndInvalidDayMasks() {
        assertFalse(isRestorableAlarmTime(-1, TODAY_BIT))
        assertFalse(isRestorableAlarmTime(1440, TOMORROW_BIT))
        assertFalse(isRestorableAlarmTime(600, -3))
        assertFalse(isRestorableAlarmTime(600, 0))
        assertFalse(isRestorableAlarmTime(600, EVERY_DAY_BIT or (1 shl 20)))
    }

    @Test fun duplicateTimerIgnoresRuntimeIdentityButNotTemporaryBehaviour() {
        val preset = Timer(null, 45, TimerState.Idle, false, "", "", "Tea", 28)
        val prior = preset.copy(id = 5, state = TimerState.Finished, channelId = "discard")
        assertTrue(isRestoredTimerAlreadyPresent(preset, listOf(prior)))
        assertFalse(isRestoredTimerAlreadyPresent(preset, listOf(prior.copy(oneShot = true))))
        assertFalse(isRestoredTimerAlreadyPresent(preset.copy(createdAt = 29), listOf(prior)))
    }
}
