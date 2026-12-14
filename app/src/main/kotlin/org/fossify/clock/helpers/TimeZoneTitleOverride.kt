package org.fossify.clock.helpers

/** Blank custom names use the identifiable built-in city name, just like a cleared field. */
internal fun timeZoneTitleOverride(text: String): String? = text.takeUnless { it.isBlank() }
