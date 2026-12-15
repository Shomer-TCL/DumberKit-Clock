package org.fossify.clock.activities

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WidgetConfigurationLaunchTest {
    @Test fun nonpositiveIdDoesNotStartWidgetConfiguration() {
        for (id in listOf(Int.MIN_VALUE, -1, 0)) {
            val launch = WidgetConfigurationLaunch.from(id, customizingColors = false)
            assertEquals(WidgetConfigurationLaunch.INVALID, launch)
            assertFalse(launch.shouldApplyDigitalDefaults(alreadySetUp = false, isSimplePhone = true))
        }
    }

    @Test fun colorsOnlyIsAvailableWithoutAWidgetAndDoesNotUseFirstSetup() {
        for (id in listOf(0, 17)) {
            val launch = WidgetConfigurationLaunch.from(id, customizingColors = true)
            assertEquals(WidgetConfigurationLaunch.COLORS, launch)
            assertFalse(launch.shouldApplyDigitalDefaults(alreadySetUp = false, isSimplePhone = true))
        }
    }

    @Test fun positiveIdKeepsSimplePhoneFirstSetupOnly() {
        val launch = WidgetConfigurationLaunch.from(17, customizingColors = false)
        assertEquals(WidgetConfigurationLaunch.WIDGET, launch)
        assertTrue(launch.shouldApplyDigitalDefaults(alreadySetUp = false, isSimplePhone = true))
        assertFalse(launch.shouldApplyDigitalDefaults(alreadySetUp = true, isSimplePhone = true))
        assertFalse(launch.shouldApplyDigitalDefaults(alreadySetUp = false, isSimplePhone = false))
    }
}
