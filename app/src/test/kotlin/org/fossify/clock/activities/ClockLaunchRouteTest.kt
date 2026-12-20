package org.fossify.clock.activities

import android.content.Intent
import android.provider.AlarmClock
import org.fossify.clock.helpers.STOPWATCH_TOGGLE_ACTION
import org.junit.Assert.assertEquals
import org.junit.Test

class ClockLaunchRouteTest {
    @Test fun platformCommandsDoNotGetSwallowedByTabHints() {
        for (action in listOf(AlarmClock.ACTION_SET_ALARM, AlarmClock.ACTION_SET_TIMER,
            AlarmClock.ACTION_DISMISS_ALARM, AlarmClock.ACTION_DISMISS_TIMER)) {
            assertEquals(ClockLaunchRoute.PLATFORM_COMMAND, clockLaunchRoute(action, true))
            assertEquals(ClockLaunchRoute.PLATFORM_COMMAND, clockLaunchRoute(action, false))
        }
    }

    @Test fun explicitDisplayAndShortcutRoutesWinOverTabHints() {
        assertEquals(ClockLaunchRoute.ALARMS, clockLaunchRoute(AlarmClock.ACTION_SHOW_ALARMS, true))
        assertEquals(ClockLaunchRoute.TIMERS, clockLaunchRoute(AlarmClock.ACTION_SHOW_TIMERS, true))
        assertEquals(ClockLaunchRoute.STOPWATCH, clockLaunchRoute(STOPWATCH_TOGGLE_ACTION, true))
    }

    @Test fun internalNavigationAndHomeKeepTheirFallbacks() {
        assertEquals(ClockLaunchRoute.TAB, clockLaunchRoute(Intent.ACTION_MAIN, true))
        assertEquals(ClockLaunchRoute.HOME, clockLaunchRoute(Intent.ACTION_MAIN, false))
        assertEquals(ClockLaunchRoute.HOME, clockLaunchRoute(null, false))
    }
}
