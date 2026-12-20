package org.fossify.clock.fragments

internal fun mayMoveInitialTimerFocus(
    sameScreen: Boolean,
    visibleFocusedWindow: Boolean,
    addRowStillFocused: Boolean,
): Boolean = sameScreen && visibleFocusedWindow && addRowStillFocused
