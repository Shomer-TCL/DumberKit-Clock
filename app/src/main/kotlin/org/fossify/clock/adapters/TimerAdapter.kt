package org.fossify.clock.adapters

import org.fossify.clock.helpers.dpadOffAlpha
import android.annotation.SuppressLint
import android.view.KeyEvent
import org.fossify.clock.dpad.OkPressKey
import android.view.Menu
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ItemTouchHelper
import androidx.recyclerview.widget.RecyclerView
import org.fossify.clock.R
import org.fossify.clock.activities.SimpleActivity
import org.fossify.clock.databinding.ItemTimerBinding
import org.fossify.clock.extensions.config
import org.fossify.clock.extensions.getFormattedDuration
import org.fossify.clock.extensions.hideTimerNotification
import org.fossify.clock.extensions.secondsToMillis
import org.fossify.clock.extensions.timerHelper
import org.fossify.clock.helpers.applyDpadFocusHighlight
import org.fossify.clock.helpers.bindClockPressIdentity
import org.fossify.clock.helpers.applyClockCard
import org.fossify.clock.helpers.applyClockState
import org.fossify.clock.helpers.dpadPopupMenu
import org.fossify.clock.models.Timer
import org.fossify.clock.views.DpadSwitchDrawable
import org.fossify.clock.models.TimerEvent
import org.fossify.clock.models.TimerState.Finished
import org.fossify.clock.models.TimerState.Idle
import org.fossify.clock.models.TimerState.Paused
import org.fossify.clock.models.TimerState.Running
import org.fossify.commons.adapters.MyRecyclerViewAdapter
import org.fossify.commons.adapters.MyRecyclerViewListAdapter
import org.fossify.commons.dialogs.ConfirmationDialog
import org.fossify.commons.dialogs.PermissionRequiredDialog
import org.fossify.commons.extensions.adjustAlpha
import org.fossify.commons.extensions.applyColorFilter
import org.fossify.commons.extensions.getContrastColor
import org.fossify.commons.extensions.beVisibleIf
import org.fossify.commons.extensions.getFormattedDuration
import org.fossify.commons.extensions.move
import org.fossify.commons.extensions.openNotificationSettings
import org.fossify.commons.helpers.SORT_BY_CUSTOM
import org.fossify.commons.interfaces.ItemMoveCallback
import org.fossify.commons.interfaces.ItemTouchHelperContract
import org.fossify.commons.interfaces.StartReorderDragListener
import org.fossify.commons.views.MyRecyclerView
import org.greenrobot.eventbus.EventBus

