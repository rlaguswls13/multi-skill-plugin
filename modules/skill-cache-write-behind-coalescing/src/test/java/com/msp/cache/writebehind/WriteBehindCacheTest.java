package com.msp.cache.writebehind;

import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.jupiter.api.Assertions.*;

class WriteBehindCacheTest {

    private static final class MutableClock extends Clock {
        private Instant current;

        MutableClock(Instant start) {
            this.current = start;
        }

        void advance(Duration duration) {
            this.current = this.current.plus(duration);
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
            return current;
        }
    }

    @Test
    void testWriteCoalescingMergesMultipleUpdatesIntoSingleBatch() {
        List<Map<String, Integer>> batches = new ArrayList<>();
        try (WriteBehindCache<String, Integer> cache = new WriteBehindCache<>(10, 0, batches::add)) {
            cache.put("counter", 1);
            cache.put("counter", 2);
            cache.put("counter", 3);
            cache.put("other", 10);

            assertEquals(2, cache.dirtyCount());
            assertEquals(4L, cache.stats().writes());
            assertEquals(2L, cache.stats().coalescedWrites());
            assertEquals(0.5, cache.stats().coalescingRatio(), 1e-9);
            assertEquals(Optional.of(3), cache.get("counter"));

            int flushed = cache.flush();
            assertEquals(2, flushed);
            assertEquals(0, cache.dirtyCount());
            assertEquals(1, batches.size());
            assertEquals(Map.of("counter", 3, "other", 10), batches.getFirst());
        }
    }

    @Test
    void testAutoFlushOnBatchThreshold() {
        Map<String, String> backingStore = new HashMap<>();
        List<Integer> batchSizes = new ArrayList<>();
        try (WriteBehindCache<String, String> cache = new WriteBehindCache<>(10, 3, batch -> {
            backingStore.putAll(batch);
            batchSizes.add(batch.size());
        })) {
            cache.put("k1", "v1");
            cache.put("k2", "v2");
            assertEquals(0, batchSizes.size());
            assertEquals(2, cache.dirtyCount());

            cache.put("k3", "v3"); // reaches threshold=3 -> auto-flush
            assertEquals(List.of(3), batchSizes);
            assertEquals(0, cache.dirtyCount());
            assertEquals(Map.of("k1", "v1", "k2", "v2", "k3", "v3"), backingStore);
        }
    }

    @Test
    void testFlushIfNeededByIntervalAndAutoCloseable() {
        MutableClock clock = new MutableClock(Instant.parse("2026-01-01T00:00:00Z"));
        Map<String, String> store = new HashMap<>();

        try (WriteBehindCache<String, String> cache = new WriteBehindCache<>(
                10, 0, Duration.ofSeconds(5), clock, store::putAll)) {
            cache.put("a", "1");
            assertEquals(0, cache.flushIfNeeded());
            assertTrue(store.isEmpty());

            clock.advance(Duration.ofSeconds(5));
            assertEquals(1, cache.flushIfNeeded());
            assertEquals("1", store.get("a"));

            // Pending write flushed automatically on close()
            cache.put("b", "2");
            assertEquals(1, cache.dirtyCount());
        }
        assertEquals("2", store.get("b"));
    }

    @Test
    void testDirtyVictimEvictionFlushesBeforeEvicting() {
        Map<String, Integer> store = new HashMap<>();
        try (WriteBehindCache<String, Integer> cache = new WriteBehindCache<>(2, 0, store::putAll)) {
            cache.put("k1", 100);
            cache.put("k2", 200);
            assertTrue(store.isEmpty());

            // k3 forces eviction of dirty LRU victim k1 -> must flush first so k1 is never lost
            cache.put("k3", 300);
            assertEquals(100, store.get("k1"));
            assertEquals(200, store.get("k2"));
            assertFalse(cache.containsKey("k1"));
            assertEquals(1L, cache.stats().evictions());
            assertEquals(1L, cache.stats().flushes());
        }
        assertEquals(300, store.get("k3"));
    }

    @Test
    void testFailedFlushPreservesDirtyEntriesForRetry() {
        AtomicBoolean fail = new AtomicBoolean(true);
        Map<String, String> store = new HashMap<>();
        WriteBehindCache<String, String> cache = new WriteBehindCache<>(10, 0, batch -> {
            if (fail.get()) {
                throw new IllegalStateException("DB unavailable");
            }
            store.putAll(batch);
        });

        cache.put("order-1", "PAID");
        assertThrows(IllegalStateException.class, cache::flush);
        assertEquals(1, cache.dirtyCount());
        assertEquals(1L, cache.stats().failedFlushes());
        assertTrue(store.isEmpty());

        // Retry succeeds
        fail.set(false);
        assertEquals(1, cache.flush());
        assertEquals(0, cache.dirtyCount());
        assertEquals("PAID", store.get("order-1"));
        assertEquals(1L, cache.stats().flushes());
    }

    @Test
    void testValidationAndInvalidate() {
        assertThrows(IllegalArgumentException.class, () -> new WriteBehindCache<>(0, 1, m -> {}));
        assertThrows(IllegalArgumentException.class, () -> new WriteBehindCache<>(5, -1, m -> {}));
        assertThrows(IllegalArgumentException.class, () ->
                new WriteBehindCache<>(5, 0, Duration.ZERO, Clock.systemUTC(), m -> {}));
        assertThrows(NullPointerException.class, () -> new WriteBehindCache<>(5, 0, null));

        WriteBehindCache<String, String> cache = new WriteBehindCache<>(5, 0, m -> {});
        cache.put("a", "1");
        assertEquals(Optional.of("1"), cache.invalidate("a"));
        assertEquals(0, cache.dirtyCount());
        assertEquals(0, cache.size());
    }
}
