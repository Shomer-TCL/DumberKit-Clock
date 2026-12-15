package org.fossify.clock.extensions

import android.content.Context
import android.util.AtomicFile
import org.fossify.clock.models.Alarm
import java.io.File

private fun Context.snoozeFile(id: Int) = AtomicFile(File(File(noBackupFilesDir, "clock-snooze"), id.toString()))

private fun Context.readSnooze(alarm: Alarm): SkippedAlarm? = runCatching {
    snoozeFile(alarm.id).openRead().use { input ->
        val bytes = ByteArray(128)
        val count = input.read(bytes)
        if (count in 1 until bytes.size) SkippedAlarm.decode(String(bytes, 0, count, Charsets.US_ASCII)) else null
    }
}.getOrNull()

internal fun futureMatchingSnooze(marker: SkippedAlarm?, signature: String, now: Long): Long? =
    marker?.takeIf { it.signature == signature && it.throughMillis > now }?.throughMillis

internal fun Context.snoozedAlarmTime(alarm: Alarm, now: Long): Long? = synchronized(upcomingAlarmLock) {
    if (alarm.isEnabled) futureMatchingSnooze(readSnooze(alarm), alarm.noticeSignature(), now) else null
}

internal fun Context.rememberSnooze(alarm: Alarm, trigger: Long): Boolean = synchronized(upcomingAlarmLock) {
    val record = SkippedAlarm(alarm.noticeSignature(), trigger)
    val file = snoozeFile(alarm.id)
    try {
        val output = file.startWrite()
        try {
            output.write(record.encode().toByteArray(Charsets.US_ASCII))
            file.finishWrite(output)
        } catch (failure: Exception) {
            file.failWrite(output)
            throw failure
        }
        readSnooze(alarm) == record
    } catch (_: Exception) {
        false
    }
}

internal fun Context.forgetSnooze(id: Int) = synchronized(upcomingAlarmLock) {
    runCatching { snoozeFile(id).delete() }
    Unit
}
