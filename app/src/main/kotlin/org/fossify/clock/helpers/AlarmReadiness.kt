package org.fossify.clock.helpers

internal enum class AlarmAccess { ALLOWED, BLOCKED, NOT_REQUIRED }

internal enum class AlarmReadinessSetting { EXACT_ALARMS, APP_NOTIFICATIONS, ALARM_CHANNEL, FULL_SCREEN_ALERTS }

internal data class AlarmReadiness(
    val exactAlarms: AlarmAccess,
    val notifications: AlarmAccess,
    val fullScreenAlerts: AlarmAccess,
    val nextSetting: AlarmReadinessSetting?,
)

internal fun assessAlarmReadiness(
    sdk: Int,
    exactAlarmsAllowed: Boolean,
    notificationsAllowed: Boolean,
    alarmChannelBlocked: Boolean,
    fullScreenAlertsAllowed: Boolean,
): AlarmReadiness {
    val exact = when {
        sdk < 31 -> AlarmAccess.NOT_REQUIRED
        exactAlarmsAllowed -> AlarmAccess.ALLOWED
        else -> AlarmAccess.BLOCKED
    }
    val notifications = if (notificationsAllowed && !alarmChannelBlocked) AlarmAccess.ALLOWED else AlarmAccess.BLOCKED
    val fullScreen = when {
        sdk < 34 -> AlarmAccess.NOT_REQUIRED
        fullScreenAlertsAllowed -> AlarmAccess.ALLOWED
        else -> AlarmAccess.BLOCKED
    }
    val next = when {
        // This app declares the user-grantable exact-alarm permission only through Android 12L.
        sdk <= 32 && exact == AlarmAccess.BLOCKED -> AlarmReadinessSetting.EXACT_ALARMS
        !notificationsAllowed -> AlarmReadinessSetting.APP_NOTIFICATIONS
        alarmChannelBlocked -> AlarmReadinessSetting.ALARM_CHANNEL
        fullScreen == AlarmAccess.BLOCKED -> AlarmReadinessSetting.FULL_SCREEN_ALERTS
        else -> null
    }
    return AlarmReadiness(exact, notifications, fullScreen, next)
}
