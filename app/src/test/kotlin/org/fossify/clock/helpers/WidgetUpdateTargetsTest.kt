package org.fossify.clock.helpers

import org.junit.Assert.*
import org.junit.Test

class WidgetUpdateTargetsTest {
    @Test fun onlyInstalledRequestedPositiveWidgetsGetTickets() {
        val requests = WidgetUpdateTargets()
        val ids = intArrayOf(2, 4, 5)
        val issued = requests.begin(intArrayOf(-1, 2, 2, 6, 4), ids)
        assertEquals(setOf(2, 4), issued.keys)
        assertTrue(requests.shouldPublish(4, issued.getValue(4), ids))
        assertFalse(requests.shouldPublish(4, issued.getValue(4), ids))
    }

    @Test fun newerReadSupersedesOnlyItsWidgetAndRemovedWidgetCannotBeUpdated() {
        val requests = WidgetUpdateTargets()
        val ids = intArrayOf(1, 2)
        val old = requests.begin(ids, ids)
        val newer = requests.begin(intArrayOf(1), ids)
        assertFalse(requests.shouldPublish(1, old.getValue(1), ids))
        assertFalse(requests.shouldPublish(2, old.getValue(2), intArrayOf(1)))
        assertTrue(requests.shouldPublish(1, newer.getValue(1), ids))
    }
}
