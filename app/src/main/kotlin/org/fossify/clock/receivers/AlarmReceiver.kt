package org.fossify.clock.receivers

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import org.fossify.clock.extensions.alarmController
import org.fossify.clock.extensions.goAsync
import org.fossify.clock.extensions.retireUpcomingAlarm
import org.fossify.clock.helpers.ALARM_ID

/**
 * Receiver responsible for sounding alarms. It is also responsible for hiding the
 * upcoming alarm notification and scheduling the next occurrence.
 */
class AlarmReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val id = intent.getIntExtra(ALARM_ID, -1)
        if (id == -1) return

        // Ringing and its own scheduling must never wait for optional notice cleanup.
        goAsync {
            context.alarmController.onAlarmTriggered(id)
            runCatching { context.retireUpcomingAlarm(id, dueOnly = true) }
        }
    }
}
