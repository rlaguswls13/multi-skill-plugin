package com.msp.msg.fsm;

import java.time.Instant;

/**
 * Immutable audit record for every transition attempt (accepted or rejected).
 */
public record TransitionAudit<S, E>(
        S fromState,
        E event,
        S toState,
        Instant timestamp,
        boolean accepted,
        String reason
) {
}
