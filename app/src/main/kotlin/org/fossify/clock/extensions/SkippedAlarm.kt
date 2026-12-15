package org.fossify.clock.extensions

import java.util.Calendar

/** Device-local skip of the accepted occurrence, tied to that version of the alarm. */
internal data class SkippedAlarm(val signature: String, val throughMillis: Long) {
    fun encode(): String = "$signature:$throughMillis"

    companion object {
        fun decode(raw: String): SkippedAlarm? {
            val fields = raw.split(':', limit = 2)
            val signature = fields.firstOrNull()?.takeIf { it.length == 64 && it.all { c -> c in '0'..'9' || c in 'a'..'f' } }
                ?: return null
            val through = fields.getOrNull(1)?.toLongOrNull()?.takeIf { it > 0L } ?: return null
            return SkippedAlarm(signature, through)
        }
    }
}

internal fun recurrenceReference(now: Calendar, skip: SkippedAlarm?, signature: String): Calendar {
    if (skip == null || skip.signature != signature || skip.throughMillis <= now.timeInMillis) return now
    return (now.clone() as Calendar).apply { timeInMillis = skip.throughMillis }
}
