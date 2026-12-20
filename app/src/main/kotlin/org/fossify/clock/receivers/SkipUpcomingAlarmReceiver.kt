package org.fossify.clock.receivers

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.Looper
import org.fossify.clock.R
import org.fossify.clock.extensions.alarmController
import org.fossify.clock.extensions.goAsync
import org.fossify.clock.extensions.upcomingAlarmOccurrence
import org.fossify.commons.extensions.toast

/** Old PendingIntents and edited, disabled, canceled, or fired alarms are never dismissal targets. */
class SkipUpcomingAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val occurrence = intent.upcomingAlarmOccurrence()
        goAsync {
            if (occurrence == null || !context.alarmController.skipNextOccurrence(occurrence)) {
                Handler(Looper.getMainLooper()).post { context.toast(R.string.dpad_alarm_notice_no_longer_current) }
            }
        }
    }
}
