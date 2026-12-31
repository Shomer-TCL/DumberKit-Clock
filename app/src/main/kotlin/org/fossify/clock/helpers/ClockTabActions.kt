package org.fossify.clock.helpers

internal val clockTimerPresetMinutes = listOf(1, 5, 10, 15, 30, 60)

internal fun clockTimerPresetSeconds(minutes: Int): Int? =
    minutes.takeIf(clockTimerPresetMinutes::contains)?.times(60)

internal fun nextClockTab(current: Int, step: Int): Int =
    Math.floorMod(current + step, 4)

internal data class CompletedLapSummary(val count: Int, val best: Long, val average: Long)

internal fun completedLapSummary(durations: List<Long>): CompletedLapSummary? {
    val best = durations.minOrNull() ?: return null
    return CompletedLapSummary(durations.size, best, durations.average().toLong())
}


/** Keep a loaded, unchanged tab hot; a real mutation still refreshes it. */
internal fun warmTabNeedsRefresh(loaded: Boolean, dirty: Boolean, inFlight: Boolean = false): Boolean =
    (!loaded || dirty) && !inFlight

/** The engine/headline retain their cadence; only lap list projection is coalesced. */
internal fun shouldProjectLapRows(completedCount: Int, running: Boolean, elapsedMs: Long): Boolean =
    completedCount > 0 && (!running || elapsedMs >= 250L)
