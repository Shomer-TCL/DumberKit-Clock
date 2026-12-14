package org.fossify.clock.views

/** Sound picker list and its OK/Cancel icons are physically mirrored by their horizontal layout. */
internal object SoundSideActionKeys {
    enum class Action { PASS, GO_TO_SAVE, RETURN_TO_ROW }

    fun action(left: Boolean, rtl: Boolean, onList: Boolean): Action {
        val towardActions = left == rtl
        return when {
            onList && towardActions -> Action.GO_TO_SAVE
            !onList && !towardActions -> Action.RETURN_TO_ROW
            else -> Action.PASS
        }
    }
}
