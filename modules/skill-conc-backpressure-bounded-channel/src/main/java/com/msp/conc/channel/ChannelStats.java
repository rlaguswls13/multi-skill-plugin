package com.msp.conc.channel;

/**
 * Immutable telemetry snapshot of a {@link BoundedChannel}.
 */
public record ChannelStats(
        int capacity,
        int size,
        boolean closed,
        OverflowPolicy overflowPolicy,
        long totalSent,
        long totalReceived,
        long totalDropped
) {
}
