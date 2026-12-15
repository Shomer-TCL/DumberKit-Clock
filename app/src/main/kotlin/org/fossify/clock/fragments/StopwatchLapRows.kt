package org.fossify.clock.fragments

import org.fossify.clock.helpers.SORT_BY_LAP
import org.fossify.clock.helpers.SORT_BY_LAP_TIME
import org.fossify.clock.models.Lap
import org.fossify.commons.helpers.SORT_DESCENDING

/** The caller snapshots rows and sort before transferring this projection off the main thread. */
internal fun stopwatchLapRows(rows: List<Lap>, live: Lap?, sorting: Int): List<Lap> {
    val display = if (live == null || rows.isEmpty()) rows else rows + live
    val order = when {
        sorting and SORT_BY_LAP != 0 -> compareBy<Lap> { it.id }
        sorting and SORT_BY_LAP_TIME != 0 -> compareBy<Lap> { it.lapTime }
        else -> compareBy<Lap> { it.totalTime }
    }
    return display.sortedWith(if (sorting and SORT_DESCENDING != 0) order.reversed() else order)
}
