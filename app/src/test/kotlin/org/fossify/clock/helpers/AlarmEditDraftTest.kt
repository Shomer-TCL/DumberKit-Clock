package org.fossify.clock.helpers

import org.fossify.clock.models.Alarm
import org.junit.Assert.*
import org.junit.Test

class AlarmEditDraftTest {
    private fun alarm(id: Int = 8) = Alarm(
        id, 420, 0, false, false, "Default", "", "Morning"
    )

    @Test fun editsAndCancelNeverTouchTheLiveRowOrWriteLater() {
        val original = alarm()
        val draft = AlarmEditDraft(original)
        draft.alarm.timeInMinutes = 540
        draft.alarm.vibrate = true
        val attempt = requireNotNull(draft.begin { it.isEnabled = true })
        draft.cancel()

        assertEquals(alarm(), original)
        assertEquals(AlarmEditDraft.Result.Ignored, draft.finish(attempt, true,
            { error("No insert after cancel") }, { error("No update after cancel") }))
        assertNull(draft.begin {})
    }

    @Test fun failedInsertKeepsDraftRetryableAndOnlyPositiveIdSucceeds() {
        val draft = AlarmEditDraft(alarm(0))
        draft.alarm.label = "Edited"
        val failed = requireNotNull(draft.begin { it.isEnabled = true })
        assertEquals(AlarmEditDraft.Result.Failed, draft.finish(failed, true, { -1 }, { error("New alarm") }))
        assertEquals("Edited", draft.alarm.label)
        val successful = requireNotNull(draft.begin { it.isEnabled = true })
        val result = draft.finish(successful, true, { 15 }, { error("New alarm") }) as AlarmEditDraft.Result.Saved
        assertEquals(15, result.alarm.id)
        assertTrue(result.alarm.isEnabled)
        assertEquals("Edited", result.alarm.label)
        assertEquals(AlarmEditDraft.Result.Ignored, draft.finish(successful, true, { error("Duplicate") }, { error("Duplicate") }))
    }

    @Test fun failedUpdateCannotBeDeliveredAsSaved() {
        val original = alarm()
        val draft = AlarmEditDraft(original)
        val attempt = requireNotNull(draft.begin { it.label = "Edited" })
        assertEquals(AlarmEditDraft.Result.Failed, draft.finish(attempt, true, { error("Existing alarm") }, { false }))
        assertEquals("Morning", original.label)
        assertNotNull(draft.begin {})
    }

    @Test fun aPermissionSettingsRoundTripCanBeRetriedButOnlyLatestSnapshotWins() {
        val draft = AlarmEditDraft(alarm())
        val old = requireNotNull(draft.begin { it.label = "Old" })
        val current = requireNotNull(draft.begin { it.label = "New" })
        assertEquals(AlarmEditDraft.Result.Ignored, draft.finish(old, true, { error("Stale") }, { error("Stale") }))
        assertEquals(AlarmEditDraft.Result.Ignored, draft.finish(current, false, { error("Denied") }, { error("Denied") }))
        val newAttempt = requireNotNull(draft.begin { it.label = "Still new" })
        val result = draft.finish(newAttempt, true, { error("Existing alarm") }, { it.id == 8 }) as AlarmEditDraft.Result.Saved
        assertEquals("Still new", result.alarm.label)
    }

    @Test fun prefilledSystemAlarmRemainsNewAndKeepsTheRequestedTime() {
        val requested = alarmRequestMinutes(explicitHour = true, hour = 18, minute = 25, fallback = 420)
        val original = alarm(-1).copy(timeInMinutes = requested)
        val draft = AlarmEditDraft(original)
        val save = requireNotNull(draft.begin { it.isEnabled = true })
        val result = draft.finish(save, true, insert = {
            assertEquals(18 * 60 + 25, it.timeInMinutes)
            18
        }, update = { error("No existing alarm should be edited") }) as AlarmEditDraft.Result.Saved
        assertEquals(18, result.alarm.id)
        assertEquals(7 * 60 + 12, alarmRequestMinutes(false, 0, 12, 420))
        assertEquals(-1, original.id)
    }
}
