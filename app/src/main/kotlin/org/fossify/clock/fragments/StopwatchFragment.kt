package org.fossify.clock.fragments

import android.view.KeyEvent
import org.fossify.clock.interfaces.DpadScreen
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Matrix
import android.os.Bundle
import android.os.SystemClock
import org.fossify.clock.helpers.applyClockCard
import org.fossify.clock.helpers.shouldProjectLapRows
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.fossify.clock.R
import org.fossify.clock.activities.MainActivity
import org.fossify.clock.activities.SimpleActivity
import org.fossify.clock.adapters.StopwatchAdapter
import org.fossify.clock.databinding.FragmentStopwatchBinding
import org.fossify.clock.dpad.OkPressKey
import org.fossify.clock.dpad.StopwatchCenterPress
import org.fossify.clock.extensions.config
import org.fossify.clock.extensions.formatStopwatchTime
import org.fossify.clock.helpers.SORT_BY_LAP
import org.fossify.clock.helpers.SORT_BY_LAP_TIME
import org.fossify.clock.helpers.SORT_BY_TOTAL_TIME
import org.fossify.clock.helpers.STOPWATCH_LIVE_LAP_ID
import org.fossify.clock.helpers.Stopwatch
import org.fossify.clock.models.Lap
import org.fossify.commons.dialogs.PermissionRequiredDialog
import org.fossify.clock.helpers.showClockSummaryDialog
import org.fossify.clock.helpers.completedLapSummary
import org.fossify.commons.extensions.applyColorFilter
import org.fossify.commons.extensions.beGone
import org.fossify.commons.extensions.beInvisibleIf
import org.fossify.commons.extensions.beVisibleIf
import org.fossify.commons.extensions.flipBit
import org.fossify.commons.extensions.getColoredBitmap
import org.fossify.commons.extensions.getColoredDrawableWithColor
import org.fossify.commons.extensions.getProperBackgroundColor
import org.fossify.commons.extensions.getProperPrimaryColor
import org.fossify.commons.extensions.getProperTextColor
import org.fossify.commons.extensions.openNotificationSettings
import org.fossify.commons.extensions.updateTextColors
import org.fossify.commons.helpers.SORT_DESCENDING

class StopwatchFragment : Fragment(), DpadScreen {

    private var stopwatchAdapter: StopwatchAdapter? = null
    private lateinit var binding: FragmentStopwatchBinding

    private val centerPress = StopwatchCenterPress()
    private val startRequests = AlarmSummaryRequests()
    private val lapRequests = AlarmSummaryRequests()
    private var lapSorting = 0
    private var pendingStart: Long? = null
    private var lastLapProjectionMs = 0L

    private var latestLapTime: Long = 0L
    private var latestTotalTime: Long = 0L

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View {
        val sorting = requireContext().config.stopwatchLapsSort
        lapSorting = sorting
        binding = FragmentStopwatchBinding.inflate(inflater, container, false).apply {
            stopwatchTime.setOnClickListener {
                togglePlayPause()
            }

            stopwatchPlayPause.setOnClickListener {
                togglePlayPause()
            }

            stopwatchReset.setOnClickListener {
                resetStopwatch()
            }

            stopwatchSortingIndicator1.setOnClickListener {
                changeSorting(SORT_BY_LAP)
            }

            stopwatchSortingIndicator2.setOnClickListener {
                changeSorting(SORT_BY_LAP_TIME)
            }

            stopwatchSortingIndicator3.setOnClickListener {
                changeSorting(SORT_BY_TOTAL_TIME)
            }

            stopwatchLap.setOnClickListener {
                addLap()
            }

            // keys only (see onDpadKey): nothing here takes the focus
            listOf(stopwatchTime, stopwatchPlayPause, stopwatchReset, stopwatchLap).forEach { it.isFocusable = false }

            stopwatchAdapter = StopwatchAdapter(
                activity = activity as SimpleActivity,
                recyclerView = stopwatchList
            ) {
                if (it is Int) {
                    changeSorting(it)
                }
            }
            stopwatchList.adapter = stopwatchAdapter
        }

        updateSortingIndicators(sorting)
        return binding.root
    }

