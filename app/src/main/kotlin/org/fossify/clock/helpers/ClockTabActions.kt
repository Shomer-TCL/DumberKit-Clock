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
