package org.fossify.clock.services

/** A database read may publish only in the current visible service run and after the latest refresh. */
internal class TimerNotificationRequests {
    private var active = false
    private var generation = 0L

    fun start() {
        active = true
        generation++
    }

    fun stop() {
        active = false
        generation++
    }

    fun begin(): Long? = if (active) ++generation else null

    fun isCurrent(request: Long): Boolean = active && request == generation
}
