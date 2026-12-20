package org.fossify.clock.dialogs

import org.fossify.clock.models.Timer
import org.fossify.clock.models.TimerState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotSame
import org.junit.Test

class TimerEditDraftTest {
    @Test fun abandonedDurationAndSoundEditsDoNotChangeTheTimerThatRightStarts() {
        val original = timer()
        val editing = TimerEditDraft(original)
        editing.value.apply {
            seconds = 45
            vibrate = false
            soundUri = "other"
            soundTitle = "Other sound"
            channelId = null
        }

        assertNotSame(original, editing.value)
        assertEquals(timer(), original)
    }

    @Test fun saveSnapshotRetainsIdentityAndDoesNotShareMoreEdits() {
        val original = timer()
        val editing = TimerEditDraft(original)
        editing.value.seconds = 45
        val saved = editing.snapshot("Updated")
        editing.value.seconds = 70

        assertEquals(original.copy(seconds = 45, label = "Updated"), saved)
        assertEquals(timer(), original)
    }

    private fun timer() = Timer(
        id = 7, seconds = 30, state = TimerState.Idle, vibrate = true,
        soundUri = "test", soundTitle = "Test sound", label = "Before", createdAt = 123L, channelId = "test-channel",
    )
}
