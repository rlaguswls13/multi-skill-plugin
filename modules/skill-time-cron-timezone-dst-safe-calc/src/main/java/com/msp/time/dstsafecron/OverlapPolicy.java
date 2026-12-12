package com.msp.time.dstsafecron;

/**
 * Policy for resolving ambiguous local times occurring twice during a DST fall-back overlap.
 */
public enum OverlapPolicy {
    /** Pick the first (pre-transition / daylight) offset occurrence. */
    PREFER_EARLIER_OFFSET,
    /** Pick the second (post-transition / standard) offset occurrence. */
    PREFER_LATER_OFFSET,
    /** Fire at both occurrences in chronological order. */
    FIRE_BOTH
}
