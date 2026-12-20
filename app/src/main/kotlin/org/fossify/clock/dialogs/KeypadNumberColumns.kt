package org.fossify.clock.dialogs

import android.os.SystemClock
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import com.shawnlin.numberpicker.NumberPicker
import org.fossify.clock.R
import org.fossify.clock.dpad.OkPress
import org.fossify.clock.dpad.OkPressKey
import org.fossify.clock.dpad.isOk
import org.fossify.clock.helpers.applyDpadFocusHighlight

/**
 * Number columns for picking a time (hours / minutes / seconds, or AM/PM) on keypad phones:
 * - up/down change the focused column
 * - OK, right or a fully typed number move on to the next column, after the last one to [afterLast] (Save, Start);
 *   left goes back a column
 * - digits are typed into the focused column, so 0730 sets 07:30
 * Columns with [NumberPicker.getDisplayedValues] (AM/PM) take no digits.
 * Keys reach [onKey] from the dialog's or screen's key handling; the first column is focused by [attachToWindow].
 */
class KeypadNumberColumns(private val columns: List<NumberPicker>, private val afterLast: () -> View?) {
    private val typedDigits = ColumnDigits<NumberPicker>()
    private val okPress = OkPress()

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

    fun attachToWindow(decor: View) {
        decor.viewTreeObserver.addOnGlobalFocusChangeListener { old, new ->
            if (old !== new) okPress.cancel()
        }
        decor.viewTreeObserver.addOnWindowFocusChangeListener { hasFocus ->
            if (!hasFocus) {
                typedDigits.clear()
                okPress.cancel()
            }
        }
        val first = columns.firstOrNull() ?: return
        first.post {
            if (first.isAttachedToWindow && first.isShown && columns.none { it.hasFocus() }) {
                first.requestFocusFromTouch()
            }
        }
    }

    /** Handles a key while [focused] has the focus; true if consumed. Handles the columns and keeps OK paired on the dialog action rows. */
    fun onKey(focused: View?, keyCode: Int, event: KeyEvent): Boolean {
        val column = (focused as? NumberPicker)?.takeIf { it in columns }
        val isDown = event.action == KeyEvent.ACTION_DOWN
        if (isOk(keyCode)) {
            // Also own the dialog's action rows so a release from a wheel cannot save.
            val target = focused?.takeIf {
                it.isAttachedToWindow && it.hasWindowFocus() && it.isEnabled &&
                    (column != null || it.id == R.id.dpad_save_row_holder || it.id == R.id.dpad_cancel_row_holder)
            }
            val wasOwned = okPress.active
            val key = OkPressKey(keyCode, event.deviceId, event.downTime)
            if (isDown) {
                if (event.isCanceled || event.repeatCount == 0) okPress.cancel()
                if (event.repeatCount == 0 && !event.isCanceled && target != null) {
                    okPress.begin(key, target, null)
                }
            } else if (event.action == KeyEvent.ACTION_UP && okPress.release(key, target, null, event.isCanceled)) {
                if (column != null) {
                    typedDigits.clear()
                    moveOn(column)
                } else {
                    target?.performClick()
                }
            }
            return wasOwned || target != null
        }
        if (isDown) okPress.cancel()
        if (column == null) return false
        when (keyCode) {
            KeyEvent.KEYCODE_DPAD_LEFT -> {
                if (isDown && !event.isCanceled) {
                    columns.getOrNull(columns.indexOf(column) - 1)?.requestFocus()
                }
                return true
            }

            KeyEvent.KEYCODE_DPAD_RIGHT -> {
                if (isDown && !event.isCanceled) {
                    moveOn(column)
                }
                return true
            }

            KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_DPAD_DOWN -> {
                if (isDown && !event.isCanceled) {
                    step(column, if (keyCode == KeyEvent.KEYCODE_DPAD_UP) 1 else -1)
                }
                return true
            }

        }

        val digit = pickerDigit(keyCode)
        if (digit == null || column.displayedValues != null) {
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

internal fun pickerDigit(keyCode: Int): Int? = when (keyCode) {
    in KeyEvent.KEYCODE_0..KeyEvent.KEYCODE_9 -> keyCode - KeyEvent.KEYCODE_0
    in KeyEvent.KEYCODE_NUMPAD_0..KeyEvent.KEYCODE_NUMPAD_9 -> keyCode - KeyEvent.KEYCODE_NUMPAD_0
    else -> null
}