    override fun onResume() {
        super.onResume()
        setupViews()
        Stopwatch.addUpdateListener(updateListener)
        updateLaps()
        if (Stopwatch.laps.isNotEmpty()) {
            updateSorting(lapSorting)
            setShowLaps(true)
        } else {
            setShowLaps(false)
        }

        if (requireContext().config.toggleStopwatch) {
            requireContext().config.toggleStopwatch = false
            startStopWatch()
        }
    }

    override fun onShomerLookChanged() {
        setupViews()
        updateIcons(Stopwatch.state)
        updateSortingIndicators(lapSorting)
    }

    override fun onPause() {
        cancelDpadPress()
        lapRequests.begin()
        super.onPause()
        Stopwatch.removeUpdateListener(updateListener)
    }

    override fun onDestroyView() {
        startRequests.begin()
        pendingStart = null
        lapRequests.begin()
        stopwatchAdapter = null
        super.onDestroyView()
    }

    private fun setupViews() {
        val properPrimaryColor = requireContext().getProperPrimaryColor()
        val properTextColor = requireContext().getProperTextColor()
        binding.apply {
            requireContext().updateTextColors(stopwatchFragment)
            stopwatchTime.setTextColor(properTextColor)
            stopwatchTime.applyClockCard()
            stopwatchPlayPause.background = resources.getColoredDrawableWithColor(
                drawableId = R.drawable.circle_background_filled,
                color = properPrimaryColor
            )
            stopwatchReset.applyColorFilter(properTextColor)
            stopwatchLeftHint.applyColorFilter(properTextColor)
            stopwatchRightHint.applyColorFilter(properTextColor)
            stopwatchLap.applyColorFilter(properTextColor)
        }

        stopwatchAdapter?.apply {
            updatePrimaryColor()
            updateBackgroundColor(requireContext().getProperBackgroundColor())
            updateTextColor(properTextColor)
        }
    }

    private fun updateIcons(state: Stopwatch.State) {
        val drawableId =
            if (state == Stopwatch.State.RUNNING) {
                org.fossify.commons.R.drawable.ic_pause_vector
            } else {
                org.fossify.commons.R.drawable.ic_play_vector
            }

        val iconColor =
            if (requireContext().getProperPrimaryColor() == Color.WHITE) {
                Color.BLACK
            } else {
                Color.WHITE
            }

        binding.stopwatchPlayPause.setImageDrawable(
            resources.getColoredDrawableWithColor(
                drawableId = drawableId,
                color = iconColor
            )
        )
    }

    override fun cancelDpadPress() = centerPress.cancel()

    /** Commit mutating shortcuts only on their matching release, never a canceled or held repeat. */
    override fun onDpadKey(event: KeyEvent): Boolean {
        val state = Stopwatch.state
        val action: (() -> Unit)? = when (event.keyCode) {
            KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_NUMPAD_ENTER -> ::togglePlayPause
            KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_DPAD_DOWN -> {
                if (event.action == KeyEvent.ACTION_DOWN && !event.isCanceled) {
                    val step = resources.getDimensionPixelSize(R.dimen.dpad_laps_scroll_step)
                    binding.stopwatchList.smoothScrollBy(0, if (event.keyCode == KeyEvent.KEYCODE_DPAD_UP) -step else step)
                }
                return true
            }
            else -> return false
        }
        val root = view?.takeIf { it.isShown && it.hasWindowFocus() }
        val key = OkPressKey(event.keyCode, event.deviceId, event.downTime)
        when {
            event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0 ->
                centerPress.down(key, root.takeIf { action != null }, state, event.isCanceled)
            event.action == KeyEvent.ACTION_UP &&
                centerPress.release(key, root, state, event.isCanceled) -> action?.invoke()
        }
        return true
    }

    override fun primaryActionLabel(): Int = when (Stopwatch.state) {
        Stopwatch.State.RUNNING -> R.string.dpad_pause
        Stopwatch.State.PAUSED -> R.string.dpad_clock_resume
        else -> R.string.dpad_start
    }

