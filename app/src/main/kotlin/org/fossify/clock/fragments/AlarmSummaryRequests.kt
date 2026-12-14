package org.fossify.clock.fragments

/** The alarm DB is queried off the UI thread; old results must not replace newer ones. */
internal class AlarmSummaryRequests {
    private var current = 0L

    fun begin(): Long = ++current

    fun isCurrent(request: Long): Boolean = request == current
}
