package org.fossify.clock.helpers

import android.content.Context
import org.fossify.clock.extensions.timerDb
import org.fossify.clock.models.Timer
import org.fossify.clock.models.TimerState
import java.util.concurrent.Executors

class TimerHelper(val context: Context) {
    private val timerDao = context.timerDb

    companion object {
        // TimerHelper is recreated by the Context extension. Share one ordered queue across all callers.
        private val io = Executors.newSingleThreadExecutor()
    }

    fun readTimers(callback: (Result<List<Timer>>) -> Unit) {
        io.execute {
            callback(runCatching { timerDao.getTimers() })
        }
    }

    fun tryGetTimer(timerId: Int, callback: (timer: Timer?) -> Unit) {
        io.execute {
            callback.invoke(timerDao.getTimer(timerId))
        }
    }

    fun findTimers(seconds: Int, label: String, callback: (timers: List<Timer>) -> Unit) {
        io.execute {
            callback.invoke(timerDao.findTimers(seconds, label))
        }
    }

    fun insertOrUpdateTimer(timer: Timer, callback: (id: Long) -> Unit = {}) {
        io.execute {
            val id = timerDao.insertOrUpdateTimer(timer)
            callback.invoke(id)
        }
    }

    /** The editor needs a failure result so it can stay open and allow a deliberate retry. */
    fun saveTimerFromEditor(timer: Timer, callback: (Result<Long>) -> Unit) {
        io.execute {
            val result = try {
                Result.success(timerDao.saveTimerConfiguration(timer))
            } catch (error: Exception) {
                Result.failure(error)
            }
            callback(result)
        }
    }

    fun changeState(id: Int, state: TimerState, onResult: (Result<Timer?>) -> Unit) {
        io.execute {
            onResult(runCatching { timerDao.changeState(id, state) })
        }
    }

    fun saveChannel(timer: Timer, channelId: String) {
        val id = timer.id ?: return
        io.execute {
            runCatching { timerDao.saveChannelIfUnchanged(id, channelId, timer.soundUri, timer.vibrate) }
        }
    }

    fun deleteTimer(id: Int, callback: () -> Unit = {}) {
        io.execute {
            timerDao.deleteTimer(id)
            callback.invoke()
        }
    }

    fun deleteTimers(timers: List<Timer>, callback: () -> Unit = {}) {
        io.execute {
            timerDao.deleteTimers(timers)
            callback.invoke()
        }
    }
}
