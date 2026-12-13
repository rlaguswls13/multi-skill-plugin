package com.msp.conc.channel;

import java.util.Optional;

/**
 * Outcome of a receive attempt on a {@link BoundedChannel}.
 */
public record ChannelReceiveResult<T>(
        T value,
        boolean present,
        boolean closed
) {
    public static <T> ChannelReceiveResult<T> of(T value) {
        return new ChannelReceiveResult<>(value, true, false);
    }

    public static <T> ChannelReceiveResult<T> empty() {
        return new ChannelReceiveResult<>(null, false, false);
    }

    public static <T> ChannelReceiveResult<T> closedEmpty() {
        return new ChannelReceiveResult<>(null, false, true);
    }

    public Optional<T> asOptional() {
        return present ? Optional.ofNullable(value) : Optional.empty();
    }
}
