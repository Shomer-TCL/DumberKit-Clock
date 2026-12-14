package org.fossify.clock.fragments

import org.fossify.clock.helpers.dpadPopupMenu
import org.fossify.clock.helpers.focusItem
import org.fossify.clock.helpers.focusedAdapterPosition
import org.fossify.clock.helpers.applyDpadFocusHighlight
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
import org.fossify.clock.adapters.TimeZonesAdapter
import org.fossify.clock.databinding.FragmentClockBinding
import org.fossify.clock.dialogs.AddTimeZonesDialog
import org.fossify.clock.dialogs.EditTimeZoneDialog
import org.fossify.clock.extensions.colorCompoundDrawable
import org.fossify.clock.extensions.config
import org.fossify.clock.extensions.getAllTimeZonesModified
import org.fossify.clock.extensions.getClosestEnabledAlarmString
import org.fossify.clock.extensions.getFormattedDate
import org.fossify.clock.helpers.FORMAT_12H_WITH_SECONDS
import org.fossify.clock.helpers.FORMAT_24H_WITH_SECONDS
import org.fossify.clock.helpers.getPassedSeconds
import org.fossify.clock.models.MyTimeZone
import org.fossify.commons.extensions.beVisibleIf
import org.fossify.commons.extensions.getProperBackgroundColor
import org.fossify.commons.extensions.getProperTextColor
import org.fossify.commons.extensions.updateTextColors
import java.util.Calendar
import java.util.TimeZone
import java.util.Locale

class ClockFragment : Fragment(), DpadScreen {
    private val ONE_SECOND = 1000L

    private var passedSeconds = 0
    private var calendar = Calendar.getInstance()
    private val updateHandler = Handler(Looper.getMainLooper())
    private val alarmSummaryRequests = AlarmSummaryRequests()

