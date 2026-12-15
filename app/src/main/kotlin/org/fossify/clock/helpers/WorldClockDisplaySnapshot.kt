package org.fossify.clock.helpers

import java.time.Instant
import java.util.TimeZone
import java.util.Locale

/** One instant shared by the local heading and all the zone rows in a display refresh. */
data class WorldClockDisplaySnapshot(val epochMs: Long, private val localZone: TimeZone) {
    data class MinuteKey(val epochMinute: Long, val zoneId: String, val offset: Int)

    val minuteKey = MinuteKey(Math.floorDiv(epochMs, 60_000L), localZone.id, localZone.getOffset(epochMs))

    private val instant = Instant.ofEpochMilli(epochMs)
    private val localDate = instant.atZone(localZone.toZoneId()).toLocalDate()

    fun secondsOfDay(zone: TimeZone): Int {
        val seconds = Math.floorDiv(epochMs, 1000L)
        return Math.floorMod(seconds + zone.getOffset(epochMs) / 1000, 86_400L).toInt()
    }

    fun needsDateBadge(rowZone: TimeZone): Boolean =
        instant.atZone(rowZone.toZoneId()).toLocalDate() != localDate
}


internal fun timeZoneOffsetLabel(zone: TimeZone, millis: Long): String {
    val minutes = zone.getOffset(millis) / 60_000
    val absolute = kotlin.math.abs(minutes)
    return String.format(Locale.US, "GMT%s%02d:%02d", if (minutes < 0) "-" else "+", absolute / 60, absolute % 60)
}

internal fun zoneCityFromCatalog(title: String): String =
    if (title.startsWith("GMT") && ' ' in title) title.substringAfter(' ').trim() else title
