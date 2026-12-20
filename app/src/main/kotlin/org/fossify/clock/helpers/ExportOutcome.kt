package org.fossify.clock.helpers

import java.io.OutputStream

/** A result belongs to the whole write, including close, not just serialization. */
internal fun exportWithOneOutcome(
    open: () -> OutputStream?,
    write: (OutputStream) -> Unit,
    report: (Boolean) -> Unit,
) {
    val succeeded = try {
        open()?.use { write(it); true } ?: false
    } catch (_: Exception) {
        false
    }
    report(succeeded)
}