    private lateinit var binding: FragmentClockBinding

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View {
        binding = FragmentClockBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onResume() {
        super.onResume()
        setupDateTime()

        val safeContext = context ?: return
        binding.clockDate.setTextColor(safeContext.getProperTextColor())
        binding.clockTimeZone.setTextColor(safeContext.getProperTextColor())
        updateOwnTimeZoneTitle()
    }

    private fun updateOwnTimeZoneTitle() {
        binding.clockTimeZone.text = ownTimeZoneTitle(TimeZone.getDefault(), System.currentTimeMillis())
    }

    override fun onPause() {
        super.onPause()
        updateHandler.removeCallbacksAndMessages(null)
    }

    private fun setupDateTime() {
        calendar = Calendar.getInstance()
        passedSeconds = getPassedSeconds()
        updateCurrentTime()
        updateDate()
        updateAlarm()
        setupViews()
    }

    private fun setupViews() {
        val safeContext = context ?: return
        binding.apply {
            safeContext.updateTextColors(clockFragment)
            // the scroll view would take the focus itself, only the time zones and the "+" row should
            clockFragment.isFocusable = false
            timeZonesAdd.dpadAddRowLabel.setText(R.string.dpad_add_time_zone)
            timeZonesAdd.dpadAddRowIcon.applyColorFilter(safeContext.getProperTextColor())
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
        val hours = (passedSeconds / 3600) % 24
        val minutes = (passedSeconds / 60) % 60
        val seconds = passedSeconds % 60
        if (seconds == 0) {
            if (hours == 0 && minutes == 0) {
                updateDate()
            }

            // The system may change zone or DST offset while this screen remains visible.
            updateOwnTimeZoneTitle()
            (binding.timeZonesList.adapter as? TimeZonesAdapter)?.updateTimes()
        }

        updateHandler.postDelayed({
            passedSeconds++
            updateCurrentTime()
        }, ONE_SECOND)
    }

    private fun updateDate() {
        calendar = Calendar.getInstance()
        val formattedDate = requireContext().getFormattedDate(calendar)
        (binding.timeZonesList.adapter as? TimeZonesAdapter)?.todayDateString = formattedDate
    }

    fun updateAlarm() {
        val safeContext = context ?: return
        val activeView = view ?: return
        val screen = binding
        if (activeView !== screen.root) return
        val request = alarmSummaryRequests.begin()
        safeContext.getClosestEnabledAlarmString { nextAlarm ->
            if (view !== screen.root || !alarmSummaryRequests.isCurrent(request)) {
                return@getClosestEnabledAlarmString
            }
            screen.apply {
                clockAlarm.beVisibleIf(nextAlarm.isNotEmpty())
                clockAlarm.text = nextAlarm
                clockAlarm.colorCompoundDrawable(safeContext.getProperTextColor())
            }
        }
    }

    private fun updateTimeZones() {
        val safeContext = activity as? SimpleActivity ?: return
        val selectedTimeZones = safeContext.config.selectedTimeZones
        binding.timeZonesList.beVisibleIf(selectedTimeZones.isNotEmpty())
        if (selectedTimeZones.isEmpty()) {
            (binding.timeZonesList.adapter as? TimeZonesAdapter)?.updateItems(arrayListOf())
            return
        }

        val selectedTimeZoneIDs = selectedTimeZones.map { it.toInt() }
        val timeZones = safeContext.getAllTimeZonesModified()
            .filter { selectedTimeZoneIDs.contains(it.id) } as ArrayList<MyTimeZone>
        val currAdapter = binding.timeZonesList.adapter
        if (currAdapter == null) {
            TimeZonesAdapter(safeContext, timeZones, binding.timeZonesList) {
                EditTimeZoneDialog(safeContext, it as MyTimeZone) {
                    updateTimeZones()
                }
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

    /** Delete for the focused time zone (OK renames it), then add. */
    override fun getDpadMenuItems(): List<Pair<Int, () -> Unit>> {
        val adapter = binding.timeZonesList.adapter as? TimeZonesAdapter
        val focusedZone = adapter?.timeZones?.getOrNull(binding.timeZonesList.focusedAdapterPosition())
        val items = ArrayList<Pair<Int, () -> Unit>>()
        if (adapter != null && focusedZone != null) {
            items += org.fossify.commons.R.string.delete to { deleteTimeZone(focusedZone) }
        }
        items += R.string.dpad_add_time_zone to ::addTimeZone
        return items
    }

    /** Holding OK on a time zone: rename it (like OK), delete it. */
    private fun showTimeZoneActions(itemView: View, timeZone: MyTimeZone) {
        val context = context ?: return
        context.dpadPopupMenu(itemView).apply {
            menu.add(0, 0, 0, org.fossify.commons.R.string.rename)
            menu.add(0, 1, 1, org.fossify.commons.R.string.delete)
            setOnMenuItemClickListener {
                if (it.itemId == 0) {
                    itemView.performClick()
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
        val adapter = binding.timeZonesList.adapter as? TimeZonesAdapter ?: return
        val position = adapter.timeZones.indexOf(timeZone)
        adapter.deleteTimeZone(timeZone)
        if (adapter.timeZones.isEmpty()) {
            binding.timeZonesAdd.root.requestFocus()
        } else {
            binding.timeZonesList.focusItem(position.coerceAtMost(adapter.timeZones.lastIndex))
        }
    }

    fun addTimeZone() {
        val safeContext = activity as? SimpleActivity ?: return
        val screen = binding
        val list = screen.timeZonesList
        val before = safeContext.config.selectedTimeZones.toSet()
        val previous = (list.adapter as? TimeZonesAdapter)?.timeZones
            ?.getOrNull(list.focusedAdapterPosition())?.id
        AddTimeZonesDialog(safeContext) {
            updateTimeZones()
            list.post {
                if (view !== screen.root || !screen.root.isShown) return@post
                val displayed = (list.adapter as? TimeZonesAdapter)?.timeZones.orEmpty()
                when (val target = TimeZoneSaveFocus.choose(before, previous, displayed.map { it.id })) {
                    TimeZoneSaveFocus.Target.AddRow -> screen.timeZonesAdd.root.requestFocusFromTouch()
                    TimeZoneSaveFocus.Target.Keep -> Unit
                    is TimeZoneSaveFocus.Target.Zone -> {
                        val row = displayed.indexOfFirst { it.id == target.id }
                        if (row >= 0) list.focusItem(row)
                    }
                }
            }
        }
    }
}

/** Current UTC offset (including DST) and the city of the phone's time zone. */
internal fun ownTimeZoneTitle(zone: TimeZone, atMillis: Long): String {
    val offsetMinutes = zone.getOffset(atMillis) / 60_000
    val sign = if (offsetMinutes < 0) "-" else "+"
    val absoluteMinutes = kotlin.math.abs(offsetMinutes)
    val city = zone.id.substringAfterLast('/').replace('_', ' ')
    return String.format(Locale.US, "GMT%s%02d:%02d %s", sign, absoluteMinutes / 60, absoluteMinutes % 60, city)
}
