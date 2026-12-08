package com.msp.cloud.layeredconfig;

/**
 * Configuration precedence layers ordered from lowest to highest priority:
 * {@code DEFAULT < FILE < ENV < OVERRIDE}.
 */
public enum ConfigLayer {
    DEFAULT(0),
    FILE(1),
    ENV(2),
    OVERRIDE(3);

    private final int priority;

    ConfigLayer(int priority) {
        this.priority = priority;
    }

    public int priority() {
        return priority;
    }
}
