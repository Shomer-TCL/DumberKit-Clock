package org.fossify.clock.dialogs

import android.annotation.SuppressLint
import androidx.appcompat.app.AlertDialog
import org.fossify.clock.R
import org.fossify.clock.databinding.DialogExportDataBinding
import org.fossify.commons.activities.BaseSimpleActivity
import org.fossify.commons.extensions.getAlertDialogBuilder
import org.fossify.commons.extensions.getCurrentFormattedDateTime
import org.fossify.commons.extensions.isAValidFilename
import org.fossify.commons.extensions.setupDialogStuff
import org.fossify.commons.extensions.showKeyboard
import org.fossify.commons.extensions.toast
import org.fossify.commons.extensions.value

@SuppressLint("SetTextI18n")
class ExportDataDialog(
    private val activity: BaseSimpleActivity,
    private val callback: (suggestedName: String) -> Unit,
) {

    companion object {
        private const val EXPORT_FILE_NAME = "alarms_and_timers"
    }

    init {
        val view = DialogExportDataBinding.inflate(activity.layoutInflater, null, false).apply {
            exportDataFilename.setText("${EXPORT_FILE_NAME}_${activity.getCurrentFormattedDateTime()}")
        }

        activity.getAlertDialogBuilder()
            .setPositiveButton(org.fossify.commons.R.string.ok, null)
            .setNegativeButton(org.fossify.commons.R.string.cancel, null)
            .apply {
                activity.setupDialogStuff(
                    view = view.root,
                    dialog = this,
                    titleId = R.string.settings_export_data
                ) { alertDialog ->
                    alertDialog.showKeyboard(view.exportDataFilename)
                    alertDialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                        when (val name = exportPickerName(view.exportDataFilename.value) { it.isAValidFilename() }) {
                            ExportPickerName.Empty -> activity.toast(org.fossify.commons.R.string.empty_name)
                            ExportPickerName.Invalid -> activity.toast(org.fossify.commons.R.string.invalid_name)
                            is ExportPickerName.Suggested -> {
                                alertDialog.dismiss()
                                callback(name.value)
                            }
                        }
                    }
                }
            }
    }
}

