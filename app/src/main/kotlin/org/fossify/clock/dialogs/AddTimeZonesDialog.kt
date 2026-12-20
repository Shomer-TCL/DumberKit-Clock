package org.fossify.clock.dialogs

import android.view.KeyEvent
import android.view.View
import androidx.appcompat.app.AlertDialog
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.LinearLayoutManager
import org.fossify.clock.R
import org.fossify.clock.activities.SimpleActivity
import org.fossify.clock.adapters.SelectTimeZonesAdapter
import org.fossify.clock.databinding.DialogSelectTimeZonesBinding
import org.fossify.clock.extensions.config
import org.fossify.clock.helpers.applyDpadFocusHighlight
import org.fossify.clock.helpers.focusItem
import org.fossify.clock.helpers.focusedAdapterPosition
import org.fossify.clock.helpers.getAllTimeZones
import org.fossify.clock.helpers.selectedTimeZoneIds
import org.fossify.clock.helpers.timeZoneOffsetLabel
import org.fossify.clock.helpers.zoneCityFromCatalog
import org.fossify.commons.extensions.applyColorFilter
import org.fossify.commons.extensions.getAlertDialogBuilder
import org.fossify.commons.extensions.setupDialogStuff
import java.util.TimeZone

class AddTimeZonesDialog(val activity: SimpleActivity, private val callback: () -> Unit) {
    private val binding = DialogSelectTimeZonesBinding.inflate(activity.layoutInflater)
    private val timeZones = getAllTimeZones()
    private val dialogTime = System.currentTimeMillis()
    private var committed = false
    private var dialog: AlertDialog? = null
    private var lastListPosition = 0
    private val focusRequests = TimeZoneFocusRequests()

    init {
        timeZones.forEach { entry ->
            val zone = TimeZone.getTimeZone(entry.zoneName)
            if (zone.id != "GMT" || entry.zoneName == "GMT") {
                entry.title = "${timeZoneOffsetLabel(zone, dialogTime)} ${zoneCityFromCatalog(entry.title)}"
            }
        }
        binding.selectTimeZonesList.adapter = SelectTimeZonesAdapter(activity, timeZones)

        // keypad phones: Save / Cancel are the green check and red cross on the right instead of buttons at the bottom
        // of a long list (Back cancels too)
        setupSideActions()
        activity.getAlertDialogBuilder()
            .apply {
                activity.setupDialogStuff(binding.root, this) { alertDialog ->
                    dialog = alertDialog
                    alertDialog.setOnDismissListener {
                        focusRequests.cancel()
                        dialog = null
                        if (committed) callback()
                    }
                    lastListPosition = getStartPosition()
                    val position = lastListPosition
                    val list = binding.selectTimeZonesList
                    val owner = focusRequests.begin()
                    list.post {
                        if (!canApplyFocus(alertDialog, owner)) return@post
                        // Place the start row a third down, then wait for its holder.
                        (list.layoutManager as? LinearLayoutManager)?.scrollToPositionWithOffset(position, list.height / 3)
                        list.post {
                            list.focusItem(position) { canApplyFocus(alertDialog, owner) }
                        }
                    }
                    alertDialog.setOnKeyListener { _, keyCode, event ->
                        if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0 && !event.isCanceled) {
                            focusRequests.cancel()
                        }
                        handleSideKeys(keyCode, event)
                    }
                }
            }
    }

    private fun canApplyFocus(ownerDialog: AlertDialog, request: TimeZoneFocusRequests.Request): Boolean =
        dialog === ownerDialog && ownerDialog.isShowing && focusRequests.isCurrent(request)

    /** The first picked time zone, or the phone's own one (or one with its offset), so the long list doesn't have to be walked from the top. */
    private fun getStartPosition(): Int {
        val selected = selectedTimeZoneIds(activity.config.selectedTimeZones)
        val firstSelected = timeZones.indexOfFirst { it.id in selected }
        if (firstSelected != -1) {
            return firstSelected
        }

        // the phone's zone itself (e.g. Europe/Bratislava) is often not in the list, then one with the same offset
        val ownZone = TimeZone.getDefault()
        val now = dialogTime
        val sameZone = timeZones.indexOfFirst { it.zoneName == ownZone.id }
        if (sameZone != -1) {
            return sameZone
        }
        val ownOffset = ownZone.getOffset(now)
        return timeZones.indexOfFirst { TimeZone.getTimeZone(it.zoneName).getOffset(now) == ownOffset }.coerceAtLeast(0)
    }

    private fun setupSideActions() {
        binding.apply {
            selectTimeZonesSave.applyColorFilter(ContextCompat.getColor(activity, R.color.dpad_save_green))
            selectTimeZonesCancel.applyColorFilter(ContextCompat.getColor(activity, R.color.dpad_cancel_red))
            listOf(selectTimeZonesSave, selectTimeZonesCancel).forEach { it.applyDpadFocusHighlight() }

            selectTimeZonesSave.setOnClickListener {
                focusRequests.cancel()
                if (dialog?.isShowing == true && !committed && dialogConfirmed()) {
                    committed = true
                    dialog?.dismiss()
                }
            }
            selectTimeZonesCancel.setOnClickListener {
                focusRequests.cancel()
                dialog?.dismiss()
            }
        }
    }

    /** Toward the end-side controls jumps to Save; away returns to the selected row. */
    private fun handleSideKeys(keyCode: Int, event: KeyEvent): Boolean {
        val list = binding.selectTimeZonesList
        if (keyCode != KeyEvent.KEYCODE_DPAD_LEFT && keyCode != KeyEvent.KEYCODE_DPAD_RIGHT) return false
        val onSide = binding.selectTimeZonesSave.isFocused || binding.selectTimeZonesCancel.isFocused
        val action = TimeZoneSideKeys.action(
            left = keyCode == KeyEvent.KEYCODE_DPAD_LEFT,
            rtl = binding.root.layoutDirection == View.LAYOUT_DIRECTION_RTL,
            onList = list.hasFocus(),
            onActions = onSide,
        )
        if (action == TimeZoneSideKeys.Action.PASS) return false
        if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0 && !event.isCanceled) {
            when (action) {
                TimeZoneSideKeys.Action.GO_TO_SAVE -> {
                    lastListPosition = list.focusedAdapterPosition().coerceAtLeast(0)
                    binding.selectTimeZonesSave.requestFocus()
                }
                TimeZoneSideKeys.Action.RETURN_TO_ROW -> {
                    val ownerDialog = dialog ?: return true
                    val request = focusRequests.begin()
                    list.focusItem(lastListPosition) { canApplyFocus(ownerDialog, request) }
                }
                else -> Unit
            }
        }
        return true
    }

    private fun dialogConfirmed(): Boolean {
        val adapter = binding.selectTimeZonesList.adapter as? SelectTimeZonesAdapter ?: return false
        activity.config.selectedTimeZones = adapter.selectedKeys.mapTo(hashSetOf()) { it.toString() }
        return true
    }
}