    override fun secondaryAction(): Pair<Int, () -> Unit>? = when (Stopwatch.state) {
        Stopwatch.State.RUNNING -> R.string.lap to { if (Stopwatch.state == Stopwatch.State.RUNNING) addLap() }
        Stopwatch.State.PAUSED -> R.string.dpad_reset to { if (Stopwatch.state == Stopwatch.State.PAUSED) resetStopwatch() }
        else -> null
    }

    override fun getDpadMenuItems(): List<Pair<Int, () -> Unit>> {
        val items = ArrayList<Pair<Int, () -> Unit>>()
        val running = Stopwatch.state == Stopwatch.State.RUNNING
        items += (if (running) R.string.dpad_pause else R.string.dpad_start) to ::togglePlayPause
        if (running) {
            items += R.string.lap to ::addLap
        }
        if (Stopwatch.state == Stopwatch.State.PAUSED) {
            items += R.string.dpad_reset to ::resetStopwatch
        }
        if (Stopwatch.laps.isNotEmpty()) {
            items += R.string.dpad_clock_lap_summary to ::showLapSummary
            items += R.string.dpad_sort_by_lap to { changeSorting(SORT_BY_LAP) }
            items += R.string.dpad_sort_by_lap_time to { changeSorting(SORT_BY_LAP_TIME) }
            items += R.string.dpad_sort_by_total_time to { changeSorting(SORT_BY_TOTAL_TIME) }
        }
        return items
    }

    private fun showLapSummary() {
        val owner = activity as? MainActivity ?: return
        val summary = completedLapSummary(Stopwatch.laps.map { it.lapTime }) ?: return
        val message = getString(
            R.string.dpad_clock_lap_summary_body,
            summary.count,
            summary.best.formatStopwatchTime(true),
            summary.average.formatStopwatchTime(true)
        )
        owner.showClockSummaryDialog(getString(R.string.dpad_clock_lap_summary), message)
    }

    private fun addLap() {
        setShowLaps(true)
        Stopwatch.lap()
        updateLaps()
        scrollToTop()
    }

    private fun togglePlayPause() {
        val owner = activity as? MainActivity ?: return
        val screen = view ?: return
        if (!owner.showingStopwatch()) return
        val startedFrom = Stopwatch.state
        if (startedFrom == Stopwatch.State.RUNNING) {
            // Pausing is always available, including after notification access is revoked.
            startRequests.begin()
            pendingStart = null
            Stopwatch.toggle()
            return
        }
        if (pendingStart != null) return
        val request = startRequests.begin()
        pendingStart = request
        owner.handleNotificationPermission { granted ->
            if (pendingStart == request) pendingStart = null
            if (!startRequests.isCurrent(request) || activity !== owner || view !== screen ||
                !owner.showingStopwatch() || Stopwatch.state != startedFrom
            ) return@handleNotificationPermission
            if (granted) Stopwatch.toggle()
            else PermissionRequiredDialog(
                owner,
                org.fossify.commons.R.string.allow_notifications_reminders,
                { owner.openNotificationSettings() },
            )
        }
    }

    private fun resetStopwatch() {
        startRequests.begin()
        pendingStart = null
        Stopwatch.reset()
        latestLapTime = 0L
        latestTotalTime = 0L

        updateLaps()
        binding.apply {
            stopwatchReset.beGone()
            stopwatchLap.beGone()
            stopwatchLeftHint.beGone()
            stopwatchRightHint.beGone()
            stopwatchTime.text = 0L.formatStopwatchTime(false)
            setShowLaps(false)
        }
    }

    private fun changeSorting(clickedValue: Int) {
        val sorting = if (lapSorting and clickedValue != 0) {
            lapSorting.flipBit(SORT_DESCENDING)
        } else {
            clickedValue or SORT_DESCENDING
        }
        updateSorting(sorting)
        scrollToTop()
    }

