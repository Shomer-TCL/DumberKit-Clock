package org.fossify.clock.helpers

/** Blank custom names use the identifiable built-in city name, just like a cleared field. */
internal fun timeZoneTitleOverride(text: String): String? = text.takeUnless { it.isBlank() }


/** Read the existing ID:title representation, preserving colons inside the actual label. */
internal fun parseTimeZoneTitleOverrides(records: Set<String>): HashMap<Int, String> {
    val result = HashMap<Int, String>()
    for (record in records.sorted()) {
        val separator = record.indexOf(EDITED_TIME_ZONE_SEPARATOR)
        if (separator <= 0) continue
        val id = record.substring(0, separator).toIntOrNull()?.takeIf { it > 0 } ?: continue
        val title = timeZoneTitleOverride(record.substring(separator + EDITED_TIME_ZONE_SEPARATOR.length)) ?: continue
        result[id] = title
    }
    return result
}

internal fun selectedTimeZoneIds(records: Set<String>): Set<Int> =
    records.mapNotNull { it.toIntOrNull()?.takeIf { id -> id > 0 } }.toSet()
