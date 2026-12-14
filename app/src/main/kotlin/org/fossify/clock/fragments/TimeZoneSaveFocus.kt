package org.fossify.clock.fragments

/** Resolve Save against the displayed list, never against a row index from before the chooser. */
internal object TimeZoneSaveFocus {
    sealed interface Target {
        object AddRow : Target
        object Keep : Target
        data class Zone(val id: Int) : Target
    }

    fun choose(previousSelection: Set<String>, focusedId: Int?, displayedIds: List<Int>): Target {
        if (displayedIds.isEmpty()) return Target.AddRow
        displayedIds.firstOrNull { it.toString() !in previousSelection }?.let { return Target.Zone(it) }
        if (focusedId == null) return Target.Keep
        return Target.Zone(if (focusedId in displayedIds) focusedId else displayedIds.first())
    }
}
