package org.fossify.clock.fragments

import org.fossify.clock.helpers.dpadPopupMenu
import org.fossify.clock.helpers.focusItem
import org.fossify.clock.helpers.focusedAdapterPosition
import org.fossify.clock.helpers.applyDpadFocusHighlight
import org.fossify.clock.helpers.applyClockCard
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
import android.view.KeyEvent
import org.fossify.clock.adapters.TimeZonesAdapter
import org.fossify.clock.databinding.FragmentClockBinding
import org.fossify.clock.dialogs.AddTimeZonesDialog
import org.fossify.clock.dialogs.EditTimeZoneDialog
import org.fossify.clock.dialogs.TimeZoneFocusRequests
import org.fossify.clock.extensions.colorCompoundDrawable
import org.fossify.clock.extensions.config
import org.fossify.clock.extensions.getAllTimeZonesModified
import org.fossify.clock.extensions.getClosestEnabledAlarmString
import org.fossify.clock.helpers.FORMAT_12H_WITH_SECONDS
import org.fossify.clock.helpers.FORMAT_24H_WITH_SECONDS
import org.fossify.clock.helpers.WorldClockDisplaySnapshot
import org.fossify.clock.helpers.selectedTimeZoneIds
import org.fossify.clock.helpers.timeZoneOffsetLabel
import org.fossify.clock.models.MyTimeZone
import org.fossify.commons.extensions.beVisibleIf
import org.fossify.commons.extensions.getProperBackgroundColor
import org.fossify.commons.extensions.getProperPrimaryColor
import org.fossify.commons.extensions.getProperTextColor
import org.fossify.commons.extensions.updateTextColors
import java.util.TimeZone

class ClockFragment : Fragment(), DpadScreen {
    private val ONE_SECOND = 1000L

    private var displayedMinute: WorldClockDisplaySnapshot.MinuteKey? = null
    private val updateHandler = Handler(Looper.getMainLooper())
    private val alarmSummaryRequests = AlarmSummaryRequests()
    private val zoneFocus = TimeZoneFocusRequests()

    private lateinit var binding: FragmentClockBinding
    private var rememberedZoneId: Int? = null
    private var rememberedAddRow = false
    private var zonePresentation: List<Any>? = null

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View {
        zonePresentation = null
        binding = FragmentClockBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onResume() {
        super.onResume()
        setupDateTime()
        colorDate()
    }

    override fun onShomerLookChanged() {
        setupViews()
        colorDate()
        binding.clockAlarm.colorCompoundDrawable(requireContext().getProperTextColor())
    }

    private fun colorDate() {
        val safeContext = context ?: return
        binding.clockDate.setTextColor(safeContext.getProperTextColor())
        binding.clockTimeZone.setTextColor(safeContext.getProperTextColor())
    }

    override fun onPause() {
        zoneFocus.cancel()
        super.onPause()
        updateHandler.removeCallbacksAndMessages(null)
    }

    override fun onDestroyView() {
        zoneFocus.cancel()
        alarmSummaryRequests.begin()
        updateHandler.removeCallbacksAndMessages(null)
        super.onDestroyView()
    }

    override fun focusFirst(): Boolean {
        if (view == null || !binding.root.isShown || (activity as? MainActivity)?.showingClock() != true) return false
        val adapter = binding.timeZonesList.adapter as? TimeZonesAdapter
        val index = rememberedZoneId?.let { adapter?.getItemKeyPosition(it) }?.takeIf { it >= 0 } ?: 0
        if (rememberedAddRow || !binding.timeZonesList.focusItem(index) { view === binding.root && binding.root.isShown && (activity as? MainActivity)?.showingClock() == true }) {
            binding.timeZonesAdd.root.requestFocusFromTouch()
        }
        return true
    }

    override fun cancelDpadPress() = zoneFocus.cancel()

    override fun onDpadKey(event: KeyEvent): Boolean {
        if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) zoneFocus.cancel()
        return false
    }

    private fun setupDateTime() {
        displayedMinute = null
        updateAlarm()
        setupViews()
        updateCurrentTime()
    }

