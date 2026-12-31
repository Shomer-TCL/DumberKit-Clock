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


/** The displayed row version owns this switch request, even across a permission dialog. */
internal fun alarmToggleDraft(
    expected: org.fossify.clock.models.Alarm,
    current: org.fossify.clock.models.Alarm?,
    enabling: Boolean,
    nowMinute: Int,
): org.fossify.clock.models.Alarm? {
    if (current == null || current != expected || current.isEnabled == enabling) return null
    val day = if (enabling && !current.isRecurring()) {
        if (current.timeInMinutes > nowMinute) org.fossify.clock.helpers.TODAY_BIT else org.fossify.clock.helpers.TOMORROW_BIT
    } else {
        current.days
    }
    return current.copy(isEnabled = enabling, days = day)
}


/** A state-only mutation cannot change any chronological/custom sort key or row contents. */
internal fun isAlarmStateOnlyChange(old: org.fossify.clock.models.Alarm, updated: org.fossify.clock.models.Alarm): Boolean =
    old == updated || old.copy(isEnabled = updated.isEnabled) == updated
