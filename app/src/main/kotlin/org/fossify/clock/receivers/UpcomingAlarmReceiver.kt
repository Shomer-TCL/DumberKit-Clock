package org.fossify.clock.receivers

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import org.fossify.clock.R
import org.fossify.clock.extensions.config
import org.fossify.clock.extensions.eligibleUpcomingAlarm
import org.fossify.clock.extensions.getOpenAlarmTabIntent
import org.fossify.clock.extensions.goAsync
import org.fossify.clock.extensions.ownedSkipIntent
import org.fossify.clock.extensions.upcomingAlarmLock
import org.fossify.clock.extensions.upcomingAlarmOccurrence
import org.fossify.clock.extensions.upcomingAlarmTag
import org.fossify.clock.helpers.FORMAT_12H
import org.fossify.clock.helpers.FORMAT_24H
import org.fossify.clock.helpers.UPCOMING_ALARM_CHANNEL_ID
import org.fossify.clock.helpers.UPCOMING_ALARM_NOTIFICATION_ID
import org.fossify.commons.extensions.notificationManager
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

/** A notice can show and dismiss only the same owned occurrence. */
class UpcomingAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val occurrence = intent.upcomingAlarmOccurrence() ?: return
        goAsync {
            synchronized(upcomingAlarmLock) {
                val alarm = context.eligibleUpcomingAlarm(occurrence) ?: return@synchronized
                val at = Calendar.getInstance().apply { timeInMillis = occurrence.triggerMillis }
                val dayIndex = (at.get(Calendar.DAY_OF_WEEK) + 5) % 7
                val day = context.resources.getStringArray(org.fossify.commons.R.array.week_days_short)[dayIndex]
                val pattern = if (context.config.use24HourFormat) FORMAT_24H else FORMAT_12H
                val time = SimpleDateFormat(pattern, Locale.getDefault()).format(at.time)
                val text = "$day $time" + if (alarm.label.isBlank()) "" else " · ${alarm.label}"
                val notifications = context.notificationManager

                NotificationChannel(
                    UPCOMING_ALARM_CHANNEL_ID,
                    context.getString(R.string.upcoming_alarm),
                    NotificationManager.IMPORTANCE_DEFAULT
                ).apply {
                    setBypassDnd(true)
                    setSound(null, null)
                    notifications.createNotificationChannel(this)
                }

                val notification = NotificationCompat.Builder(context, UPCOMING_ALARM_CHANNEL_ID)
                    .setContentTitle(context.getString(R.string.upcoming_alarm))
                    .setContentText(text)
                    .setSmallIcon(R.drawable.ic_alarm_vector)
                    .setPriority(Notification.PRIORITY_LOW)
                    .addAction(0, context.getString(org.fossify.commons.R.string.dismiss), context.ownedSkipIntent(occurrence))
                    .setContentIntent(context.getOpenAlarmTabIntent())
                    .setSound(null)
                    .setAutoCancel(true)
                    .setChannelId(UPCOMING_ALARM_CHANNEL_ID)
                    .build()

                notifications.notify(upcomingAlarmTag(occurrence.alarmId), UPCOMING_ALARM_NOTIFICATION_ID, notification)
            }
        }
    }
}
