package org.fossify.clock.dialogs

import org.fossify.clock.models.Timer

/** A timer editor must not mutate the adapter's Timer before the user selects Save. */
internal class TimerEditDraft(original: Timer) {
    val value = original.copy()

    fun snapshot(typedLabel: String): Timer = value.copy(label = typedLabel)
}
