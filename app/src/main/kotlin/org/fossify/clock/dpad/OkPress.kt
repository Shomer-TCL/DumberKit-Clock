package org.fossify.clock.dpad

internal data class OkPressKey(val code: Int, val deviceId: Int, val downTime: Long)

/** One physical press owns its original view and row binding, never whatever is focused on release. */
internal class OkPress {
    private data class Owner(val key: OkPressKey, val row: Any, val binding: Any?, var held: Boolean = false)

    private var owner: Owner? = null

    val active: Boolean get() = owner != null

    fun begin(key: OkPressKey, row: Any, binding: Any?) {
        owner = Owner(key, row, binding)
    }

    fun repeat(key: OkPressKey, row: Any?, binding: Any?): Boolean {
        val current = matching(key, row, binding) ?: return false
        if (current.held) return false
        current.held = true
        return true
    }

    fun release(key: OkPressKey, row: Any?, binding: Any?, canceled: Boolean): Boolean {
        val current = matching(key, row, binding)
        cancel()
        return !canceled && current != null && !current.held
    }

    fun cancel() {
        owner = null
    }

    private fun matching(key: OkPressKey, row: Any?, binding: Any?): Owner? {
        val current = owner ?: return null
        if (current.key == key && current.row === row && current.binding === binding) return current
        cancel()
        return null
    }
}
