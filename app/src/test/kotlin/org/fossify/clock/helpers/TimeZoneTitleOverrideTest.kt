package org.fossify.clock.helpers

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TimeZoneTitleOverrideTest {
    @Test fun malformedPreferenceLinesDoNotHideValidColonContainingTitles() {
        org.junit.Assert.assertEquals(mapOf(17 to "Office: West"), parseTimeZoneTitleOverrides(setOf(
            "missing separator", "not a number: invalid", "-4:wrong", "7:   ", "17:Office: West",
        )))
    }

    @Test fun selectedIdsIgnoreMalformedAndNormalizeEquivalentEntries() {
        org.junit.Assert.assertEquals(setOf(2, 3), selectedTimeZoneIds(setOf("?", "2", "+2", "3", "0", "-7")))
        org.junit.Assert.assertEquals("Mexico City", zoneCityFromCatalog("GMT-06:00 Mexico City"))
        org.junit.Assert.assertEquals("UTC", zoneCityFromCatalog("UTC"))
    }

    @Test fun emptyAndWhitespaceOnlyNamesFallBackToTheCity() {
        assertNull(timeZoneTitleOverride(""))
        assertNull(timeZoneTitleOverride("   "))
        assertNull(timeZoneTitleOverride("\t\u00a0"))
    }

    @Test fun nonblankLabelsRetainTheirOriginalSpellingAndSeparator() {
        assertEquals(" Office: West ", timeZoneTitleOverride(" Office: West "))
        assertEquals("ברוקלין", timeZoneTitleOverride("ברוקלין"))
    }
}
