package org.fossify.clock.helpers

import org.junit.Assert.*
import org.junit.Test

class ClockDayPeriodTest {
    @Test fun suffixCanBeShortLongUnspacedOrLocalized() {
        assertEquals(4, dayPeriodSuffixStart("9:30 PM", "PM"))
        assertEquals(4, dayPeriodSuffixStart("9:30 nachm.", "nachm."))
        assertEquals(4, dayPeriodSuffixStart("9:30م", "م"))
        assertEquals(4, dayPeriodSuffixStart("9:30 PM\u200f", "PM"))
    }

    @Test fun blankMarkerAndEmbeddedStringsDoNotStyleText() {
        assertNull(dayPeriodSuffixStart("Saturday", "a"))
        assertNull(dayPeriodSuffixStart("9:30 PM (local)", "PM"))
        assertNull(dayPeriodSuffixStart("9:30", " "))
    }

    @Test fun datePatternAndQuotedTextDoNotAdmitPeriodStyling() {
        assertTrue(hasDayPeriodPattern("hh:mm:ss a"))
        assertFalse(hasDayPeriodPattern("EEE, d MMM"))
        assertFalse(hasDayPeriodPattern("HH:mm 'at'"))
        assertTrue(hasDayPeriodPattern("hh:mm ''a"))
    }
}
