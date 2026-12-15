package org.fossify.clock.activities

import android.content.Intent
import android.provider.AlarmClock
import org.fossify.clock.helpers.*
import org.fossify.commons.activities.BaseSplashActivity

class SplashActivity : BaseSplashActivity() {
    override fun initActivity() {
        val request = intent
        val route = clockLaunchRoute(request?.action, request?.hasExtra(OPEN_TAB) == true)
        val destination = when (route) {
            ClockLaunchRoute.ALARMS -> Intent(this, MainActivity::class.java).putExtra(OPEN_TAB, TAB_ALARM)
            ClockLaunchRoute.TIMERS -> Intent(this, MainActivity::class.java).putExtra(OPEN_TAB, TAB_TIMER)
            ClockLaunchRoute.STOPWATCH -> Intent(this, MainActivity::class.java)
                .putExtra(OPEN_TAB, TAB_STOPWATCH)
                .putExtra(TOGGLE_STOPWATCH, request?.getBooleanExtra(TOGGLE_STOPWATCH, false) == true)
            ClockLaunchRoute.PLATFORM_COMMAND -> Intent(request).setClass(this, IntentHandlerActivity::class.java)
            ClockLaunchRoute.TAB -> Intent(this, MainActivity::class.java).apply {
                val tab = request?.getIntExtra(OPEN_TAB, TAB_CLOCK) ?: TAB_CLOCK
                putExtra(OPEN_TAB, tab)
                if (tab == TAB_TIMER) putExtra(TIMER_ID, request?.getIntExtra(TIMER_ID, INVALID_TIMER_ID) ?: INVALID_TIMER_ID)
            }
            ClockLaunchRoute.HOME -> Intent(this, MainActivity::class.java)
        }
        startActivity(destination)
        finish()
    }
}

internal enum class ClockLaunchRoute { HOME, ALARMS, TIMERS, STOPWATCH, PLATFORM_COMMAND, TAB }

/** Explicit platform commands take priority over navigation hints carried in extras. */
internal fun clockLaunchRoute(action: String?, hasTab: Boolean): ClockLaunchRoute = when (action) {
    AlarmClock.ACTION_SHOW_ALARMS -> ClockLaunchRoute.ALARMS
    AlarmClock.ACTION_SHOW_TIMERS -> ClockLaunchRoute.TIMERS
    STOPWATCH_TOGGLE_ACTION -> ClockLaunchRoute.STOPWATCH
    AlarmClock.ACTION_SET_ALARM, AlarmClock.ACTION_SET_TIMER,
    AlarmClock.ACTION_DISMISS_ALARM, AlarmClock.ACTION_DISMISS_TIMER -> ClockLaunchRoute.PLATFORM_COMMAND
    else -> if (hasTab) ClockLaunchRoute.TAB else ClockLaunchRoute.HOME
}
