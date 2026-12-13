package com.msp.conc.channel;

/**
 * Thrown when a blocking {@link BoundedChannel#send(Object)} is attempted on a closed channel.
 */
public class ChannelClosedException extends IllegalStateException {

    public ChannelClosedException(String message) {
        super(message);
    }
}
