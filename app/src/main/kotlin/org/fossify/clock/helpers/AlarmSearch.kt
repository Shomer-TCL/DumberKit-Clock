package org.fossify.clock.helpers

/** Android may provide a 12-hour query plus AM/PM or a bare hour. Never clamp a malformed filter. */
internal fun matchesAlarmClockTime(time: Int, hour: Int?, minute: Int?, pm: Boolean?): Boolean {
    if (time !in 0..1439 || (hour != null && hour !in 0..23) || (minute != null && minute !in 0..59)) return false
    val actualHour = time / 60
    if (minute != null && minute != time % 60) return false
    if (pm != null && pm != (actualHour >= 12)) return false
    return hour == null || if (hour >= 13) actualHour == hour else actualHour % 12 == hour % 12
}

internal data class UpcomingAppAlarm(val id: Int, val trigger: Long, val signature: String)

internal fun earliestAppAlarm(candidates: List<UpcomingAppAlarm>, now: Long): UpcomingAppAlarm? =
    candidates.filter { it.trigger > now }.minWithOrNull(compareBy({ it.trigger }, { it.id }))
