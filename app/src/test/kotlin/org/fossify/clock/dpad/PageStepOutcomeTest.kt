package org.fossify.clock.dpad

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PageStepOutcomeTest {
    @Test fun acceptedFocusDoesNotAlsoScroll() {
        assertTrue(pageStepOutcome({ true }, { error("unexpected scroll") }, { error("unexpected recovery") }))
    }

    @Test fun rejectedFocusScrollsAndRecoversFocusWhenPossible() {
        var scrolled = false
        var recovered = false
        assertTrue(pageStepOutcome({ false }, { scrolled = true; true }, { recovered = scrolled }))
        assertTrue(recovered)
    }

    @Test fun clampedPageLeavesRejectedFocusArrowForNormalDispatch() {
        assertFalse(pageStepOutcome({ false }, { false }, { error("unexpected recovery") }))
    }
}
