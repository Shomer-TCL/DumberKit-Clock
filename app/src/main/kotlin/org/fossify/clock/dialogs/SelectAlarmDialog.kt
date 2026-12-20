package org.fossify.clock.dialogs

import android.view.View
import android.view.ViewGroup
import android.widget.RadioGroup
import org.fossify.clock.databinding.DialogSelectAlarmBinding
import org.fossify.clock.R
import org.fossify.clock.extensions.getFormattedTime
import org.fossify.clock.extensions.getSelectedDaysString
import org.fossify.clock.databinding.ItemRadioButtonBinding
import org.fossify.clock.models.Alarm
import org.fossify.commons.activities.BaseSimpleActivity
import org.fossify.commons.extensions.*

class SelectAlarmDialog(
    val activity: BaseSimpleActivity,
    val alarms: List<Alarm>,
    val titleResId: Int,
    val onAlarmPicked: (alarm: Alarm?) -> Unit,
) {
    private val binding = DialogSelectAlarmBinding.inflate(activity.layoutInflater, null, false)
    private val alarmByView = mutableMapOf<Int, Alarm>()
    private var delivered = false

    init {
        addYourAlarms()

        activity.getAlertDialogBuilder()
            .setOnDismissListener { report(null) }
            .setPositiveButton(org.fossify.commons.R.string.ok) { _, _ -> dialogConfirmed() }
            .setNegativeButton(org.fossify.commons.R.string.cancel, null)
            .apply {
                activity.setupDialogStuff(binding.root, this, titleResId) { }
            }
    }

    private fun addYourAlarms() {
        binding.dialogSelectAlarmRadio.removeAllViews()
        alarms.forEach { addAlarm(it) }
    }

    private fun addAlarm(alarm: Alarm) {
        val radioButton = ItemRadioButtonBinding.inflate(activity.layoutInflater).root.apply {
            val time = activity.getFormattedTime(alarm.timeInMinutes * 60, false, false)
            val days = when {
                alarm.isRecurring() -> activity.getSelectedDaysString(alarm.days)
                alarm.isToday() -> activity.getString(org.fossify.commons.R.string.today)
                alarm.isTomorrow() -> activity.getString(org.fossify.commons.R.string.tomorrow)
                else -> activity.getString(R.string.dpad_repeat_once)
            }
            text = alarmChoiceText(alarm.label, time.toString(), days)
            isChecked = false
            id = View.generateViewId()
            alarmByView[id] = alarm.copy()
            setColors(activity.getProperTextColor(), activity.getProperPrimaryColor(), activity.getProperBackgroundColor())
        }

        binding.dialogSelectAlarmRadio.addView(radioButton, RadioGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
    }

    private fun dialogConfirmed() {
        val checkedId = binding.dialogSelectAlarmRadio.checkedRadioButtonId
        report(alarmByView[checkedId])
    }
    private fun report(alarm: Alarm?) {
        if (delivered) return
        delivered = true
        onAlarmPicked(alarm)
    }
}

internal fun alarmChoiceText(label: String, time: String, days: String): String =
    listOf(label.trim(), time, days).filter { it.isNotBlank() }.joinToString("\n")
