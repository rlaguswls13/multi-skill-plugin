package com.msp.msg.resequencer;

import java.util.List;

/**
 * Outcome of offering a sequenced message to {@link StreamResequencer}.
 *
 * @param <T> payload type
 */
public record ResequenceResult<T>(
        List<SequencedMessage<T>> emitted,
        boolean duplicate,
        boolean evicted,
        long nextExpectedSequence,
        int bufferedCount
) {
    public ResequenceResult {
        emitted = List.copyOf(emitted);
    }
}
