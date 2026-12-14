package org.fossify.clock.dialogs

import org.fossify.clock.dialogs.TimeZoneSideKeys.Action
import org.junit.Assert.assertEquals
import org.junit.Test

class TimeZoneSideKeysTest {
    @Test fun leftToRightLayoutUsesPhysicalRightToReachActions() {
        assertEquals(Action.GO_TO_SAVE, TimeZoneSideKeys.action(false, false, true, false))
        assertEquals(Action.RETURN_TO_ROW, TimeZoneSideKeys.action(true, false, false, true))
    }

    @Test fun mirroredLayoutUsesPhysicalLeftToReachActions() {
        assertEquals(Action.GO_TO_SAVE, TimeZoneSideKeys.action(true, true, true, false))
        assertEquals(Action.RETURN_TO_ROW, TimeZoneSideKeys.action(false, true, false, true))
        assertEquals(Action.CONSUME, TimeZoneSideKeys.action(true, true, false, true))
        assertEquals(Action.PASS, TimeZoneSideKeys.action(false, true, true, false))
    }
}
