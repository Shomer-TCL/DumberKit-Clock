package org.fossify.clock.helpers

/** The alert registration is required; the separate advance notification is optional. */
internal enum class AlarmRegistration { FAILED, ALARM_ONLY, COMPLETE }

internal fun registerAlarmAndNotice(
    registerAlarm: () -> Unit,
    registerNotice: () -> Unit,
): AlarmRegistration {
    try {
        registerAlarm()
    } catch (_: Exception) {
        return AlarmRegistration.FAILED
    }
    return try {
        registerNotice()
        AlarmRegistration.COMPLETE
    } catch (_: Exception) {
        AlarmRegistration.ALARM_ONLY
    }
}


/** An expired relative TODAY value (including one restored from backup) must not ring immediately. */
internal fun futureAlarmTrigger(timeInMinutes: Int, triggerMillis: Long?, nowMillis: Long): Long? =
    triggerMillis?.takeIf { timeInMinutes in 0..1439 && it > nowMillis }
