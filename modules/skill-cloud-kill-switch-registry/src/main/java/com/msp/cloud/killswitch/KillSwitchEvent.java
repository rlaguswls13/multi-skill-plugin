package com.msp.cloud.killswitch;

import java.time.Instant;
import java.util.Objects;

/**
 * Lifecycle event emitted when a kill-switch transitions state.
 */
public record KillSwitchEvent(Type type, KillSwitchState state, Instant occurredAt) {

    public enum Type {
        TRIPPED,
        RESET,
        EXPIRED
    }

    public KillSwitchEvent {
        Objects.requireNonNull(type, "type must not be null");
        Objects.requireNonNull(state, "state must not be null");
        Objects.requireNonNull(occurredAt, "occurredAt must not be null");
    }
}
