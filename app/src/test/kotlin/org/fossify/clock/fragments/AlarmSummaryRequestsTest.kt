package org.fossify.clock.fragments

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AlarmSummaryRequestsTest {
    @Test fun anOlderNonEmptyResultCannotRestoreTheDeletedAlarmSummary() {
        val gate = AlarmSummaryRequests()
        val beforeDeletion = gate.begin()
        val afterDeletion = gate.begin()

        assertTrue(gate.isCurrent(afterDeletion))
        assertFalse(gate.isCurrent(beforeDeletion))
    }

    @Test fun aLaterRefreshSupersedesThePreviousOne() {
        val gate = AlarmSummaryRequests()
        val initial = gate.begin()
        assertTrue(gate.isCurrent(initial))
        val refresh = gate.begin()
        assertFalse(gate.isCurrent(initial))
        assertTrue(gate.isCurrent(refresh))
    }
}
