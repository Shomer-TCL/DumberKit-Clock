package org.fossify.clock.fragments

import org.fossify.clock.helpers.focusedAdapterPosition
import org.fossify.clock.helpers.focusItem
import org.fossify.clock.helpers.applyDpadFocusHighlight
import org.fossify.clock.helpers.applyClockCard
import org.fossify.clock.helpers.warmTabNeedsRefresh
import org.fossify.commons.extensions.applyColorFilter
import org.fossify.clock.R
import org.fossify.clock.interfaces.DpadScreen
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import org.fossify.clock.activities.MainActivity
import org.fossify.clock.activities.SimpleActivity
import org.fossify.clock.adapters.AlarmsAdapter
import org.fossify.clock.databinding.FragmentAlarmBinding
import org.fossify.clock.dialogs.ChangeAlarmSortDialog
import org.fossify.clock.dialogs.EditAlarmDialog
import org.fossify.clock.extensions.alarmController
import org.fossify.clock.extensions.cancelAlarmClock
import org.fossify.clock.extensions.config
import org.fossify.clock.extensions.createNewAlarm
import org.fossify.clock.extensions.dbHelper
import org.fossify.clock.extensions.firstDayOrder
import org.fossify.clock.extensions.handleFullScreenNotificationsPermission
import org.fossify.clock.extensions.updateWidgets
import org.fossify.clock.extensions.upcomingAlarmLock
import org.fossify.clock.helpers.DEFAULT_ALARM_MINUTES
import org.fossify.clock.helpers.SORT_BY_ALARM_TIME
import org.fossify.clock.helpers.SORT_BY_DATE_AND_TIME
import org.fossify.clock.helpers.getTomorrowBit
import org.fossify.clock.helpers.getCurrentDayMinutes
import org.fossify.clock.interfaces.ToggleAlarmInterface
import org.fossify.clock.models.Alarm
import org.fossify.clock.models.AlarmEvent
import org.fossify.commons.extensions.beVisibleIf
import org.fossify.commons.extensions.getProperBackgroundColor
import org.fossify.commons.extensions.getProperTextColor
import org.fossify.commons.extensions.getProperPrimaryColor
import java.time.LocalDate
import org.fossify.commons.extensions.toast
import org.fossify.commons.extensions.updateTextColors
import org.fossify.commons.helpers.SORT_BY_CUSTOM
import org.fossify.commons.helpers.SORT_BY_DATE_CREATED
import org.fossify.commons.helpers.ensureBackgroundThread
import org.fossify.commons.models.AlarmSound
import org.greenrobot.eventbus.EventBus
import org.greenrobot.eventbus.Subscribe
import org.greenrobot.eventbus.ThreadMode

class AlarmFragment : Fragment(), ToggleAlarmInterface, DpadScreen {
    private var wereAlarmsLoaded = false
    private var focusFirstWhenLoaded = false
    private val listRequests = AlarmSummaryRequests()
    private var focusGeneration = Any()
    private var alarms = ArrayList<Alarm>()
    private var rememberedAlarmId: Int? = null
    private var rememberedAddRow = false
    private var alarmDirty = true
    private var alarmLoadInFlight = false
    private var alarmPresentation: List<Any>? = null
    private var currentEditAlarmDialog: EditAlarmDialog? = null
    private val toggleRequests = mutableMapOf<Int, Any>()

    private lateinit var binding: FragmentAlarmBinding

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View {
        wereAlarmsLoaded = false
        alarmDirty = true
        alarmLoadInFlight = false
        alarmPresentation = null
        binding = FragmentAlarmBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        // Preload the existing alarm rows once so the first tab transition is warm.
        setupViews()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        EventBus.getDefault().register(this)
    }

    override fun onDestroy() {
        EventBus.getDefault().unregister(this)
        super.onDestroy()
    }

    override fun onResume() {
        super.onResume()
        setupViews()
    }

    override fun onShomerLookChanged() = setupViews()

    fun showSortingDialog() {
        ChangeAlarmSortDialog(activity as SimpleActivity) {
            setupAlarms()
        }
    }

