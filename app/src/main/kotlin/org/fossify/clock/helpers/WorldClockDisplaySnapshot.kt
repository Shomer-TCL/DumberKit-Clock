package org.fossify.clock.helpers

import java.time.Instant
import java.util.TimeZone

/** One instant shared by the local heading and all the zone rows in a display refresh. */
data class WorldClockDisplaySnapshot(val epochMs: Long, private val localZone: TimeZone) {
    data class MinuteKey(val epochMinute: Long, val zoneId: String, val offset: Int)

    val minuteKey = MinuteKey(Math.floorDiv(epochMs, 60_000L), localZone.id, localZone.getOffset(epochMs))

    private val instant = Instant.ofEpochMilli(epochMs)
    private val localDate = instant.atZone(localZone.toZoneId()).toLocalDate()

    fun needsDateBadge(rowZone: TimeZone): Boolean =
        instant.atZone(rowZone.toZoneId()).toLocalDate() != localDate
}
