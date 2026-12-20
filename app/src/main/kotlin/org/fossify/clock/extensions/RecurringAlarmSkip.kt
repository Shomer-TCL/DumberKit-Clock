package org.fossify.clock.extensions

import android.content.Context
import android.util.AtomicFile
import org.fossify.clock.helpers.nextAlarmAfter
import org.fossify.clock.models.Alarm
import java.io.File
import java.io.FileNotFoundException
import java.util.Calendar

private const val SKIP_FOLDER = "clock-recurring-skips"
private const val MAX_RECORD_BYTES = 128

private fun Context.recurringSkipFile(id: Int): AtomicFile =
    AtomicFile(File(File(noBackupFilesDir, SKIP_FOLDER), id.toString()))

private fun Context.readRecurringSkip(alarm: Alarm): SkippedAlarm? {
    return try {
        recurringSkipFile(alarm.id).openRead().use { input ->
            val bytes = ByteArray(MAX_RECORD_BYTES)
            val size = input.read(bytes)
            if (size !in 1 until MAX_RECORD_BYTES) null
            else SkippedAlarm.decode(String(bytes, 0, size, Charsets.US_ASCII))
        }
    } catch (_: FileNotFoundException) {
        null
    } catch (_: Exception) {
        null
    }
}

internal fun Context.rememberRecurringSkip(alarm: Alarm, triggerMillis: Long): Boolean = synchronized(upcomingAlarmLock) {
    if (!alarm.isRecurring() || triggerMillis <= System.currentTimeMillis()) return@synchronized false
    val file = recurringSkipFile(alarm.id)
    val signature = alarm.noticeSignature()
    val through = maxOf(triggerMillis, readRecurringSkip(alarm)?.takeIf { it.signature == signature }?.throughMillis ?: 0L)
    val data = SkippedAlarm(signature, through).encode().toByteArray(Charsets.US_ASCII)
    try {
        val output = file.startWrite()
        try {
            output.write(data)
            file.finishWrite(output)
        } catch (failure: Exception) {
            file.failWrite(output)
            throw failure
        }
        // Android AtomicFile can log, rather than throw, a failure to rename or sync.
        readRecurringSkip(alarm) == SkippedAlarm(signature, through)
    } catch (_: Exception) {
        false
    }
}

internal fun Context.forgetRecurringSkip(id: Int) {
    synchronized(upcomingAlarmLock) {
        runCatching { recurringSkipFile(id).delete() }
    }
}

internal fun Context.nextUnskippedAlarmTime(alarm: Alarm, now: Calendar = Calendar.getInstance()): Calendar? {
    val skip = if (alarm.isRecurring()) synchronized(upcomingAlarmLock) { readRecurringSkip(alarm) } else null
    val reference = recurrenceReference(now, skip, alarm.noticeSignature())
    return nextAlarmAfter(alarm.timeInMinutes, alarm.days, reference)
}
