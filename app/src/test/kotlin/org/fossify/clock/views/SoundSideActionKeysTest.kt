package org.fossify.clock.views

import org.fossify.clock.views.SoundSideActionKeys.Action
import org.junit.Assert.assertEquals
import org.junit.Test

class SoundSideActionKeysTest {
    @Test fun rightMovesToActionsAndLeftReturnsInLtr() {
        assertEquals(Action.GO_TO_SAVE, SoundSideActionKeys.action(left = false, rtl = false, onList = true))
        assertEquals(Action.RETURN_TO_ROW, SoundSideActionKeys.action(left = true, rtl = false, onList = false))
        assertEquals(Action.PASS, SoundSideActionKeys.action(left = true, rtl = false, onList = true))
    }

    @Test fun leftMovesToActionsAndRightReturnsInRtl() {
        assertEquals(Action.GO_TO_SAVE, SoundSideActionKeys.action(left = true, rtl = true, onList = true))
        assertEquals(Action.RETURN_TO_ROW, SoundSideActionKeys.action(left = false, rtl = true, onList = false))
        assertEquals(Action.PASS, SoundSideActionKeys.action(left = false, rtl = true, onList = true))
        assertEquals(Action.PASS, SoundSideActionKeys.action(left = true, rtl = true, onList = false))
    }
}
