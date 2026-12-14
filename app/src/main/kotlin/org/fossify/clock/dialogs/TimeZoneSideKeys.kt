package org.fossify.clock.dialogs

/** The side actions are at the layout's END, which mirrors in RTL. */
internal object TimeZoneSideKeys {
    enum class Action { GO_TO_SAVE, RETURN_TO_ROW, CONSUME, PASS }

    fun action(left: Boolean, rtl: Boolean, onList: Boolean, onActions: Boolean): Action {
        val towardActions = left == rtl
        return when {
            towardActions && onList -> Action.GO_TO_SAVE
            towardActions && onActions -> Action.CONSUME
            onActions -> Action.RETURN_TO_ROW
            else -> Action.PASS
        }
    }
}
