package org.fossify.clock.interfaces

import org.fossify.clock.models.Alarm

interface ToggleAlarmInterface {
    fun alarmToggled(expected: Alarm, isEnabled: Boolean)
}
