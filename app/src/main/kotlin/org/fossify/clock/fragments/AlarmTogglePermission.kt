package org.fossify.clock.fragments

/** Only arming an alarm needs notification access; disarming must remain available. */
internal fun dispatchAlarmToggle(
    enabling: Boolean,
    requestPermission: ((Boolean) -> Unit) -> Unit,
    applyToggle: () -> Unit,
    onDenied: () -> Unit,
) {
    if (!enabling) {
        applyToggle()
        return
    }

    requestPermission { granted ->
        if (granted) applyToggle() else onDenied()
    }
}
