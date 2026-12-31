package org.fossify.clock.adapters

import org.fossify.clock.helpers.dpadOffAlpha
import android.annotation.SuppressLint
import android.view.KeyEvent
import org.fossify.clock.dpad.OkPress
import org.fossify.clock.dpad.OkPressKey
import android.view.Menu
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.ItemTouchHelper
import androidx.recyclerview.widget.RecyclerView
import org.fossify.clock.R
import org.fossify.clock.activities.SimpleActivity
import org.fossify.clock.databinding.ItemAlarmBinding
import org.fossify.clock.extensions.config
import org.fossify.clock.extensions.dbHelper
import org.fossify.clock.extensions.getFormattedTime
import org.fossify.clock.extensions.updateWidgets
import org.fossify.clock.helpers.applyDpadFocusHighlight
import org.fossify.clock.helpers.bindClockPressIdentity
import org.fossify.clock.fragments.isAlarmStateOnlyChange
import org.fossify.clock.helpers.applyClockCard
import org.fossify.clock.helpers.applyClockState
import org.fossify.clock.helpers.dpadPopupMenu
import org.fossify.clock.interfaces.ToggleAlarmInterface
import org.fossify.clock.models.Alarm
import org.fossify.clock.views.DpadSwitchDrawable
import org.fossify.clock.models.AlarmEvent
import org.fossify.commons.adapters.MyRecyclerViewAdapter
import org.fossify.commons.dialogs.ConfirmationDialog
import org.fossify.commons.extensions.applyColorFilter
import org.fossify.commons.extensions.getContrastColor
import org.fossify.commons.extensions.adjustAlpha
import org.fossify.commons.extensions.beVisibleIf
import org.fossify.clock.extensions.getSelectedDaysString
import org.fossify.commons.extensions.move
import org.fossify.commons.extensions.toast
import org.fossify.commons.helpers.ensureBackgroundThread
import org.fossify.commons.helpers.EVERY_DAY_BIT
import org.fossify.commons.helpers.SORT_BY_CUSTOM
import org.fossify.commons.interfaces.ItemMoveCallback
import org.fossify.commons.interfaces.ItemTouchHelperContract
import org.fossify.commons.interfaces.StartReorderDragListener
import org.fossify.commons.views.MyRecyclerView
import org.greenrobot.eventbus.EventBus