    private fun setupViews() {
        binding.apply {
            requireContext().updateTextColors(alarmFragment)
            // the scroll view would take the focus itself, only the alarms and the "+" row should
            alarmFragment.isFocusable = false
            alarmsAdd.dpadAddRowLabel.setText(R.string.add_alarm)
            alarmsAdd.dpadAddRowIcon.applyColorFilter(requireContext().getProperTextColor())
            alarmsAdd.root.applyClockCard()
            alarmsAdd.root.applyDpadFocusHighlight()
            alarmsAdd.root.setOnClickListener { addAlarm() }
        }

        val safeContext = context ?: return
        val presentation = listOf(
            safeContext.config.use24HourFormat,
            safeContext.config.firstDayOfWeek,
            safeContext.config.alarmSort,
            safeContext.getProperTextColor(),
            safeContext.getProperBackgroundColor(),
            safeContext.getProperPrimaryColor(),
            LocalDate.now()
        )
        val changed = presentation != alarmPresentation
        alarmPresentation = presentation
        if (warmTabNeedsRefresh(wereAlarmsLoaded, alarmDirty, alarmLoadInFlight)) {
            setupAlarms()
        } else if (changed) {
            // Palette/time-format changes can rebind the retained rows without
            // throwing away the list or repeating the database query.
            (binding.alarmsList.adapter as? AlarmsAdapter)?.apply {
                updatePrimaryColor()
                updateBackgroundColor(safeContext.getProperBackgroundColor())
                updateTextColor(safeContext.getProperTextColor())
                updateItems(alarms)
            }
        }
    }

    override fun onDestroyView() {
        cancelDpadPress()
        toggleRequests.clear()
        currentEditAlarmDialog = null
        super.onDestroyView()
    }

    override fun cancelDpadPress() {
        focusFirstWhenLoaded = false
        focusGeneration = Any()
        if (this::binding.isInitialized) (binding.alarmsList.adapter as? AlarmsAdapter)?.cancelTogglePress()
    }

    /** The first alarm (or the "+" row without alarms); opened before they're loaded, it waits for them. */
    override fun focusFirst(): Boolean {
        if (!wereAlarmsLoaded || view == null) {
            focusFirstWhenLoaded = true
            return true
        }

        val screen = binding
        val ticket = focusGeneration
        if (!ownsFocusRequest(screen, ticket)) return false
        val position = alarms.indexOfFirst { it.id == rememberedAlarmId }.coerceAtLeast(0)
        if (!rememberedAddRow && position == 0) screen.alarmFragment.scrollTo(0, 0)
        if (rememberedAddRow || alarms.isEmpty() || !screen.alarmsList.focusItem(position) { ownsFocusRequest(screen, ticket) }) {
            screen.alarmsAdd.root.requestFocus()
        }
        return true
    }

    private fun ownsFocusRequest(screen: FragmentAlarmBinding, ticket: Any): Boolean =
        view === screen.root && screen.root.isShown && focusGeneration === ticket && (activity as? MainActivity)?.showingAlarm() == true

    private fun focusedAlarm() = if (view != null && this::binding.isInitialized)
        alarms.getOrNull(binding.alarmsList.focusedAdapterPosition()) else null

    override fun rememberFocus() {
        if (view == null) return
        rememberedAddRow = binding.alarmsAdd.root.isFocused
        rememberedAlarmId = focusedAlarm()?.id
    }

    override fun primaryActionLabel(): Int = focusedAlarm()?.let {
        if (it.isEnabled) R.string.dpad_turn_off else R.string.dpad_turn_on
    } ?: R.string.dpad_clock_add

    override fun secondaryAction(): Pair<Int, () -> Unit>? {
        if (view == null) return null
        val id = focusedAlarm()?.id ?: return R.string.dpad_clock_add to ::addAlarm
        return org.fossify.commons.R.string.edit to {
            alarms.firstOrNull { it.id == id }?.let(::openEditAlarm)
        }
    }

    override fun getDpadMenuItems(): List<Pair<Int, () -> Unit>> {
        if (view == null) return emptyList()
        val items = ArrayList<Pair<Int, () -> Unit>>()
        items += R.string.add_alarm to ::addAlarm
        val alarm = focusedAlarm()
        val adapter = binding.alarmsList.adapter as? AlarmsAdapter
        if (alarm != null && adapter != null) {
            items += org.fossify.commons.R.string.edit to { alarms.firstOrNull { it.id == alarm.id }?.let(::openEditAlarm) }
            items += org.fossify.commons.R.string.delete to { alarms.firstOrNull { it.id == alarm.id }?.let(adapter::confirmDelete) }
        }
        items += R.string.dpad_sort to ::showSortingDialog
        return items
    }

