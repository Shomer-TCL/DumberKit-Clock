package org.fossify.clock.interfaces

import org.fossify.clock.models.Timer
import org.fossify.clock.models.TimerState
import org.junit.Assert.*
import org.junit.Test

/** Checks the DAO transaction bodies with inert rows, not a handset or a live Room database. */
class TimerDaoStateTest {
    private class FakeDao(var row: Timer?) : TimerDao {
        override fun getTimers() = listOfNotNull(row)
        override fun getTimer(id: Int) = row?.takeIf { it.id == id }
        override fun findTimers(seconds: Int, label: String) = getTimers().filter { it.seconds == seconds && it.label == label }
        override fun insertOrUpdateTimer(timer: Timer): Long {
            row = timer.copy(id = timer.id ?: 7)
            return row!!.id!!.toLong()
        }
        override fun insertImportedTimer(timer: Timer) = insertOrUpdateTimer(timer)
        override fun updateExistingTimer(timer: Timer): Int {
            if (row?.id != timer.id || row == null) return 0
            row = timer
            return 1
        }
        override fun updateState(id: Int, state: TimerState) =
            if (row?.id == id) updateExistingTimer(row!!.copy(state = state)) else 0
        override fun saveChannelIfUnchanged(id: Int, channelId: String, soundUri: String, vibrate: Boolean) =
            if (row?.id == id && row?.channelId == null && row?.soundUri == soundUri && row?.vibrate == vibrate)
                updateExistingTimer(row!!.copy(channelId = channelId)) else 0
        override fun deleteTimer(id: Int) { if (row?.id == id) row = null }
        override fun deleteTimers(list: List<Timer>) { list.mapNotNull { it.id }.forEach(::deleteTimer) }
    }

    private fun timer(state: TimerState = TimerState.Idle, oneShot: Boolean = false) =
        Timer(7, 10, state, true, "sound", "Sound", "Tea", 100L, "channel", oneShot)

    @Test fun updatingClockStateDoesNotReplaceCurrentSettings() {
        val dao = FakeDao(timer().copy(seconds = 120, label = "Coffee"))
        assertEquals(TimerState.Running(10_000, 7000), dao.changeState(7, TimerState.Running(10_000, 7000))?.state)
        assertEquals("Coffee", dao.row?.label)
        assertEquals(120, dao.row?.seconds)
    }

    @Test fun savingOldDraftCannotRollBackNewerTickOrChannel() {
        val lastTick = TimerState.Running(10_000, 3000)
        val dao = FakeDao(timer(lastTick).copy(channelId = "latest"))
        assertEquals(7L, dao.saveTimerConfiguration(timer().copy(label = "Changed")))
        assertEquals(lastTick, dao.row?.state)
        assertEquals("Changed", dao.row?.label)
        assertEquals("latest", dao.row?.channelId)
        dao.saveTimerConfiguration(timer().copy(soundUri = "other"))
        assertNull(dao.row?.channelId)
    }

    @Test fun deletedTimerIsNeverInsertedByAQueuedStateWriteOrStaleEdit() {
        val dao = FakeDao(null)
        assertNull(dao.changeState(7, TimerState.Finished))
        assertTrue(runCatching { dao.saveTimerConfiguration(timer()) }.isFailure)
        assertNull(dao.row)
    }

    @Test fun resettingOneShotRemovesTheRowWithoutRemovingRegularTimer() {
        val once = FakeDao(timer(TimerState.Finished, oneShot = true))
        assertNotNull(once.changeState(7, TimerState.Idle))
        assertNull(once.row)
        val ordinary = FakeDao(timer(TimerState.Finished))
        assertNotNull(ordinary.changeState(7, TimerState.Idle))
        assertEquals(TimerState.Idle, ordinary.row?.state)
    }
}
