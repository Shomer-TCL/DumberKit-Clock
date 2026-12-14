package org.fossify.clock.dialogs

/** A partial number belongs to one uninterrupted visit to a picker column. */
internal class ColumnDigits<T : Any> {
    private var owner: T? = null
    private var digits = ""
    private var lastDigitTime = 0L

    fun append(column: T, digit: Int, now: Long): String {
        if (owner !== column || now - lastDigitTime > 1500L) clear()
        owner = column
        digits += digit
        lastDigitTime = now
        return digits
    }

    fun focusLost(column: T) {
        if (owner === column) clear()
    }

    fun clear() {
        owner = null
        digits = ""
    }
}