class AlarmsAdapter(
    activity: SimpleActivity,
    private var alarms: ArrayList<Alarm>,
    private val toggleAlarmInterface: ToggleAlarmInterface,
    recyclerView: MyRecyclerView,
    private val editAlarm: (Any) -> Unit,
) : MyRecyclerViewAdapter(activity, recyclerView, editAlarm), ItemTouchHelperContract {

    private val alarmRowsView = recyclerView
    private var startReorderDragListener: StartReorderDragListener
    private val togglePress = OkPress()

    fun cancelTogglePress() = togglePress.cancel()

    init {
        // RecyclerView's own layout-state restore follows the same alarm ID
        // across dataset rebinds (and sorting) instead of an unrelated position.
        setHasStableIds(true)
        setupDragListener(true)
        val touchHelper = ItemTouchHelper(ItemMoveCallback(this))
        touchHelper.attachToRecyclerView(recyclerView)

        startReorderDragListener = object : StartReorderDragListener {
            override fun requestDrag(viewHolder: RecyclerView.ViewHolder) {
                touchHelper.startDrag(viewHolder)
            }
        }
    }

    override fun getActionMenuId() = R.menu.cab_alarms

    override fun prepareActionMode(menu: Menu) {}

    override fun actionItemPressed(id: Int) {
        if (selectedKeys.isEmpty()) {
            return
        }

        when (id) {
            R.id.cab_delete -> deleteItems()
        }
    }

    override fun getSelectableItemCount() = alarms.size

    override fun getIsItemSelectable(position: Int) = true

    override fun getItemSelectionKey(position: Int) = alarms.getOrNull(position)?.id

    override fun getItemKeyPosition(key: Int) = alarms.indexOfFirst { it.id == key }

    @SuppressLint("NotifyDataSetChanged")
    override fun onActionModeCreated() {
        notifyDataSetChanged()
    }

    @SuppressLint("NotifyDataSetChanged")
    override fun onActionModeDestroyed() {
        notifyDataSetChanged()
    }

    override fun onRowClear(myViewHolder: ViewHolder?) {}

    override fun onRowSelected(myViewHolder: ViewHolder?) {}

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        return createViewHolder(ItemAlarmBinding.inflate(layoutInflater, parent, false).root)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val alarm = alarms[position]
        holder.itemView.bindClockPressIdentity(alarm.id)
        holder.bindView(
            any = alarm,
            allowSingleClick = true,
            allowLongClick = false
        ) { itemView, _ ->
            setupView(itemView, alarm, holder)
        }
        bindViewHolder(holder)

        // OK/touch toggles this exact bound alarm; editor is the right softkey.
        fun toggleBoundAlarm() {
            alarms.getOrNull(holder.bindingAdapterPosition)?.takeIf { it.id == alarm.id }?.let {
                setAlarmEnabled(it, !it.isEnabled)
            }
        }
        holder.itemView.setOnClickListener { toggleBoundAlarm() }
        holder.itemView.setOnLongClickListener { toggleBoundAlarm(); true }
    }

    /** A selected alarm toggles through the original guarded scheduling transaction. */
    private fun setAlarmEnabled(alarm: Alarm, enabled: Boolean) {
        if (alarm.isEnabled == enabled) return
        val expected = alarm.copy()
        if (enabled && alarm.isRecurring() && !activity.config.wasAlarmWarningShown) {
            ConfirmationDialog(
                activity = activity,
                messageId = org.fossify.commons.R.string.alarm_warning,
                positive = org.fossify.commons.R.string.ok,
                negative = 0
            ) {
                activity.config.wasAlarmWarningShown = true
                toggleAlarmInterface.alarmToggled(expected, enabled)
            }
        } else {
            toggleAlarmInterface.alarmToggled(expected, enabled)
        }
    }

    /** The on / off switch picture (see [DpadSwitchDrawable]), and an off alarm's time and days dimmed. */
    private fun showAlarmState(binding: ItemAlarmBinding, enabled: Boolean) {
        binding.alarmState.apply {
            applyClockState(if (enabled) R.string.dpad_clock_on else R.string.dpad_clock_off, enabled)
            contentDescription = activity.getString(if (enabled) R.string.dpad_clock_on else R.string.dpad_clock_off)
        }

        val alpha = if (enabled) 1f else activity.dpadOffAlpha()
        listOf(binding.alarmTime, binding.alarmDays, binding.alarmLabel).forEach { it.alpha = alpha }
    }

    /**
     * Keep the focused holder and list layout intact after an already committed
     * state-only change. The shared model is authoritative for future binds.
     */
    internal fun applyCommittedAlarmState(updated: Alarm): Boolean {
        val position = alarms.indexOfFirst { it.id == updated.id }
        val current = alarms.getOrNull(position) ?: return false
        if (!isAlarmStateOnlyChange(current, updated)) return false
        if (current == updated) return true
        alarms[position] = updated
        alarmRowsView.findViewHolderForAdapterPosition(position)
            ?.takeIf { it.itemId == updated.id.toLong() }
            ?.let { holder ->
                ItemAlarmBinding.bind(holder.itemView).apply {
                    alarmSwitch.isChecked = updated.isEnabled
                    showAlarmState(this, updated.isEnabled)
                }
            }
        return true
    }

    /** Only retain structure when the ordered persistent IDs and all nonstate fields match. */
    internal fun applyStateOnlyRefresh(updated: List<Alarm>): Boolean {
        if (alarms.size != updated.size ||
            alarms.indices.any { !isAlarmStateOnlyChange(alarms[it], updated[it]) }) return false
        for (position in alarms.indices) {
            if (alarms[position] != updated[position]) applyCommittedAlarmState(updated[position])
        }
        return true
    }

    fun confirmDelete(alarm: Alarm) {
        val expected = alarm.copy()
        ConfirmationDialog(activity) { deleteConfirmed(listOf(expected)) }
    }

    override fun getItemCount() = alarms.size

    override fun getItemId(position: Int): Long = alarms[position].id.toLong()

    @SuppressLint("NotifyDataSetChanged")
    fun updateItems(newItems: ArrayList<Alarm>) {
        alarms = newItems
        notifyDataSetChanged()
        finishActMode()
    }

    private fun deleteItems() {
        val expected = alarms.filter { it.id in selectedKeys }.map { it.copy() }
        if (expected.isEmpty()) return
        ConfirmationDialog(activity) {
            finishActMode()
            deleteConfirmed(expected)
        }
    }

    private fun deleteConfirmed(expected: List<Alarm>) {
        val app = activity.applicationContext
        ensureBackgroundThread {
            val deleted = expected.count { row -> runCatching { app.dbHelper.deleteAlarmIfUnchanged(row) }.getOrDefault(false) }
            if (deleted > 0) app.updateWidgets()
            activity.runOnUiThread {
                // Refresh even if a row changed after confirmation; never remove it optimistically.
                EventBus.getDefault().post(AlarmEvent.Refresh)
                if (deleted != expected.size && !activity.isFinishing && !activity.isDestroyed) {
                    activity.toast(org.fossify.commons.R.string.unknown_error_occurred)
                }
            }
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun setupView(view: View, alarm: Alarm, holder: ViewHolder) {
        val isSelected = selectedKeys.contains(alarm.id)
        ItemAlarmBinding.bind(view).apply {
            alarmHolder.isSelected = isSelected
            alarmDragHandle.beVisibleIf(selectedKeys.isNotEmpty())
            alarmDragHandle.applyColorFilter(textColor)
            alarmDragHandle.setOnTouchListener { _, event ->
                if (event.action == MotionEvent.ACTION_DOWN) {
                    startReorderDragListener.requestDrag(holder)
                }
                false
            }
            alarmTime.text = activity.getFormattedTime(
                passedSeconds = alarm.timeInMinutes * 60,
                showSeconds = false,
                makeAmPmSmaller = true
            )
            alarmTime.setTextColor(textColor)

            alarmDays.text = getAlarmSelectedDaysString(alarm)
            alarmDays.setTextColor(textColor)

            alarmLabel.text = alarm.label
            alarmLabel.setTextColor(textColor)
            alarmLabel.beVisibleIf(alarm.label.isNotEmpty())

            alarmSwitch.isChecked = alarm.isEnabled
            alarmSwitch.setColors(textColor, properPrimaryColor, backgroundColor)
            // Explicit state badge; OK switches, Left/Right change tabs.
            showAlarmState(this, alarm.isEnabled)
            alarmHolder.applyClockCard()
            alarmHolder.applyDpadFocusHighlight()

        }
    }

    private fun getAlarmSelectedDaysString(
        alarm: Alarm, isEnabled: Boolean = alarm.isEnabled,
    ): String {
        if (alarm.isRecurring()) {
            return if (alarm.days == EVERY_DAY_BIT) {
                activity.getString(org.fossify.commons.R.string.every_day)
            } else {
                activity.getSelectedDaysString(alarm.days)
            }
        }

        return when {
            !isEnabled -> resources.getString(R.string.not_scheduled)
            alarm.isToday() -> resources.getString(org.fossify.commons.R.string.today)
            else -> resources.getString(org.fossify.commons.R.string.tomorrow)
        }
    }

    override fun onRowMoved(fromPosition: Int, toPosition: Int) {
        alarms.move(fromPosition, toPosition)
        notifyItemMoved(fromPosition, toPosition)
        saveAlarmsCustomOrder(alarms)
        if (activity.config.alarmSort != SORT_BY_CUSTOM) {
            activity.config.alarmSort = SORT_BY_CUSTOM
        }
    }

    private fun saveAlarmsCustomOrder(alarms: ArrayList<Alarm>) {
        val alarmsCustomSortingIds = alarms.map { it.id }

        activity.config.alarmsCustomSorting = alarmsCustomSortingIds.joinToString { it.toString() }
    }
}
