package com.msp.msg.resequencer;

import java.util.List;

/**
 * Report of a gap-timeout eviction on a single stream, containing the skipped sequence range
 * and the contiguous buffered run emitted once the missing gap was bypassed.
 *
 * @param <T> payload type
 */
public record GapTimeoutEviction<T>(
        String streamKey,
        long skippedFromSequence,
        long skippedToSequence,
        List<SequencedMessage<T>> emitted,
        long newNextExpectedSequence
) {
    public GapTimeoutEviction {
        emitted = List.copyOf(emitted);
    }
}
