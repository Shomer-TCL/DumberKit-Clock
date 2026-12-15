package org.fossify.clock.helpers

import android.app.Application
import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.Looper
import org.fossify.clock.R
import org.fossify.clock.extensions.cancelAlarmClock
import org.fossify.clock.extensions.forgetSnooze
import org.fossify.clock.extensions.rememberSnooze
import org.fossify.clock.extensions.snoozedAlarmTime
import org.fossify.commons.extensions.toast
import org.fossify.clock.extensions.eligibleUpcomingAlarm
import org.fossify.clock.extensions.noticeSignature
import org.fossify.clock.extensions.nextUnskippedAlarmTime
import org.fossify.clock.extensions.rememberRecurringSkip
import org.fossify.clock.extensions.registeredUpcomingAlarmTime
import org.fossify.clock.extensions.upcomingAlarmLock
import org.fossify.clock.extensions.dbHelper
import org.fossify.clock.extensions.setupAlarmClock
import org.fossify.clock.extensions.showRemainingTimeMessage
import org.fossify.clock.extensions.updateWidgets
import org.fossify.clock.models.Alarm
import org.fossify.clock.models.AlarmEvent
import org.fossify.clock.services.AlarmService
import org.fossify.commons.extensions.showErrorToast
import org.fossify.commons.helpers.ensureBackgroundThread
import org.greenrobot.eventbus.EventBus
import java.util.Calendar

/**
 * Centralized class for handling alarm operations including dismissal, cancellation, scheduling,
 * and state management.
 */
