package org.fossify.clock.helpers

import java.time.Instant
import java.util.TimeZone
import org.junit.Assert.*
import org.junit.Test

class WorldClockDisplaySnapshotTest {
    private val utc = TimeZone.getTimeZone("UTC")
    private val tokyo = TimeZone.getTimeZone("Asia/Tokyo")
    private val losAngeles = TimeZone.getTimeZone("America/Los_Angeles")

    @Test fun displayDoesNotNarrowEpochToIntBeforeTakingWallTime() {
        val after2038 = Instant.parse("2040-01-02T01:23:45Z").toEpochMilli()
        val snapshot = WorldClockDisplaySnapshot(after2038, utc)
        assertEquals(5025, snapshot.secondsOfDay(utc))
        assertEquals(37425, snapshot.secondsOfDay(tokyo))
        assertEquals(86399, WorldClockDisplaySnapshot(-500L, utc).secondsOfDay(utc))
    }

    @Test fun offsetLabelUsesCurrentDstAndQuarterHourOffsets() {
        val winter = Instant.parse("2026-01-02T01:00:00Z").toEpochMilli()
        val summer = Instant.parse("2026-07-02T01:00:00Z").toEpochMilli()
        assertEquals("GMT-08:00", timeZoneOffsetLabel(losAngeles, winter))
        assertEquals("GMT-07:00", timeZoneOffsetLabel(losAngeles, summer))
        assertEquals("GMT+05:45", timeZoneOffsetLabel(TimeZone.getTimeZone("Asia/Kathmandu"), summer))
    }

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
