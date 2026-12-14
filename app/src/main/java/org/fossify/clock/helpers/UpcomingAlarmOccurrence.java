package org.fossify.clock.helpers;

import java.util.Objects;
import java.util.UUID;

/** One immutable advance notice, not a reusable instruction to skip an alarm ID. */
public final class UpcomingAlarmOccurrence {
    public static final long ADVANCE_MILLIS = 600_000L;
    public final int alarmId;
    public final long triggerMillis;
    public final String nonce;
    public final String signature;

    private UpcomingAlarmOccurrence(int alarmId, long triggerMillis, String nonce, String signature) {
        this.alarmId = alarmId;
        this.triggerMillis = triggerMillis;
        this.nonce = nonce;
        this.signature = signature;
    }

    public static UpcomingAlarmOccurrence create(int alarmId, long triggerMillis, String signature) {
        return parse(alarmId + ":" + triggerMillis + ":" + UUID.randomUUID() + ":" + signature);
    }

    public static UpcomingAlarmOccurrence parse(String raw) {
        if (raw == null || raw.length() > 160) return null;
        String[] items = raw.split(":", -1);
        if (items.length != 4 || !items[3].matches("[0-9a-f]{64}")) return null;
        try {
            int id = Integer.parseInt(items[0]);
            long trigger = Long.parseLong(items[1]);
            UUID nonce = UUID.fromString(items[2]);
            if (id <= 0 || trigger <= 0 || !nonce.toString().equals(items[2])) return null;
            UpcomingAlarmOccurrence parsed = new UpcomingAlarmOccurrence(id, trigger, items[2], items[3]);
            return raw.equals(parsed.encode()) ? parsed : null;
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    public String encode() {
        return alarmId + ":" + triggerMillis + ":" + nonce + ":" + signature;
    }

    /** No guessed time, disabled/edited alarm, or old token may be an action target. */
    public boolean eligible(UpcomingAlarmOccurrence owner, boolean enabled, String currentSignature, long now) {
        return equals(owner) && enabled && signature.equals(currentSignature)
            && now >= 0 && now < triggerMillis && triggerMillis - now <= ADVANCE_MILLIS;
    }

    @Override public boolean equals(Object other) {
        return other instanceof UpcomingAlarmOccurrence && encode().equals(((UpcomingAlarmOccurrence) other).encode());
    }

    @Override public int hashCode() {
        return Objects.hash(alarmId, triggerMillis, nonce, signature);
    }
}
