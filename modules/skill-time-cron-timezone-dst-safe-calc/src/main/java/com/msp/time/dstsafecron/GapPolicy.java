package com.msp.time.dstsafecron;

/**
 * Policy for resolving non-existent local times during a DST spring-forward gap.
 */
public enum GapPolicy {
    /** Shift execution to the exact end of the DST gap (e.g., 02:30 -> 03:00 EDT). */
    SHIFT_TO_TRANSITION_END,
    /** Shift execution forward by the gap duration (e.g., 02:30 -> 03:30 EDT). */
    SHIFT_BY_GAP_DURATION,
    /** Skip the non-existent execution entirely. */
    SKIP
}