    private fun setupViews() {
        val safeContext = context ?: return
        binding.apply {
            safeContext.updateTextColors(clockFragment)
            clockHero.applyClockCard()
            // the scroll view would take the focus itself, only the time zones and the "+" row should
            clockFragment.isFocusable = false
            timeZonesAdd.dpadAddRowLabel.setText(R.string.dpad_add_time_zone)
            timeZonesAdd.dpadAddRowIcon.applyColorFilter(safeContext.getProperTextColor())
            timeZonesAdd.root.applyClockCard()
            timeZonesAdd.root.applyDpadFocusHighlight()
            timeZonesAdd.root.setOnClickListener { addTimeZone() }
            clockTime.setTextColor(safeContext.getProperTextColor())
            val clockFormat = if (safeContext.config.use24HourFormat) {
                FORMAT_24H_WITH_SECONDS
            } else {
                FORMAT_12H_WITH_SECONDS
            }

            clockTime.format24Hour = clockFormat
            clockTime.format12Hour = clockFormat
            updateTimeZones()
        }
    }

    private fun updateCurrentTime() {
        val zone = TimeZone.getDefault()
        val snapshot = WorldClockDisplaySnapshot(System.currentTimeMillis(), zone)
        if (snapshot.minuteKey != displayedMinute) {
            displayedMinute = snapshot.minuteKey
            binding.clockTimeZone.text = ownTimeZoneTitle(zone, snapshot.epochMs)
            (binding.timeZonesList.adapter as? TimeZonesAdapter)?.updateTimes(snapshot)
        }
        updateHandler.postDelayed({ updateCurrentTime() }, ONE_SECOND)
    }

    fun updateAlarm() {
        val safeContext = context ?: return
        val activeView = view ?: return
        val screen = binding
        if (activeView !== screen.root) return
        val request = alarmSummaryRequests.begin()
        safeContext.getClosestEnabledAlarmString { nextAlarm ->
            if (nextAlarm == null || view !== screen.root || !alarmSummaryRequests.isCurrent(request)) {
                return@getClosestEnabledAlarmString
            }
            screen.apply {
                clockAlarm.beVisibleIf(true)
                clockAlarm.text = if (nextAlarm.isEmpty()) getString(R.string.dpad_clock_no_upcoming_alarm) else getString(R.string.dpad_clock_next_alarm, nextAlarm)
                clockAlarm.colorCompoundDrawable(safeContext.getProperTextColor())
            }
        }
    }

    private fun updateTimeZones() {
        val safeContext = activity as? SimpleActivity ?: return
        val selected = selectedTimeZoneIds(safeContext.config.selectedTimeZones)
        val presentation = listOf(selected, safeContext.config.editedTimeZoneTitles.toSet(),
            java.util.Locale.getDefault().toLanguageTag(), safeContext.config.use24HourFormat,
            safeContext.getProperPrimaryColor(), safeContext.getProperBackgroundColor(), safeContext.getProperTextColor())
        if (presentation == zonePresentation) return
        zonePresentation = presentation
        // Most users have no added world clocks; avoid allocating/filtering the
        // entire timezone catalog every time they return to the Clock tab.
        val timeZones: ArrayList<MyTimeZone> = if (selected.isEmpty()) arrayListOf() else ArrayList(safeContext.getAllTimeZonesModified().filter { it.id in selected })
        binding.timeZonesList.beVisibleIf(timeZones.isNotEmpty())
        if (timeZones.isEmpty()) {
            (binding.timeZonesList.adapter as? TimeZonesAdapter)?.updateItems(arrayListOf())
            return
        }
        val currAdapter = binding.timeZonesList.adapter
        if (currAdapter == null) {
            TimeZonesAdapter(safeContext, timeZones, binding.timeZonesList) {
                renameZone((it as MyTimeZone).id)
            }.apply {
                onHoldOk = ::showTimeZoneActions
                this@ClockFragment.binding.timeZonesList.adapter = this
            }
        } else {
            (currAdapter as TimeZonesAdapter).apply {
                updatePrimaryColor()
                updateBackgroundColor(safeContext.getProperBackgroundColor())
                updateTextColor(safeContext.getProperTextColor())
                updateItems(timeZones)
            }
        }
    }

    private fun focusedZone() = if (view != null)
        (binding.timeZonesList.adapter as? TimeZonesAdapter)?.timeZones?.getOrNull(binding.timeZonesList.focusedAdapterPosition()) else null

    override fun rememberFocus() {
        if (view == null) return
        rememberedAddRow = binding.timeZonesAdd.root.isFocused
        rememberedZoneId = focusedZone()?.id
    }

    override fun primaryActionLabel(): Int = if (focusedZone() != null) org.fossify.commons.R.string.rename else R.string.dpad_clock_add

