package org.fossify.clock.helpers

import org.junit.Assert.assertEquals
import org.junit.Test

class BackupImportOutcomeTest {
    @Test fun skipsExistingEntriesAndDuplicatesInTheSameFile() {
        val writes = mutableListOf<String>()
        val results = importBackupEntries(listOf("old", "new", "new"), listOf("old"), { item, seen ->
            item in seen
        }) { writes.add(it) }

        assertEquals(listOf("new"), writes)
        assertEquals(BackupImportOutcome.IMPORTED, results.outcome())
    }

    @Test fun thrownAndRejectedWritesAreReportedEvenWhenOtherEntriesSaved() {
        val results = importBackupEntries(listOf(1, 2, 3), emptyList(), { item, seen -> item in seen }) {
            when (it) {
                1 -> throw IllegalStateException("synthetic")
                2 -> false
                else -> true
            }
        }

        assertEquals(BackupImportResults(saved = 1, failed = 2), results)
        assertEquals(BackupImportOutcome.PARTIAL, results.outcome())
    }

    @Test fun duplicatesNoWritesAndTotalFailureAreDistinguished() {
        val duplicates = BackupImportResults(saved = 0, failed = 0)
        val rejected = BackupImportResults(saved = 0, failed = 2)
        val saved = BackupImportResults(saved = 1, failed = 0)
        assertEquals(BackupImportOutcome.NO_NEW_ENTRIES, duplicates.outcome())
        assertEquals(BackupImportOutcome.FAILED, rejected.outcome())
        assertEquals(BackupImportOutcome.PARTIAL, (rejected + saved).outcome())
    }
}
