package org.fossify.clock.activities

import org.fossify.clock.dpad.OkPress
import org.fossify.clock.dpad.OkPressKey
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TimerFinishedSelectionTest {
    @Test fun onlyNewestReadCanCloseOrArmCurrentScreen() {
        val selection = TimerFinishedSelection()
        val request = selection.replace(4)
        val initial = selection.beginLookup(request)
        val refresh = selection.beginLookup(request)
        assertFalse(selection.isCurrentLookup(initial))
        assertTrue(selection.isCurrentLookup(refresh))
        val replacement = selection.replace(4)
        val next = selection.beginLookup(replacement)
        assertFalse(selection.isCurrentLookup(refresh))
        selection.beginLookup(request)
        assertTrue(selection.isCurrentLookup(next))
    }

    @Test fun lateLookupAndUnresolvedSelectionCannotActOnPreviousTimer() {
        val selection = TimerFinishedSelection()
        val old = selection.replace(3)
        assertEquals(TimerFinishedSelection.Binding.CONTROL, selection.binding(3, false))
        val current = selection.replace(4)
        assertFalse(selection.isCurrent(old))
        assertNull(selection.binding(null, false))
        assertNull(selection.binding(3, true))
        assertTrue(selection.isCurrent(current))
        assertEquals(TimerFinishedSelection.Binding.CONTROL, selection.binding(4, true))
        val sameIdNewIntent = selection.replace(4)
        assertFalse(selection.isCurrent(current))
        assertTrue(selection.isCurrent(sameIdNewIntent))
    }

    @Test fun releaseFromAnOldSelectionCannotActOnAReplacement() {
        val selection = TimerFinishedSelection()
        val press = OkPress()
        val old = selection.replace(3)
        val k = OkPressKey(21, 1, 10)
        press.begin(k, old, null)
        val current = selection.replace(4)
        assertFalse(press.release(k, current, null, canceled = false))
        press.begin(k, current, null)
        assertTrue(press.release(k, current, null, canceled = false))
    }

    @Test fun backCanCloseWhileLoadingButCannotBecomeATimerActionOnRelease() {
        val selection = TimerFinishedSelection()
        val press = OkPress()
        val request = selection.replace(7)
        val key = OkPressKey(4, 1, 10)
        assertEquals(TimerFinishedSelection.Binding.CLOSE_ONLY, selection.binding(null, true))
        press.begin(key, request, selection.binding(null, true))
        assertFalse(press.release(key, request, selection.binding(7, true), canceled = false))
        press.begin(key, request, selection.binding(null, true))
        assertTrue(press.release(key, request, selection.binding(null, true), canceled = false))
    }
}
