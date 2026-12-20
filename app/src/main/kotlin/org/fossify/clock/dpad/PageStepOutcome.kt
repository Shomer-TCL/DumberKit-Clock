package org.fossify.clock.dpad

/** Only consume a scrolling-page arrow if focus or scroll actually moved. */
internal inline fun pageStepOutcome(
    requestNearbyFocus: () -> Boolean,
    scrollOneStep: () -> Boolean,
    recoverFocus: () -> Unit
): Boolean {
    if (requestNearbyFocus()) return true
    if (!scrollOneStep()) return false
    recoverFocus()
    return true
}
