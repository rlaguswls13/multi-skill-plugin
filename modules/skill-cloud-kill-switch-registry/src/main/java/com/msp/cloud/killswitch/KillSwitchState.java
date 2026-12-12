package com.msp.cloud.killswitch;

import java.time.Instant;
import java.util.Objects;

/**
 * Immutable audit snapshot of a kill-switch entry.
 *
 * @param key       feature or subsystem identifier
 * @param tripped   {@code true} if the switch is currently tripped (blocked)
 * @param reason    audit reason explaining why the switch was tripped or reset
 * @param actor     operator or automated system that performed the state change
 * @param changedAt timestamp of the state transition
 * @param expiresAt optional expiration timestamp after which a tripped switch automatically resets (may be {@code null})
 */
public record KillSwitchState(
        String key,
        boolean tripped,
        String reason,
        String actor,
        Instant changedAt,
        Instant expiresAt) {

    public KillSwitchState {
        if (key == null || key.isBlank()) {
            throw new IllegalArgumentException("key must not be blank");
        }
        Objects.requireNonNull(changedAt, "changedAt must not be null");
    }

    /**
     * Returns {@code true} if this switch is tripped and has a TTL that has elapsed at {@code now}.
     */
    public boolean isExpiredAt(Instant now) {
        Objects.requireNonNull(now, "now must not be null");
        return tripped && expiresAt != null && !now.isBefore(expiresAt);
    }
}
