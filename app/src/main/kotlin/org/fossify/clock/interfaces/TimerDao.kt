package org.fossify.clock.interfaces

import androidx.room.*
import org.fossify.clock.models.Timer
import org.fossify.clock.models.TimerState

@Dao
interface TimerDao {

    @Query("SELECT * FROM timers ORDER BY createdAt ASC")
    fun getTimers(): List<Timer>

    @Query("SELECT * FROM timers WHERE id=:id")
    fun getTimer(id: Int): Timer?

    @Query("SELECT * FROM timers WHERE seconds=:seconds AND label=:label")
    fun findTimers(seconds: Int, label: String): List<Timer>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    fun insertOrUpdateTimer(timer: Timer): Long

    @Insert(onConflict = OnConflictStrategy.ABORT)
    fun insertImportedTimer(timer: Timer): Long

    @Update
    fun updateExistingTimer(timer: Timer): Int

    @Query("UPDATE timers SET state=:state WHERE id=:id")
    fun updateState(id: Int, state: TimerState): Int

    @Query("UPDATE timers SET channelId=:channelId WHERE id=:id AND channelId IS NULL AND soundUri=:soundUri AND vibrate=:vibrate")
    fun saveChannelIfUnchanged(id: Int, channelId: String, soundUri: String, vibrate: Boolean): Int

    @Transaction
    fun changeState(id: Int, state: TimerState): Timer? {
        val current = getTimer(id) ?: return null
        if (state is TimerState.Idle && current.oneShot) {
            deleteTimer(id)
        } else if (updateState(id, state) != 1) {
            return null
        }
        return current.copy(state = state)
    }

    @Transaction
    fun saveTimerConfiguration(draft: Timer): Long {
        val id = draft.id ?: return insertOrUpdateTimer(draft)
        val current = getTimer(id) ?: error("Timer was removed before saving")
        val channel = if (draft.soundUri == current.soundUri && draft.vibrate == current.vibrate) current.channelId else null
        check(updateExistingTimer(draft.copy(state = current.state, channelId = channel)) == 1)
        return id.toLong()
    }

    @Query("DELETE FROM timers WHERE id=:id")
    fun deleteTimer(id: Int)

    @Delete
    fun deleteTimers(list: List<Timer>)
}
