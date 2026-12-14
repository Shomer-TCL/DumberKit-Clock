package org.fossify.clock.dialogs

import android.os.SystemClock
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import com.shawnlin.numberpicker.NumberPicker
import org.fossify.clock.R
import org.fossify.clock.helpers.applyDpadFocusHighlight

/**
 * Number columns for picking a time (hours / minutes / seconds, or AM/PM) on keypad phones:
 * - up/down change the focused column
 * - OK, right or a fully typed number move on to the next column, after the last one to [afterLast] (Save, Start);
 *   left goes back a column
 * - digits are typed into the focused column, so 0730 sets 07:30
 * Columns with [NumberPicker.getDisplayedValues] (AM/PM) take no digits.
 * Keys reach [onKey] from the dialog's or screen's key handling; the first column is focused by [focusFirst].
 */
class KeypadNumberColumns(private val columns: List<NumberPicker>, private val afterLast: () -> View?) {
    private val typedDigits = ColumnDigits<NumberPicker>()

    init {
        columns.forEach {
            it.isFocusable = true
            it.descendantFocusability = ViewGroup.FOCUS_BLOCK_DESCENDANTS
            it.applyDpadFocusHighlight()
            val original = it.onFocusChangeListener
            it.setOnFocusChangeListener { view, focused ->
                if (!focused) typedDigits.focusLost(it)
                original?.onFocusChange(view, focused)
            }
        }
    }

    fun focusFirst() {
        columns.firstOrNull()?.post { columns.first().requestFocusFromTouch() }
    }

    /** Handles a key while [focused] has the focus; true if consumed. Only keys on the columns are handled. */
    fun onKey(focused: View?, keyCode: Int, event: KeyEvent): Boolean {
        val column = focused as? NumberPicker ?: return false
        if (column !in columns) {
            return false
        }

        val isDown = event.action == KeyEvent.ACTION_DOWN
        when (keyCode) {
            KeyEvent.KEYCODE_DPAD_LEFT -> {
                if (isDown) {
                    columns.getOrNull(columns.indexOf(column) - 1)?.requestFocus()
                }
                return true
            }

            KeyEvent.KEYCODE_DPAD_RIGHT -> {
                if (isDown) {
                    moveOn(column)
                }
                return true
            }

            KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_DPAD_DOWN -> {
                if (isDown) {
                    step(column, if (keyCode == KeyEvent.KEYCODE_DPAD_UP) 1 else -1)
                }
                return true
            }

            // on key up: the next view would otherwise get the key up and act on it
            KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER -> {
                if (event.action == KeyEvent.ACTION_UP && !event.isCanceled) {
                    typedDigits.clear()
                    moveOn(column)
                }
                return true
            }
        }

        val digit = keyCode - KeyEvent.KEYCODE_0
        if (digit !in 0..9 || column.displayedValues != null) {
            return false
        }
        // A digit can advance focus. Its repeats must not type into the newly focused column.
        if (isDown && event.repeatCount == 0 && !event.isCanceled) {
            typeDigit(column, digit)
        }
        return true
    }

    private fun moveOn(column: NumberPicker) {
        val next = columns.getOrNull(columns.indexOf(column) + 1)
        (next ?: afterLast())?.requestFocus()
    }

    private fun step(column: NumberPicker, delta: Int) {
        val size = column.maxValue - column.minValue + 1
        column.value = column.minValue + Math.floorMod(column.value - column.minValue + delta, size)
        typedDigits.clear()
    }

    private fun typeDigit(column: NumberPicker, digit: Int) {
        val entry = typedDigits.appendNumber(column, digit, SystemClock.uptimeMillis(), column.value)
        when (entry.action(column.minValue, column.maxValue)) {
            ColumnDigits.Action.WAIT_PREFIX -> Unit
            ColumnDigits.Action.PREVIEW -> column.value = entry.number
            ColumnDigits.Action.REJECT -> {
                column.value = entry.originalValue
                typedDigits.clear()
                Toast.makeText(
                    column.context,
                    column.context.getString(R.string.dpad_picker_invalid_number, column.minValue, column.maxValue),
                    Toast.LENGTH_SHORT,
                ).show()
            }
            ColumnDigits.Action.ACCEPT -> {
                column.value = entry.number
                typedDigits.clear()
                val next = columns.getOrNull(columns.indexOf(column) + 1)
                if (next == null) {
                    afterLast()?.requestFocus()
                } else if (next.displayedValues == null) {
                    next.requestFocus()
                }
            }
        }
    }
}
