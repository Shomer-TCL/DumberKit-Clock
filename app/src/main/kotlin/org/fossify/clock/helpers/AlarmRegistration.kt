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
