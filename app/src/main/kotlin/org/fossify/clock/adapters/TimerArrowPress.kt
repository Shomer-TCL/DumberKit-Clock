package org.fossify.clock.adapters

import org.fossify.clock.dpad.OkPressKey

/** Left/Right changes only the logical timer that owned the physical key down. */
internal class TimerArrowPress {
    private var owner: Pair<OkPressKey, Int>? = null

    fun cancel() { owner = null }

    fun down(key: OkPressKey, timerId: Int?, canceled: Boolean) {
        owner = if (timerId != null && !canceled) key to timerId else null
    }

    fun release(key: OkPressKey, timerId: Int?, canceled: Boolean): Boolean {
        val press = owner
        owner = null
        return !canceled && timerId != null && press == (key to timerId)
    }
}
