package org.fossify.clock.dpad

import android.graphics.Rect
import android.view.FocusFinder
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.ScrollView
import androidx.core.widget.NestedScrollView
import org.fossify.clock.R
import kotlin.math.roundToInt

/*
 * Shared key handling for the TCL Flip 2 (keys only, no touch, no Menu key: the left soft key stands in for it).
 * Number keys are left out on purpose; the home list keeps its own 1-5.
 */

/** Centre, Enter and keypad Enter all count as the OK key. */
fun isOk(keyCode: Int) = keyCode == KeyEvent.KEYCODE_DPAD_CENTER || keyCode == KeyEvent.KEYCODE_ENTER ||
    keyCode == KeyEvent.KEYCODE_NUMPAD_ENTER

/**
 * OK on the focused row: a short press clicks on release; holding it runs the row's long-click once (on the first key
 * repeat) and the release after that does nothing. Text fields and rows that can't be clicked keep the platform's
 * handling. A release without a press seen here (the press closed a popup, say) never clicks.
 */
class OkHold {
    private val press = OkPress()

    fun cancel() = press.cancel()

    fun interruptForOtherKey(event: KeyEvent) {
        if (event.action == KeyEvent.ACTION_DOWN && !isOk(event.keyCode)) cancel()
    }

    fun handle(event: KeyEvent, focused: View?): Boolean {
        if (!isOk(event.keyCode)) return false

        val target = focused?.takeIf { it !is EditText && it.isAttachedToWindow && it.isEnabled &&
            (it.isClickable || it.isLongClickable) }
        val binding = target?.getTag(R.id.dpad_press_binding)
        val key = OkPressKey(event.keyCode, event.deviceId, event.downTime)
        val wasOwned = press.active

        return when (event.action) {
            KeyEvent.ACTION_DOWN -> {
                if (event.repeatCount == 0) {
                    press.cancel()
                    if (target != null && !event.isCanceled) press.begin(key, target, binding)
                } else if (event.isCanceled) {
                    press.cancel()
                } else if (press.repeat(key, target, binding)) {
                    target?.performLongClick()
                }
                wasOwned || target != null
            }

            KeyEvent.ACTION_UP -> {
                if (press.release(key, target, binding, event.isCanceled)) target?.performClick()
                wasOwned || target != null
            }

            else -> false
        }
    }
}

private const val PAGE_STEP_DP = 60

/** The scrolling page (ScrollView or NestedScrollView) this view is, or sits in; null if none. */
fun View.enclosingPage(): ViewGroup? {
    var view: Any? = this
    while (view is View) {
        if (view is NestedScrollView || view is ScrollView) {
            return view as ViewGroup
        }
        view = view.parent
    }
    return null
}

/**
 * Up/Down on a scrolling page of rows or text. The next focusable view that way takes the focus when it is on screen or
 * within one step of it; otherwise the page scrolls one fixed step (the scroll views stop at top and bottom). If the
 * focused row has scrolled out of sight, the focus moves to something on screen, so OK never acts on a hidden row.
 * Returns false for other keys, when the focus is not on this page and when nothing moved.
 */
fun ViewGroup.pageStep(event: KeyEvent): Boolean {
    val up = event.keyCode == KeyEvent.KEYCODE_DPAD_UP
    if (event.action != KeyEvent.ACTION_DOWN || (!up && event.keyCode != KeyEvent.KEYCODE_DPAD_DOWN) || !hasFocus()) {
        return false
    }

    val step = (PAGE_STEP_DP * resources.displayMetrics.density).roundToInt()
    val direction = if (up) View.FOCUS_UP else View.FOCUS_DOWN
    val focused = findFocus()?.takeIf { it !== this }
    val next = FocusFinder.getInstance().findNextFocus(this, focused, direction)?.takeIf { it !== this }
    return pageStepOutcome(
        requestNearbyFocus = { next != null && gapTo(next, up) <= step && next.requestFocus(direction) },
        scrollOneStep = {
            val before = scrollY
            scrollBy(0, if (up) -step else step)
            scrollY != before
        },
        recoverFocus = {
            if (focused != null && (gapTo(focused, true) >= 0 || gapTo(focused, false) >= 0)) {
                // a focusable page takes the focus itself; a page that isn't hands it to a row on screen
                if (!requestFocus(direction)) {
                    FocusFinder.getInstance().findNextFocus(this, null, if (up) View.FOCUS_DOWN else View.FOCUS_UP)
                        ?.takeIf { gapTo(it, true) < 0 && gapTo(it, false) < 0 }
                        ?.requestFocus()
                }
            }
        }
    )
}

/** How far [view] lies outside the visible part of this page, above it ([above]) or below it; <= 0 when it reaches in. */
private fun ViewGroup.gapTo(view: View, above: Boolean): Int {
    val rect = Rect()
    view.getDrawingRect(rect)
    offsetDescendantRectToMyCoords(view, rect)
    val visibleTop = scrollY + paddingTop
    val visibleBottom = scrollY + height - paddingBottom
    return if (above) visibleTop - rect.bottom else rect.top - visibleBottom
}
