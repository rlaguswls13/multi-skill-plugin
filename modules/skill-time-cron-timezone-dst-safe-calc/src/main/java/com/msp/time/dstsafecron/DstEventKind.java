package com.msp.time.dstsafecron;

/**
 * Classification of a local wall-clock date-time in a specific {@link java.time.ZoneId}.
 */
public enum DstEventKind {
    /** Unambiguous, standard wall-clock time. */
    NORMAL,
    /** Non-existent wall-clock time skipped during a spring-forward DST transition. */
    SPRING_FORWARD_GAP,
    /** Ambiguous wall-clock time occurring twice during a fall-back DST transition. */
    FALL_BACK_OVERLAP
}
