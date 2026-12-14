package org.fossify.clock.helpers

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TimeZoneTitleOverrideTest {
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
