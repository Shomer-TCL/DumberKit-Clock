package org.fossify.clock.helpers

/** Match the literal suffix we just formatted, not a fixed three UTF-16 code units. */
internal fun dayPeriodSuffixStart(text: String, marker: String): Int? {
    val suffix = marker.trim()
    if (suffix.isEmpty()) return null
    val end = text.indexOfLast { !it.isWhitespace() && it != '\u200e' && it != '\u200f' && it != '\u061c' } + 1
    val start = end - suffix.length
    if (start <= 0 || !text.regionMatches(start, suffix, 0, suffix.length, ignoreCase = true)) return null
    val previous = text[start - 1]
    if (!previous.isWhitespace() && !previous.isDigit() && previous != '\u200e' && previous != '\u200f' && previous != '\u061c') return null
    return if (previous.isWhitespace()) start - 1 else start
}

/** TextClock patterns for dates must not style an accidental day-period substring. */
internal fun hasDayPeriodPattern(pattern: CharSequence?): Boolean {
    var quoted = false
    for (character in (pattern ?: "")) {
        if (character == '\'') quoted = !quoted
        else if (!quoted && character == 'a') return true
    }
    return false
}
