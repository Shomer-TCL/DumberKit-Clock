package org.fossify.clock.dialogs

import android.view.ViewGroup
import android.widget.RadioGroup
import androidx.appcompat.app.AlertDialog
import org.fossify.clock.databinding.DialogSelectAlarmBinding
import org.fossify.clock.extensions.getFormattedTime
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
    private var dialog: AlertDialog? = null
    private var delivered = false

    init {
        addYourAlarms()

        activity.getAlertDialogBuilder()
            .setOnDismissListener { report(null) }
            .setPositiveButton(org.fossify.commons.R.string.ok) { _, _ -> dialogConfirmed() }
            .setNegativeButton(org.fossify.commons.R.string.cancel, null)
            .apply {
                activity.setupDialogStuff(binding.root, this, titleResId) { alertDialog ->
                    dialog = alertDialog
                }
            }
    }

    private fun addYourAlarms() {
        binding.dialogSelectAlarmRadio.removeAllViews()
        alarms.forEach { addAlarm(it) }
    }

    private fun addAlarm(alarm: Alarm) {
        val radioButton = ItemRadioButtonBinding.inflate(activity.layoutInflater).root.apply {
            text = alarm.label.ifBlank { activity.getFormattedTime(alarm.timeInMinutes * 60, false, false) }
            isChecked = false
            id = alarm.id
            setColors(activity.getProperTextColor(), activity.getProperPrimaryColor(), activity.getProperBackgroundColor())
        }

        binding.dialogSelectAlarmRadio.addView(radioButton, RadioGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
    }

    private fun dialogConfirmed() {
        val checkedId = binding.dialogSelectAlarmRadio.checkedRadioButtonId
        report(alarms.firstOrNull { it.id == checkedId })
    }
    private fun report(alarm: Alarm?) {
        if (delivered) return
        delivered = true
        onAlarmPicked(alarm)
    }
}