    private fun updateSorting(sorting: Int) {
        updateSortingIndicators(sorting)
        lapSorting = sorting
        requireContext().config.stopwatchLapsSort = sorting
        updateLaps()
    }

    private fun updateSortingIndicators(sorting: Int) {
        var bitmap = requireContext().resources.getColoredBitmap(
            resourceId = R.drawable.ic_sorting_triangle_vector,
            newColor = requireContext().getProperPrimaryColor()
        )
        binding.apply {
            stopwatchSortingIndicator1.beInvisibleIf(sorting and SORT_BY_LAP == 0)
            stopwatchSortingIndicator2.beInvisibleIf(sorting and SORT_BY_LAP_TIME == 0)
            stopwatchSortingIndicator3.beInvisibleIf(sorting and SORT_BY_TOTAL_TIME == 0)

            val activeIndicator = when {
                sorting and SORT_BY_LAP != 0 -> stopwatchSortingIndicator1
                sorting and SORT_BY_LAP_TIME != 0 -> stopwatchSortingIndicator2
                else -> stopwatchSortingIndicator3
            }

            if (sorting and SORT_DESCENDING == 0) {
                val matrix = Matrix()
                matrix.postScale(1f, -1f)
                bitmap =
                    Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
            }
            activeIndicator.setImageBitmap(bitmap)
        }
    }

    fun startStopWatch() {
        if (Stopwatch.state == Stopwatch.State.STOPPED) {
            togglePlayPause()
        }
    }

    private fun updateLaps() {
        val adapter = stopwatchAdapter ?: return
        val screen = view ?: return
        val saved = Stopwatch.laps.toList()
        val live = if (Stopwatch.state == Stopwatch.State.STOPPED) null else Lap(
            id = STOPWATCH_LIVE_LAP_ID,
            lapTime = latestLapTime,
            totalTime = latestTotalTime,
        )
        val sorting = lapSorting
        val ticket = lapRequests.begin()
        lastLapProjectionMs = SystemClock.elapsedRealtime()
        viewLifecycleOwner.lifecycleScope.launch {
            val rows = withContext(Dispatchers.Default) { stopwatchLapRows(saved, live, sorting) }
            if (view === screen && stopwatchAdapter === adapter && lapRequests.isCurrent(ticket)) {
                adapter.submitList(rows.toMutableList())
            }
        }
    }

    private fun scrollToTop() {
        binding.stopwatchList.post {
            binding.stopwatchList.scrollToPosition(0)
        }
    }

    private fun setShowLaps(showLaps: Boolean) {
        binding.stopwatchSortingIndicatorsHolder.beVisibleIf(showLaps)
        binding.stopwatchList.beVisibleIf(showLaps)
    }

    private val updateListener = object : Stopwatch.UpdateListener {
        override fun onUpdate(totalTime: Long, lapTime: Long, useLongerMSFormat: Boolean) {
            val text = totalTime.formatStopwatchTime(useLongerMSFormat)
            if (binding.stopwatchTime.text.toString() != text) binding.stopwatchTime.text = text
            latestLapTime = lapTime
            latestTotalTime = totalTime
            // Keep the headline at engine cadence, but do not launch/sort/diff
            // a hidden or empty lap list ten times per second. An explicit
            // lap/sort/reset or pause still refreshes immediately.
            if (shouldProjectLapRows(Stopwatch.laps.size, Stopwatch.state == Stopwatch.State.RUNNING,
                    SystemClock.elapsedRealtime() - lastLapProjectionMs)) updateLaps()
        }

        override fun onStateChanged(state: Stopwatch.State) {
            updateIcons(state)
            binding.stopwatchLap.beVisibleIf(state == Stopwatch.State.RUNNING)
            binding.stopwatchReset.beVisibleIf(state != Stopwatch.State.STOPPED)
            // Horizontal arrows always change tabs now. The actual lap/reset
            // shortcut is labeled in the contextual right softkey.
            binding.stopwatchLeftHint.beGone()
            binding.stopwatchRightHint.beGone()
            (activity as? MainActivity)?.refreshFooter()
        }
    }
}
