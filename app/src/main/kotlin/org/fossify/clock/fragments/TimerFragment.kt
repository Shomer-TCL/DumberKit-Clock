package org.fossify.clock.fragments

import org.fossify.clock.helpers.focusItem
import org.fossify.clock.helpers.warmTabNeedsRefresh
import org.fossify.clock.helpers.applyDpadFocusHighlight
import org.fossify.clock.helpers.applyClockCard
import org.fossify.clock.helpers.clockTimerPresetMinutes
import org.fossify.clock.helpers.clockTimerPresetSeconds
import org.fossify.commons.extensions.applyColorFilter
import org.fossify.clock.R
import org.fossify.clock.interfaces.DpadScreen
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import org.fossify.clock.activities.SimpleActivity
import org.fossify.clock.activities.MainActivity
import org.fossify.clock.helpers.focusedAdapterPosition
import org.fossify.clock.models.TimerState
import org.fossify.clock.adapters.TimerAdapter
import org.fossify.clock.databinding.FragmentTimerBinding
import org.fossify.clock.dialogs.ChangeTimerSortDialog
import org.fossify.clock.dialogs.EditTimerDialog
import org.fossify.clock.extensions.config
import org.fossify.clock.extensions.createNewTimer
import org.fossify.clock.extensions.timerHelper
import org.fossify.clock.helpers.DisabledItemChangeAnimator
import org.fossify.clock.helpers.SORT_BY_TIMER_DURATION
import org.fossify.clock.models.Timer
import org.fossify.clock.models.TimerEvent
import org.fossify.commons.extensions.beVisibleIf
import org.fossify.commons.dialogs.RadioGroupDialog
import org.fossify.commons.models.RadioItem
import org.fossify.commons.extensions.getProperBackgroundColor
import org.fossify.commons.extensions.getProperTextColor
import org.fossify.commons.extensions.hideKeyboard
import org.fossify.commons.extensions.updateTextColors
import org.fossify.commons.helpers.SORT_BY_CUSTOM
import org.fossify.commons.helpers.SORT_BY_DATE_CREATED
import org.fossify.commons.models.AlarmSound
import org.greenrobot.eventbus.EventBus
import org.greenrobot.eventbus.Subscribe
import org.greenrobot.eventbus.ThreadMode

