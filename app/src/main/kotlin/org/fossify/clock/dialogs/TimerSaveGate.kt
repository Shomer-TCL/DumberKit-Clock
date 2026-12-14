package org.fossify.clock.dialogs

/** Main-thread gate for one editor: once successful, it is never reopened. */
internal class TimerSaveGate {
    private var saving = false

    fun tryStart(): Boolean {
        if (saving) return false
        saving = true
        return true
    }

    fun allowRetry() {
        saving = false
    }
}
