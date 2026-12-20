package org.fossify.clock.dialogs

/** A partial number belongs to one uninterrupted visit to a picker column. */
internal class ColumnDigits<T : Any> {
    private var owner: T? = null
    private var digits = ""
    private var lastDigitTime = 0L
    private var originalValue = 0

    enum class Action { WAIT_PREFIX, PREVIEW, REJECT, ACCEPT }

    data class NumberEntry(val number: Int, val digitCount: Int, val originalValue: Int) {
        fun action(min: Int, max: Int): Action = when {
            number !in min..max -> if (digitCount == 1) Action.WAIT_PREFIX else Action.REJECT
            digitCount >= 2 || number * 10 > max -> Action.ACCEPT
            else -> Action.PREVIEW
        }
    }

    fun appendNumber(column: T, digit: Int, now: Long, currentValue: Int): NumberEntry {
        if (startsNewEntry(column, now)) originalValue = currentValue
        val text = append(column, digit, now)
        return NumberEntry(text.toInt(), text.length, originalValue)
    }

    private fun startsNewEntry(column: T, now: Long): Boolean =
        owner !== column || now - lastDigitTime > 1500L

    fun append(column: T, digit: Int, now: Long): String {
        if (startsNewEntry(column, now)) clear()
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
