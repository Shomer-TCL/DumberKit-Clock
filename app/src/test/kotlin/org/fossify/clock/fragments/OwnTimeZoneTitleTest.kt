package org.fossify.clock.fragments

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Instant
import java.util.TimeZone

class OwnTimeZoneTitleTest {
    @Test fun labelChangesAcrossDstEvenWithTheSameZone() {
        val newYork = TimeZone.getTimeZone("America/New_York")
        assertEquals("GMT-05:00 New York", ownTimeZoneTitle(newYork, Instant.parse("2026-03-08T06:59:00Z").toEpochMilli()))
        assertEquals("GMT-04:00 New York", ownTimeZoneTitle(newYork, Instant.parse("2026-03-08T07:00:00Z").toEpochMilli()))
    }

    @Test fun labelTracksReplacementZoneAndFractionalOffset() {
        val now = Instant.parse("2026-03-08T07:00:00Z").toEpochMilli()
        assertEquals("GMT-04:00 New York", ownTimeZoneTitle(TimeZone.getTimeZone("America/New_York"), now))
        assertEquals("GMT+05:45 Kathmandu", ownTimeZoneTitle(TimeZone.getTimeZone("Asia/Kathmandu"), now))
    }
}
