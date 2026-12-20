package org.fossify.clock.fragments

import org.junit.Assert.assertEquals
import org.junit.Test

class StableCustomOrderTest {
    @Test fun duplicatesUnknownIdsAndInvalidEntriesNeverDuplicateOrDropRows() {
        val rows = listOf(1, 2, 3, 4)
        assertEquals(listOf(4, 2, 1, 3), stableCustomOrder(rows, "junk, 4, 4, 99, 2, ") { it })
    }

    @Test fun blankOrUnusableOrdersKeepCallerFallback() {
        val rows = listOf(7, 9)
        assertEquals(rows, stableCustomOrder(rows, "") { it })
        assertEquals(rows, stableCustomOrder(rows, "14, not a number, 2147483648") { it })
    }
}
