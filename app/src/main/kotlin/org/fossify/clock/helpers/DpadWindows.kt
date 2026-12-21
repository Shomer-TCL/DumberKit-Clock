package org.fossify.clock.helpers

import android.content.res.ColorStateList
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.widget.AbsListView
import android.widget.Button
import android.widget.CompoundButton
import android.widget.EditText
import android.widget.NumberPicker
import androidx.recyclerview.widget.RecyclerView
import org.fossify.commons.extensions.getProperTextColor
import org.fossify.clock.R

/**
 * Dialogs from Commons (radio lists, sort options, alarm sounds…) were made for touch: their rows don't show the
 * focus and the focus starts on a button. Every new dialog window is prepared once (see NoTouch.kt): clickable rows
 * get the focus highlight, and if nothing else was focused yet, the checked option (or the first row) gets the focus.
 * Dialog buttons keep their own style (dpad_dialog_buttons.xml), only the focused one gets the text color: its label
 * in the primary color was hard to read on the tinted background. Our own dialogs set up their focus themselves.
 */
fun prepareWindowForKeys(root: View) {
    val rows = ArrayList<View>()
    val buttons = ArrayList<View>()
    fun collect(view: View) {
        if (!view.isShown) {
            return
        }

        // lists, pickers and popup menus handle their own items
        if (view is AbsListView || view is RecyclerView || view is NumberPicker || view is com.shawnlin.numberpicker.NumberPicker) {
            return
        }

        // radio buttons and checkboxes are buttons too, the dialog's own buttons are not rows
        val isDialogButton = view is Button && view !is CompoundButton
        if (isDialogButton) {
            buttons.add(view)
        }
        if (isDialogButton && view.getTag(R.id.dpad_focus_prepared) == null) {
            val button = view as Button
            button.setTag(R.id.dpad_focus_prepared, true)
            button.setTextColor(
                ColorStateList(
                    arrayOf(intArrayOf(android.R.attr.state_focused), intArrayOf()),
                    intArrayOf(button.context.getProperTextColor(), button.currentTextColor)
                )
            )
        }
        if (view.isClickable && !isDialogButton && view !is EditText && view.getTag(R.id.dpad_focus_prepared) == null) {
            rows.add(view)
        }

        if (view is ViewGroup) {
            for (i in 0 until view.childCount) {
                collect(view.getChildAt(i))
            }
        }
    }
    collect(root)

    rows.forEach {
        it.setTag(R.id.dpad_focus_prepared, true)
        it.isFocusable = true
        it.applyDpadFocusHighlight()
    }

    // the left soft key presses the dialog's cancel (negative) button, from its rows and buttons
    val cancel = root.findViewById<View>(android.R.id.button2)
    if (cancel != null && cancel.isShown) {
        var armed = false
        val softLeft = View.OnKeyListener { _, keyCode, event ->
            if (keyCode != KeyEvent.KEYCODE_SOFT_LEFT) return@OnKeyListener false
            when (event.action) {
                KeyEvent.ACTION_DOWN -> if (event.repeatCount == 0) armed = !event.isCanceled
                KeyEvent.ACTION_UP -> {
                    // only a press that started in this dialog, not the release of the key that opened it
                    if (armed && !event.isCanceled && cancel.isShown && cancel.isEnabled) cancel.performClick()
                    armed = false
                }
            }
            true
        }
        (rows + buttons).forEach { it.setOnKeyListener(softLeft) }
    }

    val focused = root.findFocus()
    if (focused == null || focused is Button) {
        val target = rows.firstOrNull { it is CompoundButton && it.isChecked } ?: rows.firstOrNull()
        target?.requestFocus()
    }
}
