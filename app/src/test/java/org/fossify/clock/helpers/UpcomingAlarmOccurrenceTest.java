package org.fossify.clock.helpers;

import org.junit.Test;
import static org.junit.Assert.*;

public final class UpcomingAlarmOccurrenceTest {
    private static final String SIG = "0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef";
    private static final String EDITED = "0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdea";
    private static final long TRIGGER = 1_800_000L;

    @Test public void sameClockTimeDoesNotMakeDifferentAlarmsInterchangeable() {
        UpcomingAlarmOccurrence first = UpcomingAlarmOccurrence.create(1, TRIGGER, SIG);
        UpcomingAlarmOccurrence second = UpcomingAlarmOccurrence.create(2, TRIGGER, SIG);
        assertNotNull(first);
        assertTrue(first.eligible(first, true, SIG, TRIGGER - 1));
        assertFalse(first.eligible(second, true, SIG, TRIGGER - 1));
    }

    @Test public void reschedulingTheSameIdAndTimeInvalidatesTheOldButton() {
        UpcomingAlarmOccurrence old = UpcomingAlarmOccurrence.create(4, TRIGGER, SIG);
        UpcomingAlarmOccurrence fresh = UpcomingAlarmOccurrence.create(4, TRIGGER, SIG);
        assertNotEquals(old, fresh);
        assertFalse(old.eligible(fresh, true, SIG, TRIGGER - 1));
        assertFalse(old.eligible(null, true, SIG, TRIGGER - 1));
        assertTrue(fresh.eligible(UpcomingAlarmOccurrence.parse(fresh.encode()), true, SIG, TRIGGER - 1));
    }

    @Test public void noDismissalForDisabledEditedOrOutOfWindowAlarm() {
        UpcomingAlarmOccurrence token = UpcomingAlarmOccurrence.create(6, TRIGGER, SIG);
        assertFalse(token.eligible(token, false, SIG, TRIGGER - 1));
        assertFalse(token.eligible(token, true, EDITED, TRIGGER - 1));
        assertFalse(token.eligible(token, true, SIG, TRIGGER));
        assertFalse(token.eligible(token, true, SIG, TRIGGER + 1));
        assertFalse(token.eligible(token, true, SIG, TRIGGER - UpcomingAlarmOccurrence.ADVANCE_MILLIS - 1));
        assertTrue(token.eligible(token, true, SIG, TRIGGER - UpcomingAlarmOccurrence.ADVANCE_MILLIS));
    }

    @Test public void legacyAndMalformedIntentIdentitiesFailClosed() {
        assertNull(UpcomingAlarmOccurrence.parse(null));
        assertNull(UpcomingAlarmOccurrence.parse("1"));
        assertNull(UpcomingAlarmOccurrence.parse("1:1800000"));
        assertNull(UpcomingAlarmOccurrence.create(0, TRIGGER, SIG));
        assertNull(UpcomingAlarmOccurrence.create(4, 0, SIG));
        UpcomingAlarmOccurrence fresh = UpcomingAlarmOccurrence.create(4, TRIGGER, SIG);
        assertNull(UpcomingAlarmOccurrence.parse("0" + fresh.encode()));
        assertNull(UpcomingAlarmOccurrence.parse(fresh.encode() + ":extra"));
    }
}
