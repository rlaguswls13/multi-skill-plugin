package com.msp.msg.ackoffset;

import org.junit.jupiter.api.Test;

import java.util.OptionalLong;

import static org.junit.jupiter.api.Assertions.*;

class BatchAckOffsetTrackerTest {

    @Test
    void advancesHighWatermarkOnlyWhenContiguousGapCloses() {
        var tracker = new BatchAckOffsetTracker(100);
        assertEquals(OptionalLong.empty(), tracker.ack(102));
        assertEquals(OptionalLong.empty(), tracker.ack(101));
        assertEquals(99L, tracker.committableOffset());
        assertEquals(2, tracker.bufferedOutOfOrderCount());

        assertEquals(OptionalLong.of(102L), tracker.ack(100));
        assertEquals(102L, tracker.committableOffset());
        assertEquals(103L, tracker.nextExpectedOffset());
        assertEquals(0, tracker.bufferedOutOfOrderCount());
    }

    @Test
    void ignoresDuplicateOrAlreadyCommittedOffsets() {
        var tracker = new BatchAckOffsetTracker(0);
        assertEquals(OptionalLong.of(0L), tracker.ack(0));
        assertEquals(OptionalLong.empty(), tracker.ack(0));
        assertEquals(0L, tracker.committableOffset());
    }

    @Test
    void rejectsNegativeInitialOffset() {
        assertThrows(IllegalArgumentException.class, () -> new BatchAckOffsetTracker(-1));
    }
}
