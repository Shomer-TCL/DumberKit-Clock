package org.fossify.clock.helpers

import org.fossify.clock.models.Alarm

/** An editor owns a copy, not the row currently displayed by the alarms list. */
internal class AlarmEditDraft(initial: Alarm) {
    private val original = initial.copy()
    val alarm = initial.copy()

    class Attempt internal constructor(internal val candidate: Alarm)

    sealed interface Result {
        data object Ignored : Result
        data object Failed : Result
        data class Saved(val alarm: Alarm) : Result
    }

    private var current: Attempt? = null
    private var closed = false

    // A system permission prompt can hand off to Settings without a callback.
    // A new Save supersedes that attempt rather than wedging the editor.
    fun begin(prepare: (Alarm) -> Unit): Attempt? {
        if (closed) return null
        return Attempt(alarm.copy().also(prepare)).also { current = it }
    }

    fun finish(attempt: Attempt, granted: Boolean, insert: (Alarm) -> Int, update: (Alarm, Alarm) -> Boolean): Result {
        if (closed || current !== attempt) return Result.Ignored
        current = null
        if (!granted) return Result.Ignored

        val candidate = attempt.candidate
        val savedId = try {
            when {
                candidate.id == 0 || candidate.id == -1 -> insert(candidate)
                candidate.id > 0 && update(original.copy(), candidate) -> candidate.id
                else -> -1
            }
        } catch (_: Exception) {
            -1
        }
        if (savedId <= 0) return Result.Failed

        closed = true
        return Result.Saved(candidate.copy(id = savedId))
    }

    fun cancel() {
        closed = true
        current = null
    }
}

internal fun alarmRequestMinutes(explicitHour: Boolean, hour: Int, minute: Int, fallback: Int): Int =
    if (explicitHour) hour * 60 + minute else (fallback / 60) * 60 + minute

/** The platform may omit fields, but an explicitly invalid field must not select a different alarm. */
internal fun validAlarmClockInput(hour: Int?, minute: Int?): Boolean =
    (hour == null || hour in 0..23) && (minute == null || minute in 0..59)

internal fun mayReplaceAlarmRow(expected: Alarm, current: Alarm?, replacement: Alarm): Boolean =
    expected.id > 0 && expected.id == replacement.id && current == expected
