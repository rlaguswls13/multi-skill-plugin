package com.msp.dsl.convcommit;

/**
 * Semantic Versioning bump level derived from one or more Conventional Commits.
 */
public enum SemVerBump {
    NONE(0),
    PATCH(1),
    MINOR(2),
    MAJOR(3);

    private final int priority;

    SemVerBump(int priority) {
        this.priority = priority;
    }

    public SemVerBump max(SemVerBump other) {
        if (other == null) {
            return this;
        }
        return this.priority >= other.priority ? this : other;
    }
}
