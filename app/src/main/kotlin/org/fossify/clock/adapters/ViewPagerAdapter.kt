package org.fossify.clock.adapters

import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.fragment.app.FragmentManager
import androidx.fragment.app.FragmentStatePagerAdapter
import org.fossify.clock.fragments.AlarmFragment
import org.fossify.clock.fragments.ClockFragment
import org.fossify.clock.fragments.StopwatchFragment
import org.fossify.clock.fragments.TimerFragment
import org.fossify.clock.helpers.*
import org.fossify.clock.interfaces.DpadScreen
import org.fossify.commons.models.AlarmSound

class ViewPagerAdapter(fm: FragmentManager) : FragmentStatePagerAdapter(fm, FragmentStatePagerAdapter.BEHAVIOR_RESUME_ONLY_CURRENT_FRAGMENT) {
    private val fragments = HashMap<Int, Fragment>()
    private var queuedTimerId: Int? = null

    override fun getItem(position: Int): Fragment {
        return getFragment(position)
    }

    override fun instantiateItem(container: ViewGroup, position: Int): Any {
        val fragment = super.instantiateItem(container, position)
        if (fragment is Fragment) {
            fragments[position] = fragment
            if (fragment is TimerFragment) {
                queuedTimerId?.let(fragment::updatePosition)
                queuedTimerId = null
            }
        }
        return fragment
    }

    override fun destroyItem(container: ViewGroup, position: Int, item: Any) {
        fragments.remove(position)
        super.destroyItem(container, position, item)
    }

    override fun getCount() = TABS_COUNT

    fun getScreen(position: Int) = fragments[position] as? DpadScreen

    fun onShomerLookChanged() {
        fragments.values.filter { it.view != null }.forEach { (it as? DpadScreen)?.onShomerLookChanged() }
    }

    private fun getFragment(position: Int): Fragment = when (position) {
        TAB_CLOCK_INDEX -> ClockFragment()
        TAB_ALARM_INDEX -> AlarmFragment()
        TAB_STOPWATCH_INDEX -> StopwatchFragment()
        TAB_TIMER_INDEX -> TimerFragment()
        else -> throw RuntimeException("Trying to fetch unknown fragment id $position")
    }

    fun updateClockTabAlarm() {
        (fragments[TAB_CLOCK_INDEX] as? ClockFragment)?.updateAlarm()
    }

    fun updateAlarmTabAlarmSound(alarmSound: AlarmSound) {
        (fragments[TAB_ALARM_INDEX] as? AlarmFragment)?.updateAlarmSound(alarmSound)
    }

    fun updateTimerTabAlarmSound(alarmSound: AlarmSound) {
        (fragments[TAB_TIMER_INDEX] as? TimerFragment)?.updateAlarmSound(alarmSound)
    }

    fun updateTimerPosition(timerId: Int) {
        val screen = fragments[TAB_TIMER_INDEX] as? TimerFragment
        if (screen == null) queuedTimerId = timerId.takeIf { it > 0 }
        else screen.updatePosition(timerId)
    }

    fun startStopWatch() {
        (fragments[TAB_STOPWATCH_INDEX] as? StopwatchFragment)?.startStopWatch()
    }
}
