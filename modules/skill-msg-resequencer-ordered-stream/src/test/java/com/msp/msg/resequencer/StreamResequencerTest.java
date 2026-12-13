package com.msp.msg.resequencer;

import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

class StreamResequencerTest {

    private static final class MutableClock extends Clock {
        private final AtomicReference<Instant> now;

        MutableClock(Instant start) {
            this.now = new AtomicReference<>(start);
        }

        void advance(Duration d) {
            now.updateAndGet(t -> t.plus(d));
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return now.get();
        }
    }

    @Test
    void buffersOutOfOrderMessagesAndEmitsContiguousRunWhenGapCloses() {
        StreamResequencer<String> resequencer = StreamResequencer.<String>builder().build();

        // Arrive: 3, 2, 1 -> emits [1, 2, 3] on arrival of 1
        ResequenceResult<String> r3 = resequencer.offer("order-1", 3, "shipped");
        assertTrue(r3.emitted().isEmpty());
        assertEquals(1, r3.bufferedCount());

        ResequenceResult<String> r2 = resequencer.offer("order-1", 2, "paid");
        assertTrue(r2.emitted().isEmpty());
        assertEquals(2, r2.bufferedCount());

        ResequenceResult<String> r1 = resequencer.offer("order-1", 1, "created");
        assertFalse(r1.duplicate());
        assertFalse(r1.evicted());
        assertEquals(List.of("created", "paid", "shipped"),
                r1.emitted().stream().map(SequencedMessage::payload).toList());
        assertEquals(4L, r1.nextExpectedSequence());
        assertEquals(0, r1.bufferedCount());
    }

    @Test
    void detectsBufferedAndAlreadyEmittedDuplicatesAndIsolatesStreams() {
        StreamResequencer<String> resequencer = StreamResequencer.<String>builder().build();

        assertEquals(1, resequencer.offer("sA", 1, "a1").emitted().size());
        // Already emitted
        ResequenceResult<String> dupOld = resequencer.offer("sA", 1, "a1-dup");
        assertTrue(dupOld.duplicate());
        assertTrue(dupOld.emitted().isEmpty());

        // Buffered duplicate
        resequencer.offer("sA", 3, "a3");
        ResequenceResult<String> dupBuf = resequencer.offer("sA", 3, "a3-dup");
        assertTrue(dupBuf.duplicate());
        assertEquals(1, resequencer.bufferedCount("sA"));

        // Separate stream sB starts independently at sequence 1
        ResequenceResult<String> sB1 = resequencer.offer("sB", 1, "b1");
        assertEquals(1, sB1.emitted().size());
        assertEquals(2L, resequencer.nextExpectedSequence("sB"));
        assertEquals(2L, resequencer.nextExpectedSequence("sA"));
    }

    @Test
    void evictsGapWhenMaxBufferSizeExceeded() {
        StreamResequencer<String> resequencer = StreamResequencer.<String>builder()
                .maxBufferSizePerStream(2)
                .build();

        // Missing seq 1; buffer 2 and 3 (size=2, within limit)
        assertTrue(resequencer.offer("s1", 2, "m2").emitted().isEmpty());
        assertTrue(resequencer.offer("s1", 3, "m3").emitted().isEmpty());

        // Offering seq 4 exceeds maxBufferSize=2 -> skips missing seq 1 and emits [2, 3, 4]
        ResequenceResult<String> overflow = resequencer.offer("s1", 4, "m4");
        assertTrue(overflow.evicted());
        assertEquals(List.of("m2", "m3", "m4"),
                overflow.emitted().stream().map(SequencedMessage::payload).toList());
        assertEquals(5L, overflow.nextExpectedSequence());
        assertEquals(0, overflow.bufferedCount());
    }

    @Test
    void evictsTimedOutGapAndEmitsContiguousBufferedRun() {
        MutableClock clock = new MutableClock(Instant.parse("2026-08-15T12:00:00Z"));
        StreamResequencer<String> resequencer = StreamResequencer.<String>builder()
                .gapTimeout(Duration.ofSeconds(15))
                .clock(clock)
                .build();

        resequencer.offer("s1", 1, "m1");
        // Missing seq 2; buffer seq 3, 4, and 6
        resequencer.offer("s1", 3, "m3");
        resequencer.offer("s1", 4, "m4");
        resequencer.offer("s1", 6, "m6");

        clock.advance(Duration.ofSeconds(14));
        assertTrue(resequencer.evictTimedOutGaps().isEmpty());

        clock.advance(Duration.ofSeconds(1));
        List<GapTimeoutEviction<String>> evictions = resequencer.evictTimedOutGaps();
        assertEquals(1, evictions.size());
        GapTimeoutEviction<String> ev = evictions.get(0);
        assertEquals("s1", ev.streamKey());
        assertEquals(2L, ev.skippedFromSequence());
        assertEquals(2L, ev.skippedToSequence());
        assertEquals(List.of("m3", "m4"), ev.emitted().stream().map(SequencedMessage::payload).toList());
        assertEquals(5L, ev.newNextExpectedSequence());
        assertEquals(1, resequencer.bufferedCount("s1")); // seq 6 remains buffered waiting for seq 5
    }

    @Test
    void rejectsInvalidConfigAndOutOfBoundsSequenceAndSupportsReset() {
        assertThrows(IllegalArgumentException.class, () -> StreamResequencer.builder().initialSequence(-1));
        assertThrows(IllegalArgumentException.class, () -> StreamResequencer.builder().maxBufferSizePerStream(0));
        assertThrows(IllegalArgumentException.class, () -> StreamResequencer.builder().gapTimeout(Duration.ZERO));

        StreamResequencer<String> resequencer = StreamResequencer.<String>builder().initialSequence(1).build();
        assertThrows(IllegalArgumentException.class, () -> resequencer.offer(" ", 1, "x"));
        assertThrows(IllegalArgumentException.class, () -> resequencer.offer("s1", 0, "x"));

        resequencer.offer("s1", 1, "m1");
        assertEquals(2L, resequencer.nextExpectedSequence("s1"));
        resequencer.resetStream("s1");
        assertEquals(1L, resequencer.nextExpectedSequence("s1"));
    }
}