class TimerAdapter(
    private val simpleActivity: SimpleActivity,
    recyclerView: MyRecyclerView,
    onRefresh: () -> Unit,
    private val onItemClick: (Timer) -> Unit,
) : MyRecyclerViewListAdapter<Timer>(
    activity = simpleActivity,
    recyclerView = recyclerView,
    diffUtil = diffUtil,
    itemClick = onItemClick,
    onRefresh = onRefresh
), ItemTouchHelperContract {

    private var startReorderDragListener: StartReorderDragListener
    private val timerArrowPress = TimerArrowPress()
    private val toggleInFlight = mutableSetOf<Int>()

    fun cancelKeyPress() = timerArrowPress.cancel()

    companion object {
        private val diffUtil = object : DiffUtil.ItemCallback<Timer>() {
            override fun areItemsTheSame(oldItem: Timer, newItem: Timer): Boolean {
                return oldItem.id == newItem.id
            }

            override fun areContentsTheSame(oldItem: Timer, newItem: Timer): Boolean {
                return oldItem == newItem
            }
        }
    }

    init {
        setupDragListener(true)
        setHasStableIds(true)
        stateRestorationPolicy = RecyclerView.Adapter.StateRestorationPolicy.PREVENT_WHEN_EMPTY

        val touchHelper = ItemTouchHelper(ItemMoveCallback(this))
        touchHelper.attachToRecyclerView(recyclerView)
        startReorderDragListener = object : StartReorderDragListener {
            override fun requestDrag(viewHolder: RecyclerView.ViewHolder) {
                touchHelper.startDrag(viewHolder)
            }
        }
    }

    override fun getItemId(position: Int): Long {
        return getItem(position).id!!.toLong()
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

    override fun getSelectableItemCount() = itemCount

    override fun getIsItemSelectable(position: Int) = true

    override fun getItemSelectionKey(position: Int) = getItem(position).id

    override fun getItemKeyPosition(key: Int): Int {
        var position = -1
        for (i in 0 until itemCount) {
            if (key == getItem(i).id) {
                position = i
                break
            }
        }
        return position
    }

    @SuppressLint("NotifyDataSetChanged")
    override fun onActionModeCreated() {
        notifyDataSetChanged()
    }

    @SuppressLint("NotifyDataSetChanged")
    override fun onActionModeDestroyed() {
        notifyDataSetChanged()
    }

    override fun onRowClear(myViewHolder: MyRecyclerViewAdapter.ViewHolder?) {}

    override fun onRowSelected(myViewHolder: MyRecyclerViewAdapter.ViewHolder?) {}

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        return createViewHolder(ItemTimerBinding.inflate(layoutInflater, parent, false).root)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        holder.itemView.bindClockPressIdentity(getItem(position).id)
        holder.bindView(
            item = getItem(position),
            allowSingleClick = true,
            allowLongClick = false
        ) { itemView, _ ->
            setupView(view = itemView, timer = getItem(position), holder = holder)
        }
        bindViewHolder(holder)

        // OK changes the timer's run state directly, without opening a menu.
        val boundId = getItem(position).id
        fun toggleBoundTimer() {
            currentTimer(holder)?.takeIf { it.id == boundId }?.let(::toggleTimer)
        }
        holder.itemView.setOnClickListener { toggleBoundTimer() }
        holder.itemView.setOnLongClickListener { toggleBoundTimer(); true }
    }

    private fun currentTimer(holder: ViewHolder) = holder.bindingAdapterPosition.takeIf { it != RecyclerView.NO_POSITION }?.let(::getItem)

    private fun isResetPossible(timer: Timer) = timer.state is Running || timer.state is Paused || timer.state is Finished

    fun timerAt(position: Int): Timer? = currentList.getOrNull(position)

    fun resetSelectedTimer(timer: Timer) {
        currentList.firstOrNull { it.id == timer.id }?.takeIf(::isResetPossible)?.let(::resetTimer)
    }

    fun confirmDeleteSelectedTimer(timer: Timer) {
        ConfirmationDialog(activity) {
            currentList.firstOrNull { it.id == timer.id }?.let(::deleteTimer)
        }
    }

    private fun deleteItems() {
        val positions = getSelectedItemPositions()
        val timersToRemove = positions.map { position ->
            getItem(position)
        }
        finishActMode()
        timersToRemove.forEach(::deleteTimer)
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun setupView(view: View, timer: Timer, holder: ViewHolder) {
        ItemTimerBinding.bind(view).apply {
            val isSelected = selectedKeys.contains(timer.id)
            timerFrame.isSelected = isSelected
            timerFrame.applyClockCard()
            timerFrame.applyDpadFocusHighlight()
            timerDragHandle.beVisibleIf(selectedKeys.isNotEmpty())
            timerDragHandle.applyColorFilter(textColor)
            timerDragHandle.setOnTouchListener { _, event ->
                if (event.action == MotionEvent.ACTION_DOWN) {
                    startReorderDragListener.requestDrag(holder)
                }
                false
            }

            timerLabel.setTextColor(textColor)
            timerLabel.setHintTextColor(textColor.adjustAlpha(0.7f))
            timerLabel.text = timer.label
            timerLabel.beVisibleIf(timer.label.isNotEmpty())

            timerTime.setTextColor(textColor)
            timerTime.text = when (timer.state) {
                is Finished -> 0.getFormattedDuration()
                is Idle -> timer.seconds.getFormattedDuration()
                is Paused -> timer.state.tick.getFormattedDuration()
                is Running -> timer.state.tick.getFormattedDuration()
            }

            val stateLabel = when (timer.state) {
                is Idle -> R.string.dpad_clock_ready
                is Running -> R.string.dpad_clock_running
                is Paused -> R.string.dpad_clock_paused
                is Finished -> R.string.dpad_clock_done
            }
            timerState.applyClockState(stateLabel, timer.state is Running)
            timerState.contentDescription = activity.getString(stateLabel)
        }
    }

    private fun toggleTimer(timer: Timer) {
        val id = timer.id ?: return
        if (!toggleInFlight.add(id)) return
        // A warm row may be one tick old on return from a different tab. Read
        // only this selected record, not the whole list, before the command.
        simpleActivity.timerHelper.readTimer(id) { result ->
            simpleActivity.runOnUiThread {
                val selected = result.getOrNull()
                if (selected == null || selected.id != id || simpleActivity.isDestroyed) {
                    toggleInFlight.remove(id)
                    return@runOnUiThread
                }
                when (val state = selected.state) {
                    is Running -> {
                        toggleInFlight.remove(id)
                        EventBus.getDefault().post(TimerEvent.Pause(id, state.tick))
                    }
                    else -> simpleActivity.handleNotificationPermission { granted ->
                        toggleInFlight.remove(id)
                        if (granted && !simpleActivity.isDestroyed) {
                            val duration = if (state is Paused) state.tick else selected.seconds.secondsToMillis
                            EventBus.getDefault().post(TimerEvent.Start(id, duration))
                        } else if (!simpleActivity.isDestroyed) {
                            PermissionRequiredDialog(
                                activity = activity,
                                textId = org.fossify.commons.R.string.allow_notifications_reminders,
                                positiveActionCallback = { activity.openNotificationSettings() }
                            )
                        }
                    }
                }
            }
        }
    }

    private fun resetTimer(timer: Timer) {
        EventBus.getDefault().post(TimerEvent.Reset(timer.id!!))
        simpleActivity.hideTimerNotification(timer.id!!)
    }

    private fun deleteTimer(timer: Timer) {
        val id = timer.id ?: return
        EventBus.getDefault().post(TimerEvent.Delete(id))
    }

    override fun onRowMoved(fromPosition: Int, toPosition: Int) {
        val timers = currentList.toMutableList()
        timers.move(fromPosition, toPosition)
        submitList(timers)
        saveAlarmsCustomOrder(ArrayList(timers))
        if (simpleActivity.config.timerSort != SORT_BY_CUSTOM) {
            simpleActivity.config.timerSort = SORT_BY_CUSTOM
        }
    }

    private fun saveAlarmsCustomOrder(alarms: ArrayList<Timer>) {
        val timersCustomSortingIds = alarms.map { it.id }
        simpleActivity.config.timersCustomSorting =
            timersCustomSortingIds.joinToString { it.toString() }
    }
}
