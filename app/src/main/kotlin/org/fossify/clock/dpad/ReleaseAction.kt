package org.fossify.clock.dpad

/** A softkey/alert action belongs to its matching physical press and current screen/window. */
internal class ReleaseAction {
    private val press = OkPress()

    fun down(key: OkPressKey, owner: Any?, focused: Boolean, canceled: Boolean, repeated: Boolean) {
        if (!focused || canceled) {
            press.cancel()
            return
        }
        if (repeated) return
        press.cancel()
        if (owner != null) press.begin(key, owner, null)
    }

    fun up(key: OkPressKey, owner: Any?, focused: Boolean, canceled: Boolean): Boolean =
        press.release(key, owner, null, canceled || !focused)

    fun cancel() = press.cancel()
}
