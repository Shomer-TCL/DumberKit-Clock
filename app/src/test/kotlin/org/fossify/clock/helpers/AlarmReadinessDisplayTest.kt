package org.fossify.clock.helpers

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AlarmReadinessDisplayTest {
    @Test
    fun revokingAccessAfterReadinessReturnsASettingsActionAgain() {
        fun read(fullScreenAllowed: Boolean) =
            assessAlarmReadiness(34, true, true, false, fullScreenAllowed)

        assertNull(read(true).nextSetting)
        assertEquals(AlarmReadinessSetting.FULL_SCREEN_ALERTS, read(false).nextSetting)
        assertNull(read(true).nextSetting)
    }

    @Test
    fun settingsWiresNeutralBlockedCopyAndRestoresDpadAvailability() {
        // Source wiring guard only; this host suite does not instantiate SettingsActivity.
        val source = requireNotNull(
            generateSequence(File(System.getProperty("user.dir")).canonicalFile) { it.parentFile }
                .flatMap { sequenceOf(it.resolve("src/main"), it.resolve("app/src/main")) }
                .firstOrNull { it.resolve("res/values/dpad_strings.xml").isFile },
        )
        val settings = source.resolve("kotlin/org/fossify/clock/activities/SettingsActivity.kt").readText()
        val readiness = settings.substringAfter("private fun setupAlarmReadiness()")
            .substringBefore("private fun openAlarmReadinessSetting")
        val resume = settings.substringAfter("override fun onResume()").substringBefore("private fun")
        val strings = source.resolve("res/values/dpad_strings.xml").readText()

        assertTrue(resume.contains("setupAlarmReadiness()"))
        assertTrue(readiness.contains("AlarmAccess.BLOCKED -> R.string.dpad_alarm_access_blocked"))
        assertTrue(readiness.contains("row.isClickable = nextSetting != null"))
        assertTrue(readiness.contains("row.isFocusable = nextSetting != null"))
        assertTrue(strings.contains("<string name=\"dpad_alarm_access_blocked\">Not allowed</string>"))
    }
}
