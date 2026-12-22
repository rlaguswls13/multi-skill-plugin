package com.msp.msg.ackoffset;

import java.util.HashSet;
import java.util.OptionalLong;
import java.util.Set;

/**
 * Tracks out-of-order asynchronous message acknowledgments and computes the highest contiguous
 * committable offset (High-Watermark) without skipping unacknowledged gaps.
 */
public final class BatchAckOffsetTracker {

    private long nextExpectedOffset;
    private long lastCommittedOffset;
    private final Set<Long> pendingAcks = new HashSet<>();

    public BatchAckOffsetTracker(long initialNextOffset) {
        if (initialNextOffset < 0) {
            throw new IllegalArgumentException("initialNextOffset must be >= 0");
        }
        this.nextExpectedOffset = initialNextOffset;
        this.lastCommittedOffset = initialNextOffset - 1;
    }

    public synchronized OptionalLong ack(long offset) {
        if (offset < nextExpectedOffset) {
            return OptionalLong.empty();
        }
        pendingAcks.add(offset);
        long advancedTo = -1;
        while (pendingAcks.remove(nextExpectedOffset)) {
            lastCommittedOffset = nextExpectedOffset;
            advancedTo = lastCommittedOffset;
            nextExpectedOffset++;
        }
        return advancedTo >= 0 ? OptionalLong.of(advancedTo) : OptionalLong.empty();
    }

    public synchronized long committableOffset() {
        return lastCommittedOffset;
    }

    public synchronized long nextExpectedOffset() {
        return nextExpectedOffset;
    }

    public synchronized int bufferedOutOfOrderCount() {
        return pendingAcks.size();
    }
}
