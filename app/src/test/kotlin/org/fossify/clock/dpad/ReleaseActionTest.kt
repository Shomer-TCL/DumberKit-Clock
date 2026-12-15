package org.fossify.clock.dpad

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReleaseActionTest {
    private val center = OkPressKey(1, 2, 3)
    private val owner = Any()

    @Test fun noActionForOrphanReleaseOrAutoRepeatWithoutDown() {
        val release = ReleaseAction()
        assertFalse(release.up(center, owner, focused = true, canceled = false))
        release.down(center, owner, focused = true, canceled = false, repeated = true)
        assertFalse(release.up(center, owner, focused = true, canceled = false))
    }

    @Test fun closesOnlyForExactKeyScreenAndFocus() {
        val release = ReleaseAction()
        release.down(center, owner, focused = true, canceled = false, repeated = false)
        assertFalse(release.up(center.copy(deviceId = 12), owner, focused = true, canceled = false))
        release.down(center, owner, focused = true, canceled = false, repeated = false)
        assertFalse(release.up(center, Any(), focused = true, canceled = false))
        release.down(center, owner, focused = true, canceled = false, repeated = false)
        assertFalse(release.up(center, owner, focused = false, canceled = false))
    }

    @Test fun canceledRepeatDisarmsTheAlreadyOwnedPress() {
        val release = ReleaseAction()
        release.down(center, owner, focused = true, canceled = false, repeated = false)
        release.down(center, owner, focused = true, canceled = true, repeated = true)
        assertFalse(release.up(center, owner, focused = true, canceled = false))
    }

    @Test fun validPairActsOnceAndCancelClearsIt() {
        val release = ReleaseAction()
        release.down(center, owner, focused = true, canceled = false, repeated = false)
        release.down(center, owner, focused = true, canceled = false, repeated = true)
        assertTrue(release.up(center, owner, focused = true, canceled = false))
        assertFalse(release.up(center, owner, focused = true, canceled = false))
        release.down(center, owner, focused = true, canceled = false, repeated = false)
        release.cancel()
        assertFalse(release.up(center, owner, focused = true, canceled = false))
        release.down(center, owner, focused = true, canceled = false, repeated = false)
        assertFalse(release.up(center, owner, focused = true, canceled = true))
    }
}
