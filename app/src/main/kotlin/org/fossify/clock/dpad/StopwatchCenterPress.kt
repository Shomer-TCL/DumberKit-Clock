package org.fossify.clock.dpad

/** Commit a held or tapped Stopwatch OK exactly once, only on its matching release. */
internal class StopwatchCenterPress {
    private val press = OkPress()

    fun down(key: OkPressKey, screen: Any?, commandState: Any, canceled: Boolean) {
        if (screen == null || canceled) press.cancel() else press.begin(key, screen, commandState)
    }

    fun release(key: OkPressKey, screen: Any?, commandState: Any, canceled: Boolean): Boolean =
        press.release(key, screen, commandState, canceled)

    fun cancel() = press.cancel()
}