    fun addAlarm() {
        val newAlarm = binding.root.context.createNewAlarm(DEFAULT_ALARM_MINUTES, 0)
        newAlarm.isEnabled = true
        newAlarm.days = getTomorrowBit()
        openEditAlarm(newAlarm)
    }

    private fun getSortedAlarms(callback: (alarms: ArrayList<Alarm>) -> Unit) {
        val safeContext = context ?: return
        ensureBackgroundThread {
            var newAlarms = context?.dbHelper?.getAlarms()
            if (newAlarms == null) {
                activity?.runOnUiThread {
                    callback(arrayListOf())
                }
                return@ensureBackgroundThread
            }

            when (safeContext.config.alarmSort) {
                SORT_BY_ALARM_TIME -> newAlarms.sortBy { it.timeInMinutes }
                SORT_BY_DATE_CREATED -> newAlarms.sortBy { it.id }
                SORT_BY_DATE_AND_TIME -> newAlarms.sortWith(compareBy<Alarm> {
                    safeContext.firstDayOrder(it.days)
                }.thenBy {
                    it.timeInMinutes
                })

                SORT_BY_CUSTOM -> {
                    newAlarms = ArrayList(stableCustomOrder(newAlarms.sortedBy { it.id }, safeContext.config.alarmsCustomSorting) { it.id })
                }
            }

            activity?.runOnUiThread {
                callback(newAlarms)
            }
        }
    }

    private fun restoreAlarmFocus(screen: FragmentAlarmBinding, id: Int, ticket: Any, stillCurrent: () -> Boolean) {
        fun owns() = ownsFocusRequest(screen, ticket) && stillCurrent()
        fun restore(attempts: Int) {
            if (!owns()) return
            val position = alarms.indexOfFirst { it.id == id }
            if (position < 0) return
            if (screen.root.hasWindowFocus()) {
                if (focusedAlarm()?.id == id) {
                    (activity as? MainActivity)?.refreshFooter()
                    return
                }
                val holder = screen.alarmsList.findViewHolderForAdapterPosition(position)
                if (holder?.itemId == id.toLong()) {
                    holder.itemView.requestFocusFromTouch()
                } else {
                    screen.alarmsList.scrollToPosition(position)
                }
                if (focusedAlarm()?.id == id) {
                    (activity as? MainActivity)?.refreshFooter()
                    return
                }
            }
            // RequestFocus can fail during an in-progress layout; retry the
            // specific stable ID only (not an unrelated position or new screen).
            if (attempts > 0) screen.alarmsList.postDelayed({ restore(attempts - 1) }, 50L)
        }
        screen.alarmsList.post { restore(30) }
    }

    private fun setupAlarms(preferredFocusId: Int? = null, expectedFocusGeneration: Any = focusGeneration) {
        if (!this::binding.isInitialized || view !== binding.root) return
        val screen = binding
        val focusId = preferredFocusId ?: focusedAlarm()?.id
        val focusTicket = expectedFocusGeneration
        val load = listRequests.begin()
        alarmLoadInFlight = true
        getSortedAlarms { sortedAlarms ->
            if (view !== screen.root || !listRequests.isCurrent(load)) return@getSortedAlarms
            val safeActivity = activity as? SimpleActivity ?: return@getSortedAlarms
            val currAdapter = binding.alarmsList.adapter as? AlarmsAdapter
            if (currAdapter == null) {
                alarms = sortedAlarms
                AlarmsAdapter(
                    activity = safeActivity,
                    alarms = alarms,
                    toggleAlarmInterface = this,
                    recyclerView = binding.alarmsList
                ) { openEditAlarm(it as Alarm) }.also { binding.alarmsList.adapter = it }
            } else {
                // Scheduler notification after a normal toggle reads identical
                // rows. Never rebuild/rebind that retained list or move focus.
                val retained = currAdapter.applyStateOnlyRefresh(sortedAlarms)
                if (!retained) {
                    alarms = sortedAlarms
                    currAdapter.apply {
                        updatePrimaryColor()
                        updateBackgroundColor(safeActivity.getProperBackgroundColor())
                        updateTextColor(safeActivity.getProperTextColor())
                        updateItems(alarms)
                    }
                }
                if (focusId != null && (!retained || preferredFocusId != null)) {
                    restoreAlarmFocus(screen, focusId, focusTicket) { listRequests.isCurrent(load) }
                }
            }
            binding.alarmsPlaceholder.beVisibleIf(alarms.isEmpty())
            wereAlarmsLoaded = true
            alarmLoadInFlight = false
            alarmDirty = false
            (activity as? MainActivity)?.refreshFooter()
            if (focusFirstWhenLoaded) {
                focusFirstWhenLoaded = false
                focusFirst()
            }
        }
    }

