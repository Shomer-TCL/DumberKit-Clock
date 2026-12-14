package org.fossify.clock.extensions

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.app.AlarmManagerCompat
import org.fossify.clock.helpers.UPCOMING_ALARM_NOTIFICATION_ID
import org.fossify.clock.helpers.UpcomingAlarmOccurrence
import org.fossify.clock.models.Alarm
import org.fossify.clock.receivers.SkipUpcomingAlarmReceiver
import org.fossify.clock.receivers.UpcomingAlarmReceiver
import org.fossify.commons.extensions.notificationManager
import java.security.MessageDigest
import java.util.Locale

/** Orders schedule/cancel, record changes, notice publication, and final skip on this process. */
internal val upcomingAlarmLock = Any()

private const val NOTICE_SCHEME = "org.fossify.clock.notice"
private const val NOTICE_AUTHORITY = "upcoming"
private val Context.noticeOwners get() = getSharedPreferences("upcoming_alarm_owners", Context.MODE_PRIVATE)

internal fun upcomingAlarmTag(id: Int) = "upcoming-alarm:$id"

internal fun Intent.upcomingAlarmOccurrence(): UpcomingAlarmOccurrence? {
    val uri = data ?: return null
    if (uri.scheme != NOTICE_SCHEME || uri.authority != NOTICE_AUTHORITY) return null
    return UpcomingAlarmOccurrence.parse(uri.pathSegments.singleOrNull())
}

internal fun Alarm.noticeSignature(): String {
    val digest = MessageDigest.getInstance("SHA-256")
    // Each field is length-delimited: titles, labels, and URI strings need not be sanitized.
    listOf(id, timeInMinutes, days, isEnabled, vibrate, soundTitle, soundUri, label, oneShot).forEach {
        val bytes = it.toString().toByteArray(Charsets.UTF_8)
        digest.update(bytes.size.toString().toByteArray(Charsets.US_ASCII))
        digest.update(':'.code.toByte())
        digest.update(bytes)
    }
    return digest.digest().joinToString("") { String.format(Locale.US, "%02x", it.toInt() and 0xff) }
}

private fun Context.owner(id: Int): UpcomingAlarmOccurrence? =
    runCatching { UpcomingAlarmOccurrence.parse(noticeOwners.getString(id.toString(), null)) }.getOrNull()

private fun Context.noticeIntent(
    occurrence: UpcomingAlarmOccurrence, receiver: Class<*>, flags: Int
): PendingIntent? = PendingIntent.getBroadcast(
    this, 0, Intent(this, receiver).setData(
        Uri.Builder().scheme(NOTICE_SCHEME).authority(NOTICE_AUTHORITY).appendPath(occurrence.encode()).build()
    ), flags or PendingIntent.FLAG_IMMUTABLE
)

internal fun Context.ownedSkipIntent(occurrence: UpcomingAlarmOccurrence): PendingIntent =
    checkNotNull(noticeIntent(occurrence, SkipUpcomingAlarmReceiver::class.java, 0))

private fun Context.cancelNoticeIntents(occurrence: UpcomingAlarmOccurrence) {
    noticeIntent(occurrence, UpcomingAlarmReceiver::class.java, PendingIntent.FLAG_NO_CREATE)?.let {
        alarmManager.cancel(it)
        it.cancel()
    }
    noticeIntent(occurrence, SkipUpcomingAlarmReceiver::class.java, PendingIntent.FLAG_NO_CREATE)?.cancel()
}

internal fun Context.retireUpcomingAlarm(id: Int, dueOnly: Boolean = false) = synchronized(upcomingAlarmLock) {
    val old = owner(id)
    if (dueOnly && old != null && old.triggerMillis > System.currentTimeMillis()) return@synchronized
    noticeOwners.edit().remove(id.toString()).commit()
    if (old != null) runCatching { cancelNoticeIntents(old) }
    notificationManager.cancel(upcomingAlarmTag(id), UPCOMING_ALARM_NOTIFICATION_ID)
    // Pre-upgrade notices used an untagged ID. They no longer have an actionable identity.
    notificationManager.cancel(UPCOMING_ALARM_NOTIFICATION_ID)
}

internal fun Context.registerUpcomingAlarm(alarm: Alarm, triggerMillis: Long, dismissalMillis: Long) {
    // Recurrence skipping may schedule with a temporary day mask; bind the notice to the
    // persisted alarm the user can edit, and to the actual trigger registered above.
    val current = checkNotNull(dbHelper.getAlarmWithId(alarm.id))
    check(current.isEnabled && current.copy(days = alarm.days) == alarm)
    val occurrence = checkNotNull(UpcomingAlarmOccurrence.create(alarm.id, triggerMillis, current.noticeSignature()))
    check(noticeOwners.edit().putString(alarm.id.toString(), occurrence.encode()).commit())
    try {
        AlarmManagerCompat.setExactAndAllowWhileIdle(
            alarmManager, 0, dismissalMillis,
            checkNotNull(noticeIntent(occurrence, UpcomingAlarmReceiver::class.java, 0))
        )
    } catch (failure: Exception) {
        runCatching { retireUpcomingAlarm(alarm.id) }
        throw failure
    }
}

/** Must be checked under the lock immediately before display or consuming an action. */
internal fun Context.eligibleUpcomingAlarm(occurrence: UpcomingAlarmOccurrence): Alarm? {
    val alarm = dbHelper.getAlarmWithId(occurrence.alarmId) ?: return null
    return alarm.takeIf {
        occurrence.eligible(owner(occurrence.alarmId), it.isEnabled, it.noticeSignature(), System.currentTimeMillis())
    }
}

internal fun Context.claimUpcomingAlarm(occurrence: UpcomingAlarmOccurrence): Alarm? {
    val alarm = eligibleUpcomingAlarm(occurrence) ?: return null
    if (!noticeOwners.edit().remove(occurrence.alarmId.toString()).commit()) return null
    runCatching { cancelNoticeIntents(occurrence) }
    return alarm
}
