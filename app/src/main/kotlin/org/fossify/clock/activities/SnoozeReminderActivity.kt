package org.fossify.clock.activities

import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import org.fossify.clock.extensions.alarmController
import org.fossify.clock.extensions.config
import org.fossify.clock.helpers.ALARM_ID
import org.fossify.clock.helpers.snoozeMinutesFromPicker
import org.fossify.commons.extensions.showPickSecondsDialog
import org.fossify.commons.helpers.MINUTE_SECONDS

class SnoozeReminderActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val alarmId = intent.getIntExtra(ALARM_ID, -1)
        if (alarmId <= 0) {
            finish()
            return
        }

        var decided = false
        fun choose(minutes: Int, remember: Boolean) {
            if (decided || isFinishing || isDestroyed) return
            decided = true
            if (remember) config.snoozeTime = minutes
            alarmController.snoozeAlarm(alarmId, minutes) { if (!isDestroyed) finishActivity() }
        }
        showPickSecondsDialog(
            curSeconds = config.snoozeTime.coerceAtLeast(1) * MINUTE_SECONDS,
            isSnoozePicker = true,
            cancelCallback = { choose(config.snoozeTime.coerceAtLeast(1), false) },
        ) { choose(snoozeMinutesFromPicker(it), true) }
    }

    private fun finishActivity() {
        finish()
        overridePendingTransition(0, 0)
    }
}