    private fun openEditAlarm(alarm: Alarm) {
        val editorFocusTicket = focusGeneration
        currentEditAlarmDialog = EditAlarmDialog(
            activity as SimpleActivity,
            alarm,
            onDismiss = { currentEditAlarmDialog = null },
        ) { saved ->
            setupAlarms(saved.id, editorFocusTicket)
            checkAlarmState(saved)
        }
    }

    override fun alarmToggled(expected: Alarm, isEnabled: Boolean) {
        val screenActivity = activity as? SimpleActivity ?: return
        val screen = view ?: return
        val owner = Any()
        val id = expected.id
        val toggleFocusTicket = focusGeneration
        toggleRequests[id] = owner
        fun claim(): Boolean {
            if (view !== screen || activity !== screenActivity || toggleRequests[id] !== owner) return false
            toggleRequests.remove(id)
            return true
        }
        dispatchAlarmToggle(
            enabling = isEnabled,
            requestPermission = { onResult -> screenActivity.handleFullScreenNotificationsPermission(onResult) },
            applyToggle = {
                if (!claim()) return@dispatchAlarmToggle
                val changed = runCatching {
                    synchronized(upcomingAlarmLock) {
                        val db = screenActivity.dbHelper
                        val current = db.getAlarmWithId(id)
                        val data = alarmToggleDraft(expected, current, isEnabled, getCurrentDayMinutes())
                            ?: return@synchronized null
                        if (!data.isEnabled && data.oneShot) {
                            if (current == null || !db.deleteAlarmIfUnchanged(current)) return@synchronized null
                        } else {
                            if (!db.updateAlarm(data)) return@synchronized null
                            if (!data.isEnabled) screenActivity.cancelAlarmClock(data)
                        }
                        data
                    }
                }.getOrNull()
                // The DB transaction already committed the precise row. For
                // ordinary state-only changes preserve every holder, focus and
                // scroll position. A deleted one-shot or change to its day/sort
                // structure still takes the existing authoritative reload.
                val adapter = binding.alarmsList.adapter as? AlarmsAdapter
                val retained = changed != null && (changed.isEnabled || !changed.oneShot) &&
                    adapter?.applyCommittedAlarmState(changed) == true
                if (retained) {
                    if (alarmLoadInFlight || alarmDirty) {
                        setupAlarms(id, toggleFocusTicket)
                    } else {
                        restoreAlarmFocus(binding, id, toggleFocusTicket) { true }
                    }
                    (activity as? MainActivity)?.refreshFooter()
                } else {
                    setupAlarms(id, toggleFocusTicket)
                }
                if (changed?.isEnabled == true) checkAlarmState(changed)
                if (changed == null) screenActivity.toast(org.fossify.commons.R.string.unknown_error_occurred)
                screenActivity.updateWidgets()
                (activity as? MainActivity)?.updateClockTabAlarm()
            },
            onDenied = { if (claim()) setupAlarms(id, toggleFocusTicket) },
        )
    }

    private fun checkAlarmState(alarm: Alarm) {
        val activity = activity as? MainActivity ?: return
        if (alarm.isEnabled) {
            activity.alarmController.scheduleNextOccurrence(alarm = alarm, showToasts = true)
        } else {
            activity.cancelAlarmClock(alarm)
        }
        activity.updateClockTabAlarm()
    }

    fun updateAlarmSound(alarmSound: AlarmSound) {
        currentEditAlarmDialog?.updateSelectedAlarmSound(alarmSound)
    }

    @Subscribe(threadMode = ThreadMode.MAIN)
    fun onMessageEvent(@Suppress("unused") event: AlarmEvent.Refresh) {
        alarmDirty = true
        if ((activity as? MainActivity)?.showingAlarm() == true) setupAlarms()
        else if (alarmLoadInFlight) {
            listRequests.begin()
            alarmLoadInFlight = false
        }
        (activity as? MainActivity)?.updateClockTabAlarm()
    }
}
