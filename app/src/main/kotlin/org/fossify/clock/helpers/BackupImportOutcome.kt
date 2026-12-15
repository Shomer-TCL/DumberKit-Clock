package org.fossify.clock.helpers

internal enum class BackupImportOutcome { IMPORTED, NO_NEW_ENTRIES, PARTIAL, FAILED }

internal data class BackupImportResults(val saved: Int, val failed: Int) {
    operator fun plus(other: BackupImportResults): BackupImportResults =
        BackupImportResults(saved + other.saved, failed + other.failed)

    fun outcome(): BackupImportOutcome = when {
        failed == 0 && saved > 0 -> BackupImportOutcome.IMPORTED
        failed == 0 -> BackupImportOutcome.NO_NEW_ENTRIES
        saved > 0 -> BackupImportOutcome.PARTIAL
        else -> BackupImportOutcome.FAILED
    }
}

internal fun <T> importBackupEntries(
    entries: List<T>,
    existing: List<T>,
    isDuplicate: (T, List<T>) -> Boolean,
    insert: (T) -> Boolean,
): BackupImportResults {
    val seen = existing.toMutableList()
    var saved = 0
    var failed = 0
    for (entry in entries) {
        if (isDuplicate(entry, seen)) continue
        val inserted = try {
            insert(entry)
        } catch (_: Exception) {
            false
        }
        if (inserted) {
            seen.add(entry)
            saved++
        } else {
            failed++
        }
    }
    return BackupImportResults(saved, failed)
}
