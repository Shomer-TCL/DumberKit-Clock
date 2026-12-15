package org.fossify.clock.fragments

import org.junit.Assert.*
import org.junit.Test

class TimerTargetTest {
    @Test fun followsStableIdAfterSortOrDeletion() {
        val target = TimerTarget()
        target.replace(42)
        val request = target.current!!
        assertEquals(2, target.position(request, listOf(12, 13, 42)::indexOf))
        assertEquals(0, target.position(request, listOf(42, 12)::indexOf))
        assertEquals(-1, target.position(request, listOf(12, 13)::indexOf))
    }

    @Test fun sameIdNewIntentInvalidatesOldCallbackAndManualInputClearsTarget() {
        val target = TimerTarget()
        target.replace(42)
        val stale = target.current!!
        target.replace(42)
        assertFalse(target.owns(stale))
        assertEquals(-1, target.position(stale) { error("Stale requests may not resolve") })
        assertTrue(target.owns(target.current!!))
        target.clear()
        assertNull(target.current)
        target.replace(-1)
        assertNull(target.current)
    }
}
