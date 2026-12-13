package com.msp.conc.channel;

/**
 * Outcome of a send attempt on a {@link BoundedChannel}.
 */
public enum ChannelSendResult {
    SENT,
    FULL,
    DROPPED,
    CLOSED,
    TIMED_OUT;

    public boolean isSent() {
        return this == SENT;
    }
}
