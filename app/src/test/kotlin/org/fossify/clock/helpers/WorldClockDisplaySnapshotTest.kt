package org.fossify.clock.helpers

import java.time.Instant
import java.util.TimeZone
import org.junit.Assert.*
import org.junit.Test

class WorldClockDisplaySnapshotTest {
    private val utc = TimeZone.getTimeZone("UTC")
    private val tokyo = TimeZone.getTimeZone("Asia/Tokyo")
    private val losAngeles = TimeZone.getTimeZone("America/Los_Angeles")

    @Test fun dateBadgeChangesWhenLocalZoneChangesAtTheSameInstant() {
        val at = Instant.parse("2026-07-02T00:30:00Z").toEpochMilli()
        val before = WorldClockDisplaySnapshot(at, tokyo)
        val after = WorldClockDisplaySnapshot(at, losAngeles)
        assertFalse(before.needsDateBadge(utc))
        assertTrue(after.needsDateBadge(utc))
        assertNotEquals(before.minuteKey, after.minuteKey)
    }

    @Test fun movingWallTimeAcrossMidnightInEitherDirectionResamplesTheDate() {
        val before = Instant.parse("2026-07-01T23:59:25Z").toEpochMilli()
        val after = Instant.parse("2026-07-02T00:00:03Z").toEpochMilli()
        assertTrue(WorldClockDisplaySnapshot(before, utc).needsDateBadge(tokyo))
        assertFalse(WorldClockDisplaySnapshot(after, utc).needsDateBadge(tokyo))
        assertTrue(WorldClockDisplaySnapshot(before, utc).needsDateBadge(tokyo))
        assertEquals(WorldClockDisplaySnapshot(before, utc).minuteKey,
            WorldClockDisplaySnapshot(before + 1_000L, utc).minuteKey)
    }
}