    override fun secondaryAction(): Pair<Int, () -> Unit>? = if (view != null) R.string.dpad_clock_add to ::addTimeZone else null

    override fun getDpadMenuItems(): List<Pair<Int, () -> Unit>> {
        if (view == null) return emptyList()
        val items = ArrayList<Pair<Int, () -> Unit>>()
        items += R.string.dpad_add_time_zone to ::addTimeZone
        focusedZone()?.let { zone ->
            items += org.fossify.commons.R.string.rename to { renameZone(zone.id) }
            items += org.fossify.commons.R.string.delete to { deleteTimeZone(zone) }
        }
        return items
    }

    /** Holding OK on a time zone: rename it (like OK), delete it. */
    private fun renameZone(id: Int) {
        val activity = activity as? SimpleActivity ?: return
        val screen = binding
        val adapter = screen.timeZonesList.adapter as? TimeZonesAdapter ?: return
        val selected = adapter.timeZones.firstOrNull { it.id == id } ?: return
        EditTimeZoneDialog(activity, selected) { if (view === screen.root) updateTimeZones() }
    }

    private fun showTimeZoneActions(itemView: View, timeZone: MyTimeZone) {
        val context = context ?: return
        context.dpadPopupMenu(itemView).apply {
            menu.add(0, 0, 0, org.fossify.commons.R.string.rename)
            menu.add(0, 1, 1, org.fossify.commons.R.string.delete)
            setOnMenuItemClickListener {
                if (it.itemId == 0) {
                    renameZone(timeZone.id)
                } else {
                    deleteTimeZone(timeZone)
                }
                true
            }
            show()
        }
    }

    /** Deletes the time zone, the focus goes to the next one (or the "+" row when none is left). */
    private fun deleteTimeZone(timeZone: MyTimeZone) {
        val screen = binding
        val adapter = screen.timeZonesList.adapter as? TimeZonesAdapter ?: return
        val removed = adapter.deleteTimeZone(timeZone.id) ?: return
        val next = adapter.timeZones.getOrNull(removed.coerceAtMost(adapter.timeZones.lastIndex))?.id
        requestZoneFocus(screen, next)
    }

    private fun requestZoneFocus(screen: FragmentClockBinding, id: Int?) {
        val ticket = zoneFocus.begin()
        val list = screen.timeZonesList
        fun owns(): Boolean = view === screen.root && zoneFocus.isCurrent(ticket) &&
            (activity as? MainActivity)?.showingClock() == true
        fun retry(remaining: Int) {
            if (!owns()) return
            if (!screen.root.hasWindowFocus()) {
                if (remaining > 0) screen.root.postDelayed({ retry(remaining - 1) }, 40L)
                return
            }
            if (id == null) screen.timeZonesAdd.root.requestFocusFromTouch()
            else {
                val adapter = list.adapter as? TimeZonesAdapter ?: return
                val row = adapter.getItemKeyPosition(id)
                if (row >= 0) list.focusItem(row) {
                    owns() && screen.root.hasWindowFocus() && list.adapter === adapter &&
                        adapter.getItemKeyPosition(id) == row
                }
            }
        }
        screen.root.post { retry(7) }
    }

    fun addTimeZone() {
        val safeContext = activity as? SimpleActivity ?: return
        val screen = binding
        val list = screen.timeZonesList
        val before = safeContext.config.selectedTimeZones.toSet()
        val previous = (list.adapter as? TimeZonesAdapter)?.timeZones
            ?.getOrNull(list.focusedAdapterPosition())?.id
        AddTimeZonesDialog(safeContext) {
            if (view !== screen.root) return@AddTimeZonesDialog
            updateTimeZones()
            val displayed = (list.adapter as? TimeZonesAdapter)?.timeZones.orEmpty()
            when (val target = TimeZoneSaveFocus.choose(before, previous, displayed.map { it.id })) {
                TimeZoneSaveFocus.Target.AddRow -> requestZoneFocus(screen, null)
                TimeZoneSaveFocus.Target.Keep -> Unit
                is TimeZoneSaveFocus.Target.Zone -> requestZoneFocus(screen, target.id)
            }
        }
    }
}

/** Current UTC offset (including DST) and the city of the phone's time zone. */
internal fun ownTimeZoneTitle(zone: TimeZone, atMillis: Long): String {
    val city = zone.id.substringAfterLast('/').replace('_', ' ')
    return "${timeZoneOffsetLabel(zone, atMillis)} $city"
}
