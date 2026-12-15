package org.fossify.clock.helpers

/** Main-thread ownership for countdown callbacks, reminder delivery, and delayed reminder removal. */
internal class TimerRunOwnership {
    class Run internal constructor(val duration: Long, val endsAt: Long) {
        var finished = false
            private set

        fun elapsed() {
            finished = true
        }

        fun remaining(now: Long): Long = (endsAt - now).coerceIn(0L, duration)
    }

    private val active = mutableMapOf<Int, Run>()
    private val pending = mutableMapOf<Int, Any>()

    fun checkpoint(id: Int): Any = Any().also { pending[id] = it }

    fun isCurrent(id: Int, checkpoint: Any): Boolean = pending.remove(id, checkpoint)

    fun begin(id: Int, duration: Long, now: Long): Run = Run(duration, now + duration).also { active[id] = it }

    fun current(id: Int): Run? = active[id]

    fun owns(id: Int, run: Run): Boolean = current(id) === run

    fun forgetRun(id: Int, run: Run) {
        active.remove(id, run)
    }

    fun clear(id: Int) {
        active.remove(id)
        pending.remove(id)
    }
}
