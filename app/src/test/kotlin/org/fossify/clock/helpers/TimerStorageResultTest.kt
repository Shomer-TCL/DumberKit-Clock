package org.fossify.clock.helpers

import org.junit.Assert.*
import org.junit.Test

class TimerStorageResultTest {
    @Test fun absentRowAndEmptySearchAreSuccessfulReads() {
        val absent = timerStorageResult<String?> { null }
        assertTrue(absent.isSuccess)
        assertNull(absent.getOrNull())
        assertEquals(emptyList<String>(), timerStorageResult { emptyList<String>() }.getOrThrow())
    }

    @Test fun failedStorageOperationCannotRunSuccessEffects() {
        val failure = IllegalStateException("synthetic")
        var cleared = false
        val failed = timerStorageResult<Unit> { throw failure }.onSuccess { cleared = true }
        assertSame(failure, failed.exceptionOrNull())
        assertFalse(cleared)
        timerStorageResult { Unit }.onSuccess { cleared = true }
        assertTrue(cleared)
    }
}
