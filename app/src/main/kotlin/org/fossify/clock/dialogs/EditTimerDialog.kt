package org.fossify.clock.dialogs

import org.fossify.clock.helpers.setupDpadSaveCancelRows
import org.fossify.clock.helpers.applyDpadFocusHighlight
import org.fossify.clock.helpers.moveFocusOnUpDown
import android.media.AudioManager
import android.media.RingtoneManager
import androidx.appcompat.app.AlertDialog
import org.fossify.clock.activities.SimpleActivity
import org.fossify.clock.databinding.DialogEditTimerBinding
import org.fossify.clock.extensions.*
import org.fossify.clock.helpers.PICK_AUDIO_FILE_INTENT_ID
import org.fossify.clock.models.Timer
import org.fossify.commons.dialogs.SelectAlarmSoundDialog
import org.fossify.commons.extensions.*
import org.fossify.commons.models.AlarmSound

class EditTimerDialog(
    private val activity: SimpleActivity,
    timer: Timer,
    keepPrefill: Boolean = false,
    private val onCancel: () -> Unit = {},
    private val callback: (id: Long) -> Unit,
) {
    private val binding = DialogEditTimerBinding.inflate(activity.layoutInflater)
    private val textColor = activity.getProperTextColor()
    private val editDraft = TimerEditDraft(timer)
    private val saveGate = TimerSaveGate()
    private val draft = editDraft.value

    init {
        if (!keepPrefill) restoreLastAlarm()
        updateAlarmTime()

        binding.apply {
            editTimerInitialTime.colorCompoundDrawable(textColor)
            editTimerInitialTime.text = draft.seconds.getFormattedDuration()
            editTimerInitialTime.setTextColor(textColor)
            editTimerInitialTime.setOnClickListener {
                changeDuration()
            }

            editTimerVibrateIcon.setColorFilter(textColor)
            editTimerVibrate.isChecked = draft.vibrate
            editTimerVibrate.setTextColor(textColor)
            editTimerVibrateHolder.setOnClickListener {
                editTimerVibrate.toggle()
                draft.vibrate = editTimerVibrate.isChecked
                draft.channelId = null
            }

            editTimerSound.colorCompoundDrawable(textColor)
            editTimerSound.text = draft.soundTitle
            editTimerSound.setOnClickListener {
                SelectAlarmSoundDialog(activity, draft.soundUri, AudioManager.STREAM_ALARM, PICK_AUDIO_FILE_INTENT_ID,
                    RingtoneManager.TYPE_ALARM, true,
                    onAlarmPicked = { sound ->
                        if (sound != null) {
                            updateAlarmSound(sound)
                        }
                    },
                    onAlarmSoundDeleted = { sound ->
                        if (draft.soundUri == sound.uri) {
                            val defaultAlarm = root.context.getDefaultAlarmSound(RingtoneManager.TYPE_ALARM)
                            updateAlarmSound(defaultAlarm)
                        }

                        root.context.checkAlarmsWithDeletedSoundUri(sound.uri)
                    })
            }

            editTimerLabelImage.applyColorFilter(textColor)
            editTimer.setText(draft.label)
        }

        activity.getAlertDialogBuilder()
            .apply {
                activity.setupDialogStuff(binding.root, this) { alertDialog ->
                    var saved = false
                    alertDialog.setOnDismissListener { if (!saved) onCancel() }
                    setupForKeys()
                    setupDpadSaveCancelRows(binding.editTimerRows.root, onCancel = alertDialog::dismiss) {
                        if (!saveGate.tryStart()) return@setupDpadSaveCancelRows

                        val savedTimer = editDraft.snapshot(binding.editTimer.value)
                        activity.timerHelper.saveTimerFromEditor(savedTimer) { result ->
                            activity.runOnUiThread {
                                result.fold(
                                    onSuccess = { id ->
                                        saved = true
                                        activity.config.timerLastConfig = savedTimer
                                        callback(id)
                                        if (alertDialog.isShowing) alertDialog.dismiss()
                                    },
                                    onFailure = {
                                        saveGate.allowRetry()
                                        if (alertDialog.isShowing) {
                                            activity.toast(org.fossify.commons.R.string.unknown_error_occurred)
                                        }
                                    },
                                )
                            }
                        }
                    }
                }
            }
    }

    /** Every row gets the focus highlight, the duration is focused first; up/down leave the label field. */
    private fun setupForKeys() {
        binding.apply {
            listOf(editTimerInitialTime, editTimerVibrateHolder, editTimerSound).forEach {
                it.isFocusable = true
                it.applyDpadFocusHighlight()
            }
            editTimer.moveFocusOnUpDown()
            editTimerInitialTime.post { editTimerInitialTime.requestFocusFromTouch() }
        }
    }

    private fun restoreLastAlarm() {
        if (draft.id == null) {
            activity.config.timerLastConfig?.let { lastConfig ->
                draft.label = lastConfig.label
                draft.seconds = lastConfig.seconds
                draft.soundTitle = lastConfig.soundTitle
                draft.soundUri = lastConfig.soundUri
                draft.vibrate = lastConfig.vibrate
            }
        }
    }

    private fun updateAlarmTime() {
        binding.editTimerInitialTime.text = activity.getFormattedTime(draft.seconds * 60, false, true)
    }

    private fun changeDuration() {
        MyTimePickerDialogDialog(activity, draft.seconds, requirePositiveDuration = true) { seconds ->
            draft.seconds = seconds
            binding.editTimerInitialTime.text = seconds.getFormattedDuration()
        }
    }

    fun updateAlarmSound(alarmSound: AlarmSound) {
        draft.soundTitle = alarmSound.title
        draft.soundUri = alarmSound.uri
        draft.channelId = null
        binding.editTimerSound.text = alarmSound.title
    }
}
