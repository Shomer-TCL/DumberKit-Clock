package org.fossify.clock.dialogs

/** Null means the timer editor must keep the picker open without committing its draft. */
internal fun pickerDurationSeconds(
    hours: Int,
    minutes: Int,
    seconds: Int,
    requirePositiveDuration: Boolean,
): Int? {
    val total = hours * 3600 + minutes * 60 + seconds
    return total.takeUnless { requirePositiveDuration && it <= 0 }
}
