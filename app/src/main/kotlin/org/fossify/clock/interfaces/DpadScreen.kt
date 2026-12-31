package org.fossify.clock.interfaces

import android.view.KeyEvent
import org.fossify.clock.R

/** A home tab with direct OK and context softkey actions. */
interface DpadScreen {
    /** Actual action performed by OK on the current focused row, or the tab itself. */
    fun primaryActionLabel(): Int = R.string.dpad_clock_select

    /** One-step right softkey, including the user-visible label; null means unavailable. */
    fun secondaryAction(): Pair<Int, () -> Unit>? = null

    /** Preserve row identity when moving to a neighboring tab. */
    fun rememberFocus() = Unit

    /** Items of the Menu key popup, as (title string id, action). */
    fun getDpadMenuItems(): List<Pair<Int, () -> Unit>> = emptyList()

    /**
     * Focuses the screen's retained or first item when its tab is opened, right away (or once its items are loaded,
     * nothing else gets the focus meanwhile). False lets the screen take the focus itself.
     */
    fun focusFirst(): Boolean = false

    /** Cancel incomplete presses before a screen, window or different-key transition. */
    fun cancelDpadPress() = Unit

    /** Keys the screen handles itself before the focused view gets them; true if consumed. */
    fun onDpadKey(event: KeyEvent): Boolean = false

    /** The phone went from light to dark or back while the screen is open: only its colors change. */
    fun onShomerLookChanged() = Unit
}
