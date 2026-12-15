package org.fossify.clock.helpers

import org.fossify.clock.models.Timer
import org.fossify.clock.models.TimerState
import org.junit.Assert.*
import org.junit.Test

class RestoredTimerConfigurationTest {
    @Test fun backupKeepsConfigurationButCannotStartOrFinishATimer() {
        val source = Timer(3, 120, TimerState.Running(120_000, 3000), true, "tone", "Tone", "Coffee", 1234L, "old-channel")
        val restored = restoredTimerConfiguration(source)
        assertEquals(source.copy(id = null, state = TimerState.Idle, channelId = null), restored)
        assertTrue(source.state is TimerState.Running)
    }

    @Test fun restoredPausedAndFinishedRowsAreIdle() {
        for (state in listOf(TimerState.Finished, TimerState.Paused(2000, 1000))) {
            val source = Timer(3, 2, state, false, "", "", "", 1234)
            assertEquals(TimerState.Idle, restoredTimerConfiguration(source).state)
        }
    }
}