class TimerFragment : Fragment(), DpadScreen {
    private lateinit var binding: FragmentTimerBinding
    private lateinit var timerAdapter: TimerAdapter
    private val pendingTimer = TimerTarget()
    private val listRequests = AlarmSummaryRequests()
    private var editorOwner: Any? = null
    private var currentEditAlarmDialog: EditTimerDialog? = null
    private var wereTimersShown = false
    private var rememberedTimerId: Int? = null
    private var rememberedAddRow = false
    private var timersDirty = true
    private var timersLoaded = false
    private var timersLoadInFlight = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        EventBus.getDefault().register(this)
    }

    override fun onDestroyView() {
        listRequests.begin()
        pendingTimer.clear()
        timerAdapter.cancelKeyPress()
        editorOwner = null
        currentEditAlarmDialog = null
        super.onDestroyView()
    }

    override fun cancelDpadPress() {
        pendingTimer.clear()
        if (this::timerAdapter.isInitialized) timerAdapter.cancelKeyPress()
    }

    override fun onDestroy() {
        EventBus.getDefault().unregister(this)
        super.onDestroy()
    }

    private fun focusedTimer(): Timer? = if (view != null && this::timerAdapter.isInitialized)
        timerAdapter.timerAt(binding.timersList.focusedAdapterPosition()) else null

    override fun rememberFocus() {
        if (view == null) return
        rememberedAddRow = binding.timersAdd.root.isFocused
        rememberedTimerId = focusedTimer()?.id
    }

    override fun focusFirst(): Boolean {
        if (view == null || !this::timerAdapter.isInitialized || (activity as? MainActivity)?.showingTimer() != true) return false
        val list = binding.timersList
        val index = rememberedTimerId?.let(timerAdapter::getItemKeyPosition)?.takeIf { it >= 0 } ?: 0
        if (rememberedAddRow || !list.focusItem(index) { view === binding.root && (activity as? MainActivity)?.showingTimer() == true }) {
            binding.timersAdd.root.requestFocusFromTouch()
        }
        return true
    }

    override fun primaryActionLabel(): Int = when (focusedTimer()?.state) {
        is TimerState.Running -> R.string.dpad_pause
        is TimerState.Paused -> R.string.dpad_clock_resume
        is TimerState.Idle, is TimerState.Finished -> R.string.dpad_start
        else -> R.string.dpad_clock_add
    }

    override fun secondaryAction(): Pair<Int, () -> Unit>? {
        if (view == null) return null
        val timer = focusedTimer() ?: return R.string.dpad_clock_add to ::addTimer
        return if (timer.state is TimerState.Idle) {
            org.fossify.commons.R.string.edit to { timerAdapter.timerAt(timerAdapter.getItemKeyPosition(timer.id ?: -1))?.let { openEditTimer(it) } }
        } else R.string.dpad_reset to { timerAdapter.resetSelectedTimer(timer) }
    }

    override fun getDpadMenuItems(): List<Pair<Int, () -> Unit>> {
        if (view == null) return emptyList()
        val items = ArrayList<Pair<Int, () -> Unit>>()
        items += R.string.new_timer to ::addTimer
        items += R.string.dpad_clock_timer_presets to ::showTimerPresets
        focusedTimer()?.let { timer ->
            items += org.fossify.commons.R.string.edit to { timerAdapter.timerAt(timerAdapter.getItemKeyPosition(timer.id ?: -1))?.let { openEditTimer(it) } }
            if (timer.state !is TimerState.Idle) items += R.string.dpad_reset to { timerAdapter.resetSelectedTimer(timer) }
            items += org.fossify.commons.R.string.delete to { timerAdapter.confirmDeleteSelectedTimer(timer) }
        }
        items += R.string.dpad_sort to ::showSortingDialog
        return items
    }

    fun addTimer() {
        activity?.run {
            hideKeyboard()
            openEditTimer(createNewTimer())
        }
    }

    private fun showTimerPresets() {
        val owner = activity as? SimpleActivity ?: return
        val screen = view ?: return
        val items = arrayListOf<RadioItem>()
        for (minutes in clockTimerPresetMinutes) {
            items.add(RadioItem(minutes, getString(R.string.dpad_clock_timer_minutes, minutes)))
        }
        RadioGroupDialog(owner, items, 5) {
            val minutes = it as? Int ?: return@RadioGroupDialog
            val presetSeconds = clockTimerPresetSeconds(minutes) ?: return@RadioGroupDialog
            if (activity !== owner || view !== screen) return@RadioGroupDialog
            openEditTimer(owner.createNewTimer().apply { seconds = presetSeconds }, keepPrefill = true)
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View {
        binding = FragmentTimerBinding.inflate(inflater, container, false).apply {
            timersList.itemAnimator = DisabledItemChangeAnimator()
            // the scroll view would take the focus itself, only the timers and the "+" row should
            timerFragment.isFocusable = false
            timersAdd.dpadAddRowLabel.setText(R.string.new_timer)
            timersAdd.root.applyClockCard()
            timersAdd.root.applyDpadFocusHighlight()
            timersAdd.root.setOnClickListener { addTimer() }
        }

        wereTimersShown = false
        timersDirty = true
        timersLoaded = false
        timersLoadInFlight = false
        initOrUpdateAdapter()
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        refreshTimers() // preload once with the fragment view already attached
        val screen = binding
        // The default timer is created asynchronously on a fresh installation.
        if (context?.config?.appRunCount == 1) {
            Handler(Looper.getMainLooper()).postDelayed({
                if (this@TimerFragment.view === screen.root && warmTabNeedsRefresh(timersLoaded, timersDirty, timersLoadInFlight)) refreshTimers()
            }, 1000)
        }
    }

    private fun initOrUpdateAdapter() {
        if (this::timerAdapter.isInitialized && binding.timersList.adapter === timerAdapter) {
            timerAdapter.updatePrimaryColor()
            timerAdapter.updateBackgroundColor(requireContext().getProperBackgroundColor())
            timerAdapter.updateTextColor(requireContext().getProperTextColor())
        } else {
            timerAdapter = TimerAdapter(
                simpleActivity = requireActivity() as SimpleActivity,
                recyclerView = binding.timersList,
                onRefresh = ::refreshTimers,
                onItemClick = { openEditTimer(it) }
            )
            binding.timersList.adapter = timerAdapter
        }
    }

    override fun onResume() {
        super.onResume()
        updateColors()
        if (warmTabNeedsRefresh(timersLoaded, timersDirty, timersLoadInFlight)) refreshTimers()
    }

    override fun onShomerLookChanged() = updateColors()

    private fun updateColors() {
        requireContext().updateTextColors(binding.root)
        binding.timersAdd.dpadAddRowIcon.applyColorFilter(requireContext().getProperTextColor())
        binding.timersAdd.root.applyClockCard()
        initOrUpdateAdapter()
    }

    fun showSortingDialog() {
        ChangeTimerSortDialog(activity as SimpleActivity) {
            refreshTimers()
        }
    }

    private fun refreshTimers() {
        if (!this::binding.isInitialized) return
        val screen = binding
        val screenActivity = activity ?: return
        val request = listRequests.begin()
        timersLoadInFlight = true
        val settings = screenActivity.config
        val sort = settings.timerSort
        val custom = settings.timersCustomSorting
        screenActivity.timerHelper.readTimers { result ->
            val timers = result.getOrNull()
            if (timers == null) {
                screenActivity.runOnUiThread {
                    if (view === screen.root && listRequests.isCurrent(request)) {
                        timersLoadInFlight = false
                        timersDirty = true
                    }
                }
                return@readTimers
            }
            val sorted = when (sort) {
                SORT_BY_TIMER_DURATION -> timers.sortedBy { it.seconds }
                SORT_BY_DATE_CREATED -> timers.sortedBy { it.id }
                SORT_BY_CUSTOM -> stableCustomOrder(timers.sortedBy { it.id }, custom) { it.id }
                else -> timers
            }

            screenActivity.runOnUiThread {
                if (view !== screen.root || !listRequests.isCurrent(request)) return@runOnUiThread
                val adapter = timerAdapter
                adapter.submitList(sorted.toMutableList()) {
                    screen.root.post afterList@{
                        if (view !== screen.root || screen.timersList.adapter !== adapter || !listRequests.isCurrent(request)) return@afterList
                        screen.timersPlaceholder.beVisibleIf(adapter.itemCount == 0)
                        if (pendingTimer.current != null) {
                            seekCurrentTimer(screen, adapter)
                        } else if (adapter.itemCount != 0 && screen.timersAdd.root.isFocused && !wereTimersShown) {
                            screen.timersList.focusItem(0) {
                                mayMoveInitialTimerFocus(
                                    sameScreen = view === screen.root,
                                    visibleFocusedWindow = screen.root.isShown && screen.root.hasWindowFocus(),
                                    addRowStillFocused = screen.timersAdd.root.isFocused && pendingTimer.current == null,
                                )
                            }
                        }
                        if (adapter.itemCount != 0) wereTimersShown = true
                        timersDirty = false
                        timersLoaded = true
                        timersLoadInFlight = false
                        (activity as? MainActivity)?.refreshFooter()
                    }
                }
            }
        }
    }

    private fun seekCurrentTimer(screen: FragmentTimerBinding, adapter: TimerAdapter) {
        val request = pendingTimer.current ?: return
        if (view !== screen.root || !screen.root.isShown || screen.timersList.adapter !== adapter) return
        val list = screen.timersList
        fun focusNow(attemptsLeft: Int) {
            if (!pendingTimer.owns(request) || view !== screen.root || list.adapter !== adapter || !screen.root.isShown) return
            // Re-resolve after layout as the live list may have sorted again.
            val position = pendingTimer.position(request, adapter::getItemKeyPosition)
            if (position < 0) {
                pendingTimer.clear()
                return
            }
            val row = list.findViewHolderForAdapterPosition(position)?.takeIf { it.itemId == request.id.toLong() }?.itemView
            if (row != null && list.hasWindowFocus() && row.requestFocusFromTouch()) {
                pendingTimer.clear()
            } else if (attemptsLeft > 0) {
                if (row == null) list.scrollToPosition(position)
                list.postDelayed({ focusNow(attemptsLeft - 1) }, 40L)
            } else if (pendingTimer.owns(request)) {
                pendingTimer.clear()
            }
        }
        focusNow(8)
    }

    @Subscribe(threadMode = ThreadMode.MAIN)
    fun onMessageEvent(@Suppress("unused") event: TimerEvent.Refresh) {
        timersDirty = true
        if ((activity as? MainActivity)?.showingTimer() == true) refreshTimers()
        else {
            listRequests.begin() // discard an older hidden query; load once when revisited
            timersLoadInFlight = false
        }
    }

    fun updateAlarmSound(alarmSound: AlarmSound) {
        currentEditAlarmDialog?.updateAlarmSound(alarmSound)
    }

    fun updatePosition(timerId: Int) {
        pendingTimer.replace(timerId)
        if (timerId > 0 && view != null) refreshTimers()
    }

    private fun openEditTimer(timer: Timer, keepPrefill: Boolean = false) {
        val safeActivity = activity as? SimpleActivity ?: return
        val owner = Any()
        editorOwner = owner
        currentEditAlarmDialog = EditTimerDialog(
            safeActivity,
            timer,
            keepPrefill = keepPrefill,
            onCancel = {
                if (editorOwner === owner) {
                    editorOwner = null
                    currentEditAlarmDialog = null
                }
            },
        ) {
            if (editorOwner === owner) {
                editorOwner = null
                currentEditAlarmDialog = null
                refreshTimers()
            }
        }
    }
}
