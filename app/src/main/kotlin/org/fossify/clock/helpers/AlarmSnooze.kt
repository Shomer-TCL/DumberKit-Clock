package org.fossify.clock.helpers

internal fun snoozeTrigger(now: Long, minutes: Int): Long? =
    minutes.takeIf { it > 0 }?.let { now + it.toLong() * 60_000L }?.takeIf { it > now }

internal fun snoozeMinutesFromPicker(seconds: Int): Int = (seconds / 60).coerceAtLeast(1)
