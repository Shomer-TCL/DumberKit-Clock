package org.fossify.clock.services

import org.junit.Assert.*
import org.junit.Test

class AlarmPlaybackTest {
    @Test fun gradualGainIsBoundedAndNeverNeededForNormalPlayback() {
        assertEquals(0.12f, alarmPlayerGain(-1L, true), 0.001f)
        assertTrue(alarmPlayerGain(6000L, true) in 0.5f..0.7f)
        assertEquals(1f, alarmPlayerGain(13_000L, true), 0.001f)
        assertEquals(1f, alarmPlayerGain(0L, false), 0.001f)
    }

    @Test fun setupFailureReleasesOnlyThePartiallyInitializedResource() {
        val broken = Any()
        val clean = Any()
        val released = mutableListOf<Any>()
        assertNull(startPlaybackResource({ broken }, { error("test prepare failure") }, released::add))
        assertSame(clean, startPlaybackResource({ clean }, {}, released::add))
        assertEquals(listOf(broken), released)
    }
}
