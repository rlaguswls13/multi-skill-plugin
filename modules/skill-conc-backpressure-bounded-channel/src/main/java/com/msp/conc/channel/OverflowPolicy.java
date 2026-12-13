package com.msp.conc.channel;

/**
 * Overflow behavior when a {@link BoundedChannel} is full.
 */
public enum OverflowPolicy {
    /** Block the sender until buffer capacity becomes available or the channel is closed. */
    BLOCK,
    /** Drop the newly submitted item immediately without blocking. */
    DROP_NEWEST,
    /** Evict the oldest buffered item to make room for the newly submitted item. */
    DROP_OLDEST
}
