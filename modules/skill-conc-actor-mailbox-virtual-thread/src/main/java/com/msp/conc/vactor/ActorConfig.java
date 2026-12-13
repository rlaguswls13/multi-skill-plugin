package com.msp.conc.vactor;

import java.util.Objects;

/**
 * Configuration for a Virtual Thread {@link ActorMailbox}.
 */
public record ActorConfig(
        String name,
        int mailboxCapacity,
        ActorSupervisionStrategy supervisionStrategy
) {
    public ActorConfig {
        Objects.requireNonNull(name, "name must not be null");
        if (name.isBlank()) {
            throw new IllegalArgumentException("name must not be blank");
        }
        if (mailboxCapacity <= 0) {
            throw new IllegalArgumentException("mailboxCapacity must be > 0");
        }
        Objects.requireNonNull(supervisionStrategy, "supervisionStrategy must not be null");
    }

    public static ActorConfig of(String name, int mailboxCapacity) {
        return new ActorConfig(name, mailboxCapacity, ActorSupervisionStrategy.resumeAll());
    }
}
