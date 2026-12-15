package org.fossify.clock.dialogs

import org.fossify.clock.helpers.setupDpadSaveCancelRows
import org.fossify.clock.activities.SimpleActivity
import org.fossify.clock.R
import org.fossify.clock.databinding.DialogMyTimePickerBinding
import org.fossify.commons.extensions.getAlertDialogBuilder
import org.fossify.commons.extensions.getProperTextColor
import org.fossify.commons.extensions.setupDialogStuff
import org.fossify.commons.extensions.toast

class MyTimePickerDialogDialog(
    val activity: SimpleActivity,
    val initialSeconds: Int,
    private val requirePositiveDuration: Boolean,
    val callback: (result: Int) -> Unit,
) {
    constructor(activity: SimpleActivity, initialSeconds: Int, callback: (Int) -> Unit) :
        this(activity, initialSeconds, false, callback)

    private val binding = DialogMyTimePickerBinding.inflate(activity.layoutInflater)

    init {
        binding.apply {
            val textColor = activity.getProperTextColor()
            arrayOf(myTimePickerHours, myTimePickerMinutes, myTimePickerSeconds).forEach {
                it.textColor = textColor
                it.selectedTextColor = textColor
                it.dividerColor = textColor
            }

            myTimePickerHours.value = initialSeconds / 3600
            myTimePickerMinutes.value = (initialSeconds) / 60 % 60
            myTimePickerSeconds.value = initialSeconds % 60
        }

        activity.getAlertDialogBuilder()
            .apply {
                activity.setupDialogStuff(binding.root, this) { alertDialog ->
                    val saveRow = setupDpadSaveCancelRows(
                        rows = binding.myTimePickerRows.root,
                        onCancel = alertDialog::dismiss,
                        onSave = {
                            if (dialogConfirmed()) alertDialog.dismiss()
                        }
                    )
                    val keypad = binding.run {
                        KeypadNumberColumns(listOf(myTimePickerHours, myTimePickerMinutes, myTimePickerSeconds)) { saveRow }
                    }
                    alertDialog.window?.decorView?.let(keypad::attachToWindow)
                    alertDialog.setOnKeyListener { _, keyCode, event -> keypad.onKey(alertDialog.currentFocus, keyCode, event) }
                }
            }
    }

    private fun dialogConfirmed(): Boolean = with(binding) {
        val duration = pickerDurationSeconds(
            myTimePickerHours.value,
            myTimePickerMinutes.value,
            myTimePickerSeconds.value,
            requirePositiveDuration,
        )
        if (duration == null) {
            activity.toast(R.string.dpad_timer_duration_positive)
            myTimePickerSeconds.requestFocusFromTouch()
            false
        } else {
            callback(duration)
            true
        }
    }
}
