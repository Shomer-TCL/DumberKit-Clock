package org.fossify.clock.helpers

import org.fossify.clock.theme.ShomerFocus
import org.fossify.clock.theme.ShomerRing
import org.fossify.clock.theme.shomerLook
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.view.ContextThemeWrapper
import androidx.appcompat.widget.PopupMenu
import androidx.core.widget.NestedScrollView
import org.fossify.commons.activities.BaseSimpleActivity
import org.fossify.commons.extensions.getColoredMaterialStatusBarColor
import org.fossify.commons.extensions.getContrastColor
import org.fossify.commons.views.MyAppBarLayout
import org.fossify.commons.extensions.getProperBackgroundColor
import android.graphics.drawable.Drawable
import android.view.KeyEvent
import android.view.View
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import org.fossify.clock.R

/**
 * Helpers for keypad / D-pad phones (Qin F21, Dumber Mini, Doov R77 Pro…).
 */

/** Ring of the focused item; its fill and lettering come from theme/ShomerTheme.kt. */
fun Context.dpadFocusForeground(): Drawable = ShomerRing(this)

fun Context.dpadSaveGreen() = ContextCompat.getColor(this, if (isDpadDarkTheme()) R.color.dpad_save_green else R.color.dpad_save_green_on_light)

fun Context.dpadCancelRed() = ContextCompat.getColor(this, if (isDpadDarkTheme()) R.color.dpad_cancel_red else R.color.dpad_cancel_red_on_light)

/** What is switched off is dimmed; on the light page less, or it couldn't be read. */
fun Context.dpadOffAlpha() = if (shomerLook().light) 0.75f else 0.45f

private data class ClockPressBinding(val id: Int?)

/** Preserve press ownership through harmless rebinds of the same logical row. */
internal fun View.bindClockPressIdentity(id: Int?) {
    val old = getTag(R.id.dpad_press_binding) as? ClockPressBinding
    if (old == null || old.id != id) setTag(R.id.dpad_press_binding, ClockPressBinding(id))
}

fun View.applyDpadFocusHighlight() {
    foreground = context.dpadFocusForeground()
    setTag(R.id.dpad_focus_prepared, true)
}

/**
 * Round frame for round items (week days, color circles) when focused: an outer ring in the text color and an inner
 * one in the background color, so it stands out on filled and empty circles alike.
 */
fun View.applyDpadRoundFocusHighlight() {
    foreground = RoundFocusRing(context)
    ShomerFocus.keepOwn(this)
    setTag(R.id.dpad_focus_prepared, true)
}

private class RoundFocusRing(private val context: Context) : ShomerRing(context, true) {
    private val density = context.resources.displayMetrics.density
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }

    override fun draw(canvas: Canvas) {
        if (android.R.attr.state_focused !in state) return
        val look = context.shomerLook()
        val outer = 3 * density
        val inner = 2 * density
        ring(canvas, look.text, outer, outer / 2)
        ring(canvas, look.page, inner, outer + inner / 2)
    }

    private fun ring(canvas: Canvas, color: Int, width: Float, inset: Float) {
        paint.color = color
        paint.strokeWidth = width
        val box = RectF(bounds)
        box.inset(inset, inset)
        canvas.drawOval(box, paint)
    }
}

fun RecyclerView.focusedAdapterPosition(): Int {
    val focused = findFocus() ?: return RecyclerView.NO_POSITION
    val item = findContainingItemView(focused) ?: return RecyclerView.NO_POSITION
    return getChildAdapterPosition(item)
}

/**
 * Focuses [position] (or the first visible item), scrolling to it and waiting for it to be laid out if needed.
 * Returns false if the list is empty.
 */
fun RecyclerView.focusItem(position: Int = RecyclerView.NO_POSITION, canFocus: () -> Boolean = { true }): Boolean {
    if (!canFocus()) return false
    val count = adapter?.itemCount ?: 0
    if (count == 0 || visibility != View.VISIBLE) {
        return false
    }

    val target = if (position in 0 until count) {
        position
    } else {
        (layoutManager as? LinearLayoutManager)?.findFirstVisibleItemPosition()?.takeIf { it >= 0 } ?: 0
    }

    if (findViewHolderForAdapterPosition(target) == null) {
        scrollToPosition(target)
    }

    fun tryFocus(attemptsLeft: Int) {
        if (!canFocus()) return
        val holder = findViewHolderForAdapterPosition(target)
        when {
            // requestFocusFromTouch also leaves touch mode, list items can't take focus in it
            holder != null -> holder.itemView.requestFocusFromTouch()
            attemptsLeft > 0 -> postDelayed({ tryFocus(attemptsLeft - 1) }, FOCUS_RETRY_DELAY_MS)
        }
    }

    tryFocus(FOCUS_RETRY_ATTEMPTS)
    return true
}

private const val FOCUS_RETRY_ATTEMPTS = 20
private const val FOCUS_RETRY_DELAY_MS = 50L

/** Light or dark theme for popups/dialogs, following the app's background color (or Material You). */
fun Context.isDpadDarkTheme(): Boolean = getProperBackgroundColor().getContrastColor() == Color.WHITE

fun Context.dpadPopupTheme(): Int = if (shomerLook().shomer) {
    if (shomerLook().light) R.style.ThemeOverlay_Shomer_Light else R.style.ThemeOverlay_Shomer_Dark
} else if (isDpadDarkTheme()) R.style.DpadPopupOverlay_Dark else R.style.DpadPopupOverlay_Light

/** A popup menu matching the app's light/dark colors (the plain one is always dark). */
fun Context.dpadPopupMenu(anchor: View) = PopupMenu(ContextThemeWrapper(this, dpadPopupTheme()), anchor)

/**
 * Top bar for keypad phones: always filled with the colored top bar color (instead of turning colored only when
 * scrolled), compact (dpad_toolbar_height) with a smaller title, and no back arrow (the phone has a Back key).
 */
fun BaseSimpleActivity.dpadCompactTopBar(appBar: MyAppBarLayout, scrollingView: NestedScrollView?) {
    scrollingView?.setOnScrollChangeListener(null as NestedScrollView.OnScrollChangeListener?)
    appBar.toolbar?.apply {
        navigationIcon = null
        layoutParams = layoutParams.apply { height = resources.getDimensionPixelSize(R.dimen.dpad_toolbar_height) }
        minimumHeight = 0
        setTitleTextAppearance(context, R.style.DpadTopBarTitle)
    }
    updateTopBarColors(appBar, getColoredMaterialStatusBarColor())
}

/**
 * One-line text fields in dialogs keep the up/down arrows for the text cursor, so the focus never got to the rows or
 * buttons below them: move the focus with up/down instead (left/right still move the cursor).
 */
fun View.moveFocusOnUpDown() {
    setOnKeyListener { view, keyCode, event ->
        val direction = when (keyCode) {
            KeyEvent.KEYCODE_DPAD_DOWN -> View.FOCUS_DOWN
            KeyEvent.KEYCODE_DPAD_UP -> View.FOCUS_UP
            else -> return@setOnKeyListener false
        }
        val next = view.focusSearch(direction) ?: if (direction == View.FOCUS_DOWN) view.focusSearch(View.FOCUS_FORWARD) else null
        if (next == null || next == view) {
            return@setOnKeyListener false
        }
        if (event.action == KeyEvent.ACTION_DOWN) {
            next.requestFocus()
        }
        true
    }
}