class AlarmController(
    private val context: Application,
    private val db: DBHelper,
    private val bus: EventBus,
) {
    /**
     * Reschedules all enabled alarms.
     * Skips rescheduling one-time alarms that were set for today but whose time has already passed,
     * and potentially upcoming alarms for today depending on the logic in `scheduleNextOccurrence`.
     */
    fun rescheduleEnabledAlarms() {
        db.getEnabledAlarms().forEach { scheduleNextOccurrence(it, false) }
    }

    /**
     * Schedules the next occurrence of the given alarm based on its properties (time, repetition).
     *
     * @param alarm The alarm to schedule.
     * @param showToasts If true, a remaining time toast will be shown for the alarm.
     */
    fun scheduleNextOccurrence(alarm: Alarm, showToasts: Boolean = false) {
        ensureBackgroundThread {
            scheduleNextAlarm(alarm, showToasts)
            notifyObservers()
        }
    }

    /**
     * Skips (cancels) the *next scheduled occurrence* of an alarm before it rings.
     * If the alarm is repeating, it cancels the upcoming alert and schedules the *following*
     * occurrence based on repetition rules. If the alarm is a one-time alarm, it cancels and
     * disables or deletes it.
     *
     * @param alarmId The ID of the upcoming alarm trigger to skip/cancel.
     */
    fun skipNextOccurrence(alarmId: Int) = skipNextOccurrence(alarmId, expected = null)

    /** A chooser decision belongs to the displayed alarm, not a newer edit of its row. */
    internal fun skipSelectedAlarm(expected: Alarm) = skipNextOccurrence(expected.id, expected.copy())

    private fun skipNextOccurrence(alarmId: Int, expected: Alarm?) {
        ensureBackgroundThread {
            val skipped = synchronized(upcomingAlarmLock) {
                val alarm = db.getAlarmWithId(alarmId)?.takeIf { canSkipAlarmRow(it, expected) }
                    ?: return@synchronized false
                val trigger = if (alarm.isRecurring()) {
                    context.snoozedAlarmTime(alarm, System.currentTimeMillis())
                        ?: context.registeredUpcomingAlarmTime(alarm)
                        ?: context.nextUnskippedAlarmTime(alarm)?.timeInMillis
                } else {
                    null
                }
                skipAlarm(alarm, trigger)
            }
            if (skipped) notifyObservers()
        }
    }

    internal fun skipNextOccurrence(occurrence: UpcomingAlarmOccurrence): Boolean {
        val skipped = synchronized(upcomingAlarmLock) {
            val alarm = context.eligibleUpcomingAlarm(occurrence) ?: return@synchronized false
            skipAlarm(alarm, occurrence.triggerMillis)
        }
        if (skipped) notifyObservers()
        return skipped
    }

    internal fun nextAppAlarm(): UpcomingAppAlarm? = synchronized(upcomingAlarmLock) {
        val now = Calendar.getInstance()
        val entries = db.getEnabledAlarms().mapNotNull { alarm ->
            currentTrigger(alarm, now)?.let { UpcomingAppAlarm(alarm.id, it, alarm.noticeSignature()) }
        }
        earliestAppAlarm(entries, now.timeInMillis)
    }

    internal fun skipExpectedAlarm(expected: UpcomingAppAlarm) {
        val skipped = synchronized(upcomingAlarmLock) {
            val alarm = db.getAlarmWithId(expected.id)?.takeIf { it.isEnabled } ?: return@synchronized false
            if (expected.signature != alarm.noticeSignature() || expected.trigger != currentTrigger(alarm, Calendar.getInstance())) {
                return@synchronized false
            }
            skipAlarm(alarm, expected.trigger)
        }
        if (skipped) notifyObservers()
    }

    private fun currentTrigger(alarm: Alarm, now: Calendar): Long? = futureAlarmTrigger(
        alarm.timeInMinutes,
        context.snoozedAlarmTime(alarm, now.timeInMillis)
            ?: context.registeredUpcomingAlarmTime(alarm)
            ?: context.nextUnskippedAlarmTime(alarm, now)?.timeInMillis,
        now.timeInMillis,
    )

    private fun skipAlarm(alarm: Alarm, triggerMillis: Long?): Boolean {
        if (alarm.isRecurring()) {
            // Save the occurrence first. If storage fails, leave the existing alarm alone.
            if (triggerMillis == null || !context.rememberRecurringSkip(alarm, triggerMillis)) return false
            context.forgetSnooze(alarm.id)
            context.cancelAlarmClock(alarm)
            scheduleNextAlarm(alarm)
        } else {
            context.forgetSnooze(alarm.id)
            context.cancelAlarmClock(alarm)
            disableOrDeleteOneTimeAlarm(alarm)
        }
        return true
    }

    /**
     * Handles the triggering of an alarm.
     * If the alarm is repeating, it schedules the next occurrence immediately.
     * Then, it starts the service for sounding the alarm.
     *
     * @param alarmId The ID of the alarm that was triggered.
     */
    fun onAlarmTriggered(alarmId: Int) {
        ensureBackgroundThread {
            val alarm = synchronized(upcomingAlarmLock) {
                val current = db.getAlarmWithId(alarmId)?.takeIf { it.isEnabled } ?: return@synchronized null
                // A concurrently accepted snooze owns the next alert, not the already-dispatched old occurrence.
                if (context.snoozedAlarmTime(current, System.currentTimeMillis()) != null) return@synchronized null
                context.forgetSnooze(alarmId)
                if (current.isRecurring()) scheduleNextAlarm(current)
                current
            }
            if (alarm != null) {
                sendIntentToService(AlarmService.ACTION_START_ALARM, alarm.id)
                if (alarm.isRecurring()) notifyObservers()
            }
        }
    }

    /**
     * Silences the currently ringing alarm by stopping the alarm service.
     */
    fun silenceAlarm(alarmId: Int) {
        sendIntentToService(AlarmService.ACTION_STOP_ALARM, alarmId)
    }

    /**
     * Dismisses an alarm that is currently ringing or has just finished ringing.
     *
     * - Stops the alarm sound/vibration service.
     * - If the alarm is *not* repeating, it is cancelled in the system scheduler and then
     * disabled or deleted via [disableOrDeleteOneTimeAlarm].
     *
     * @param alarmId The ID of the alarm to dismiss.
     */
    fun stopAlarm(alarmId: Int) {
        sendIntentToService(AlarmService.ACTION_STOP_ALARM, alarmId)
        bus.post(AlarmEvent.Stopped(alarmId))

        ensureBackgroundThread {
            synchronized(upcomingAlarmLock) {
                val alarm = db.getAlarmWithId(alarmId)
                if (alarm != null && !alarm.isRecurring()) {
                    context.forgetSnooze(alarmId)
                    context.cancelAlarmClock(alarm)
                    disableOrDeleteOneTimeAlarm(alarm)
                }
            }
            notifyObservers()
        }
    }

    /**
     * Snoozes an alarm that is currently ringing.
     *
     * - Stops the alarm sound/vibration service.
     * - Schedules the alarm to ring again after [snoozeMinutes] using [setupAlarmClock]
     *   with a calculated future trigger time.
     *
     * @param alarmId The ID of the alarm to snooze.
     * @param snoozeMinutes The number of minutes from now until the alarm should ring again.
     */
    fun snoozeAlarm(alarmId: Int, snoozeMinutes: Int, onResult: (Boolean) -> Unit = {}) {
        ensureBackgroundThread {
            val succeeded = synchronized(upcomingAlarmLock) {
                val alarm = db.getAlarmWithId(alarmId)?.takeIf { it.isEnabled } ?: return@synchronized false
                val now = System.currentTimeMillis()
                val trigger = snoozeTrigger(now, snoozeMinutes) ?: return@synchronized false
                val previous = context.snoozedAlarmTime(alarm, now)
                if (!context.rememberSnooze(alarm, trigger)) {
                    context.toast(R.string.dpad_alarm_schedule_failed)
                    return@synchronized false
                }
                if (context.setupAlarmClock(alarm, trigger) == AlarmRegistration.FAILED) {
                    if (previous == null) context.forgetSnooze(alarmId) else context.rememberSnooze(alarm, previous)
                    false
                } else {
                    true
                }
            }
            if (succeeded) {
                sendIntentToService(AlarmService.ACTION_STOP_ALARM, alarmId)
                bus.post(AlarmEvent.Stopped(alarmId))
                notifyObservers()
            }
            Handler(Looper.getMainLooper()).post { onResult(succeeded) }
        }
    }

    /**
     * Handles disabling or deleting a *one-time* (non-repeating) alarm based on `oneShot` property.
     * This is typically called after a one-time alarm has rung and been dismissed or stopped,
     * or when it's explicitly skipped.
     *
     * @param alarm The one-time alarm to disable or delete. Must not be repeating.
     */
    private fun disableOrDeleteOneTimeAlarm(alarm: Alarm) {
        require(!alarm.isRecurring()) {
            "Alarm ${alarm.id} is repeating but was passed to disableOrDeleteOneTimeAlarm()"
        }

        if (alarm.oneShot) {
            alarm.isEnabled = false
            db.deleteAlarms(arrayListOf(alarm))
        } else {
            db.updateAlarmEnabledState(alarm.id, false)
        }
    }

    private fun scheduleNextAlarm(alarm: Alarm, showToast: Boolean = false) {
        val (triggerTimeMillis, registration) = synchronized(upcomingAlarmLock) {
            val current = db.getAlarmWithId(alarm.id) ?: return
            if (!current.isEnabled || current != alarm) return
            val now = System.currentTimeMillis()
            val trigger = futureAlarmTrigger(
                current.timeInMinutes,
                context.snoozedAlarmTime(current, now) ?: context.nextUnskippedAlarmTime(current)?.timeInMillis,
                now,
            ) ?: return
            trigger to context.setupAlarmClock(alarm = current, triggerTimeMillis = trigger)
        }

        if (showToast && registration == AlarmRegistration.COMPLETE) {
            val now = Calendar.getInstance()
            val triggerInMillis = triggerTimeMillis - now.timeInMillis
            context.showRemainingTimeMessage(triggerInMillis)
        }
    }

    private fun notifyObservers() {
        context.updateWidgets()
        bus.post(AlarmEvent.Refresh)
    }

    private fun sendIntentToService(action: String, alarmId: Int) {
        try {
            val serviceIntent = Intent(context, AlarmService::class.java).apply {
                this.action = action
                putExtra(ALARM_ID, alarmId)
            }

            when (action) {
                AlarmService.ACTION_START_ALARM -> context.startForegroundService(serviceIntent)
                AlarmService.ACTION_STOP_ALARM -> context.startService(serviceIntent)
                else -> throw IllegalArgumentException("Unknown action: $action")
            }
        } catch (e: Exception) {
            context.showErrorToast(e)
        }
    }

    companion object {
        @Volatile
        private var instance: AlarmController? = null

        fun getInstance(context: Context): AlarmController {
            val appContext = context.applicationContext as Application
            return instance ?: synchronized(this) {
                instance ?: AlarmController(
                    context = appContext,
                    db = appContext.dbHelper,
                    bus = EventBus.getDefault()
                ).also { instance = it }
            }
        }
    }
}

internal fun canSkipAlarmRow(current: Alarm, expected: Alarm?): Boolean =
    current.isEnabled && (expected == null || expected == current)
