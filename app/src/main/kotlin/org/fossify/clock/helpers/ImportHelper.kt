package org.fossify.clock.helpers

import android.content.Context
import android.net.Uri
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.decodeFromStream
import org.fossify.clock.interfaces.TimerDao
import org.fossify.clock.models.Alarm
import org.fossify.clock.models.AlarmTimerBackup
import org.fossify.clock.models.Timer
import org.fossify.clock.models.TimerState
import org.fossify.commons.helpers.EVERY_DAY_BIT

internal class ImportHelper(
    private val context: Context,
    private val dbHelper: DBHelper,
    private val timerDao: TimerDao,
    private val scheduleImportedAlarm: (Alarm) -> Unit,
) {

    /** Called from the document picker's background worker. Only inserts new rows. */
    @OptIn(ExperimentalSerializationApi::class)
    fun importData(uri: Uri): BackupImportOutcome {
        return try {
            val backup = context.contentResolver.openInputStream(uri)?.use { inputStream ->
                Json.decodeFromStream<AlarmTimerBackup>(inputStream)
            } ?: return BackupImportOutcome.FAILED

            // Snapshot both stores before attempting writes. No imported timer ID is reused.
            val existingAlarms = dbHelper.getAlarms()
            val existingTimers = timerDao.getTimers()
            val alarms = importBackupEntries(backup.alarms, existingAlarms, ::isAlarmAlreadyInserted) { alarm ->
                if (!isRestorableAlarmTime(alarm.timeInMinutes, alarm.days)) return@importBackupEntries false
                val id = dbHelper.insertAlarm(alarm)
                if (id > 0 && alarm.isEnabled) {
                    // Use the real target row ID. Current scheduling permission/eligibility still applies.
                    runCatching { scheduleImportedAlarm(alarm.copy(id = id)) }
                }
                id > 0
            }
            val timers = importBackupEntries(backup.timers, existingTimers, ::isRestoredTimerAlreadyPresent) { timer ->
                timer.seconds > 0 && timerDao.insertImportedTimer(restoredTimerConfiguration(timer)) > 0L
            }
            (alarms + timers).outcome()
        } catch (_: Exception) {
            BackupImportOutcome.FAILED
        }
    }

    private fun isAlarmAlreadyInserted(alarm: Alarm, existingAlarms: List<Alarm>): Boolean {
        for (existingAlarm in existingAlarms) {
            if (alarm.timeInMinutes == existingAlarm.timeInMinutes &&
                alarm.days == existingAlarm.days &&
                alarm.vibrate == existingAlarm.vibrate &&
                alarm.soundTitle == existingAlarm.soundTitle &&
                alarm.soundUri == existingAlarm.soundUri &&
                alarm.label == existingAlarm.label &&
                alarm.oneShot == existingAlarm.oneShot
            ) {
                return true
            }
        }
        return false
    }

}

/** Reject corrupt inputs before insert or scheduling; no existing row is rewritten. */
internal fun isRestorableAlarmTime(minutes: Int, days: Int): Boolean =
    minutes in 0 until (24 * 60) && (days == TODAY_BIT || days == TOMORROW_BIT || (days > 0 && days and EVERY_DAY_BIT == days))

internal fun isRestoredTimerAlreadyPresent(timer: Timer, existing: List<Timer>): Boolean =
    existing.any {
        timer.seconds == it.seconds && timer.vibrate == it.vibrate &&
            timer.soundUri == it.soundUri && timer.soundTitle == it.soundTitle &&
            timer.label == it.label && timer.createdAt == it.createdAt && timer.oneShot == it.oneShot
    }

/** Backups can preserve a preset, but not an in-progress countdown tied to another app run. */
internal fun restoredTimerConfiguration(timer: Timer): Timer =
    timer.copy(id = null, state = TimerState.Idle, channelId = null)
