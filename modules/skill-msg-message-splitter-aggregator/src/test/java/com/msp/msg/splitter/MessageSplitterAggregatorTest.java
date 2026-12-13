package com.msp.msg.splitter;

import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

class MessageSplitterAggregatorTest {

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
    void splitsBatchIntoCorrelatedChunksAndReassemblesOutOfOrder() {
        List<String> batch = List.of("i1", "i2", "i3", "i4", "i5");
        List<MessageChunk<String>> chunks = MessageSplitter.split("corr-100", batch, 2, Map.of("tenant", "kr"));

        assertEquals(3, chunks.size());
        assertEquals(1, chunks.get(0).sequenceNumber());
        assertEquals(3, chunks.get(0).totalCount());
        assertEquals(List.of("i5"), chunks.get(2).items());

        MessageAggregator<String> aggregator = MessageAggregator.<String>builder().build();

        // Deliver out of order: #3 -> #1 -> #2
        assertEquals(ChunkAcceptResult.Status.ACCEPTED, aggregator.accept(chunks.get(2)).status());
        assertEquals(ChunkAcceptResult.Status.ACCEPTED, aggregator.accept(chunks.get(0)).status());
        assertEquals(2, aggregator.receivedChunkCount("corr-100"));

        ChunkAcceptResult<String> done = aggregator.accept(chunks.get(1));
        assertEquals(ChunkAcceptResult.Status.COMPLETED, done.status());
        AggregatedMessage<String> msg = done.aggregatedMessage().orElseThrow();
        assertTrue(msg.complete());
        assertFalse(msg.timedOut());
        assertEquals(batch, msg.items());
        assertEquals("kr", msg.headers().get("tenant"));
        assertEquals(0, aggregator.pendingGroupCount());
    }

    @Test
    void ignoresDuplicateChunksAndLateArrivalsAfterCompletion() {
        List<MessageChunk<Integer>> chunks = MessageSplitter.split("corr-dup", List.of(10, 20, 30, 40), 2);
        MessageAggregator<Integer> aggregator = MessageAggregator.<Integer>builder().build();

        assertEquals(ChunkAcceptResult.Status.ACCEPTED, aggregator.accept(chunks.get(0)).status());
        assertEquals(ChunkAcceptResult.Status.DUPLICATE_IGNORED, aggregator.accept(chunks.get(0)).status());
        assertEquals(1, aggregator.receivedChunkCount("corr-dup"));

        ChunkAcceptResult<Integer> completed = aggregator.accept(chunks.get(1));
        assertEquals(ChunkAcceptResult.Status.COMPLETED, completed.status());
        assertEquals(List.of(10, 20, 30, 40), completed.aggregatedMessage().orElseThrow().items());

        // Late redelivery after completion
        assertEquals(ChunkAcceptResult.Status.ALREADY_COMPLETED, aggregator.accept(chunks.get(0)).status());
    }

    @Test
    void emitsPartialMessageOnTimeoutWhenPolicyEnabled() {
        MutableClock clock = new MutableClock(Instant.parse("2026-08-10T00:00:00Z"));
        MessageAggregator<String> aggregator = MessageAggregator.<String>builder()
                .timeout(Duration.ofSeconds(30))
                .emitPartialOnTimeout(true)
                .clock(clock)
                .build();

        List<MessageChunk<String>> chunks = MessageSplitter.split("corr-partial", List.of("a", "b", "c"), 1);
        aggregator.accept(chunks.get(2)); // #3
        aggregator.accept(chunks.get(0)); // #1 (#2 missing)

        clock.advance(Duration.ofSeconds(29));
        assertTrue(aggregator.expireTimedOut().isEmpty());

        clock.advance(Duration.ofSeconds(1));
        List<AggregatedMessage<String>> timedOut = aggregator.expireTimedOut();
        assertEquals(1, timedOut.size());
        AggregatedMessage<String> partial = timedOut.get(0);
        assertFalse(partial.complete());
        assertTrue(partial.timedOut());
        assertEquals(3, partial.totalChunks());
        assertEquals(2, partial.receivedChunks());
        assertEquals(List.of("a", "c"), partial.items()); // strictly ordered by sequenceNumber
    }

    @Test
    void discardsIncompleteGroupOnTimeoutWhenPartialEmissionDisabled() {
        MutableClock clock = new MutableClock(Instant.parse("2026-08-10T00:00:00Z"));
        MessageAggregator<String> aggregator = MessageAggregator.<String>builder()
                .timeout(Duration.ofSeconds(10))
                .emitPartialOnTimeout(false)
                .clock(clock)
                .build();

        List<MessageChunk<String>> chunks = MessageSplitter.split("corr-drop", List.of("x", "y"), 1);
        aggregator.accept(chunks.get(0));
        assertEquals(1, aggregator.pendingGroupCount());

        clock.advance(Duration.ofSeconds(10));
        assertTrue(aggregator.expireTimedOut().isEmpty());
        assertEquals(0, aggregator.pendingGroupCount());
    }

    @Test
    void rejectsConflictingTotalCountAndInvalidArguments() {
        MessageAggregator<String> aggregator = MessageAggregator.<String>builder().build();
        aggregator.accept(new MessageChunk<>("c1", 1, 3, List.of("a"), Map.of()));

        assertThrows(IllegalArgumentException.class, () ->
                aggregator.accept(new MessageChunk<>("c1", 2, 4, List.of("b"), Map.of())));

        assertThrows(IllegalArgumentException.class, () -> MessageSplitter.split("c", List.of(), 2));
        assertThrows(IllegalArgumentException.class, () -> MessageSplitter.split("c", List.of("a"), 0));
        assertThrows(IllegalArgumentException.class, () -> new MessageChunk<>("c", 3, 2, List.of("a"), Map.of()));
    }
}
