package com.msp.msg.querybus;

import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

class CacheableQueryBusTest {

    record GetOrderTotal(String orderId) implements Query<Integer> {}
    record GetUserName(String userId) implements Query<String> {}

    static final class MutableClock extends Clock {
        private final AtomicReference<Instant> current;

        MutableClock(Instant start) {
            this.current = new AtomicReference<>(start);
        }

        void advance(Duration delta) {
            current.updateAndGet(t -> t.plus(delta));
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
            return current.get();
        }
    }

    @Test
    void uncachedQueryExecutesHandlerEveryTimeWithoutTouchingCache() {
        AtomicInteger calls = new AtomicInteger();
        CacheableQueryBus bus = new CacheableQueryBus()
                .register(GetOrderTotal.class, q -> calls.incrementAndGet() * 100);

        assertEquals(100, bus.ask(new GetOrderTotal("ORD-1")));
        assertEquals(200, bus.ask(new GetOrderTotal("ORD-1")));
        assertEquals(2, calls.get());
        assertEquals(0, bus.stats().currentEntries());
        assertEquals(0.0, bus.stats().hitRate());
    }

    @Test
    void cachedQueryHitsCacheAndTracksHitMissMetrics() {
        MutableClock clock = new MutableClock(Instant.parse("2026-07-03T10:00:00Z"));
        AtomicInteger calls = new AtomicInteger();
        CacheableQueryBus bus = new CacheableQueryBus(clock)
                .register(GetOrderTotal.class, q -> calls.incrementAndGet() * 1000, Duration.ofSeconds(30));

        assertEquals(1000, bus.ask(new GetOrderTotal("ORD-1")));
        assertEquals(1000, bus.ask(new GetOrderTotal("ORD-1")));
        assertEquals(1000, bus.dispatch(new GetOrderTotal("ORD-1")));
        assertEquals(2000, bus.ask(new GetOrderTotal("ORD-2")));

        assertEquals(2, calls.get());
        QueryCacheStats stats = bus.stats();
        assertEquals(2L, stats.hits());
        assertEquals(2L, stats.misses());
        assertEquals(0.5, stats.hitRate(), 1e-9);
        assertEquals(2, stats.currentEntries());
    }

    @Test
    void ttlExpirationRefreshesValueAndIncrementsEvictions() {
        MutableClock clock = new MutableClock(Instant.parse("2026-07-03T10:00:00Z"));
        AtomicInteger version = new AtomicInteger();
        CacheableQueryBus bus = new CacheableQueryBus(clock)
                .register(GetUserName.class, q -> q.userId() + "-v" + version.incrementAndGet(), Duration.ofSeconds(10));

        assertEquals("u1-v1", bus.ask(new GetUserName("u1")));
        clock.advance(Duration.ofSeconds(9));
        assertEquals("u1-v1", bus.ask(new GetUserName("u1"))); // still valid

        clock.advance(Duration.ofSeconds(1)); // now at exact expiry boundary (10s)
        assertEquals("u1-v2", bus.ask(new GetUserName("u1"))); // expired -> miss & refresh

        QueryCacheStats stats = bus.stats();
        assertEquals(1L, stats.hits());
        assertEquals(2L, stats.misses());
        assertEquals(1L, stats.evictions());
    }

    @Test
    void selectiveTypeAndGlobalInvalidationClearCachedEntries() {
        MutableClock clock = new MutableClock(Instant.parse("2026-07-03T10:00:00Z"));
        AtomicInteger orderCalls = new AtomicInteger();
        AtomicInteger userCalls = new AtomicInteger();
        CacheableQueryBus bus = new CacheableQueryBus(clock)
                .register(GetOrderTotal.class, q -> orderCalls.incrementAndGet(), Duration.ofMinutes(5))
                .register(GetUserName.class, q -> "name-" + userCalls.incrementAndGet(), Duration.ofMinutes(5));

        bus.ask(new GetOrderTotal("O1"));
        bus.ask(new GetOrderTotal("O2"));
        bus.ask(new GetUserName("U1"));
        assertEquals(3, bus.stats().currentEntries());

        assertTrue(bus.invalidate(new GetOrderTotal("O1")));
        assertFalse(bus.invalidate(new GetOrderTotal("O1")));
        assertEquals(2, bus.stats().currentEntries());

        assertEquals(1, bus.invalidateType(GetOrderTotal.class));
        assertEquals(1, bus.stats().currentEntries());

        assertEquals(1, bus.invalidateAll());
        assertEquals(0, bus.stats().currentEntries());
        assertEquals(3L, bus.stats().invalidations());
    }

    @Test
    void evictExpiredRemovesOnlyStaleEntries() {
        MutableClock clock = new MutableClock(Instant.parse("2026-07-03T10:00:00Z"));
        CacheableQueryBus bus = new CacheableQueryBus(clock)
                .register(GetOrderTotal.class, q -> 42, Duration.ofSeconds(5))
                .register(GetUserName.class, q -> "Alice", Duration.ofSeconds(60));

        bus.ask(new GetOrderTotal("O1"));
        bus.ask(new GetUserName("U1"));

        clock.advance(Duration.ofSeconds(10));
        int evicted = bus.evictExpired();

        assertEquals(1, evicted);
        assertEquals(1, bus.stats().currentEntries());
        assertEquals(1L, bus.stats().evictions());
        assertEquals("Alice", bus.ask(new GetUserName("U1")));
        assertEquals(1L, bus.stats().hits());
    }

    @Test
    void invalidInputsAndMissingOrDuplicateHandlersThrowExceptions() {
        CacheableQueryBus bus = new CacheableQueryBus()
                .register(GetOrderTotal.class, q -> 10);

        assertThrows(QueryHandlerNotFoundException.class, () -> bus.ask(new GetUserName("U1")));
        assertThrows(IllegalStateException.class, () -> bus.register(GetOrderTotal.class, q -> 20));
        assertThrows(IllegalArgumentException.class, () ->
                bus.register(GetUserName.class, q -> "X", Duration.ZERO));
        assertThrows(IllegalArgumentException.class, () ->
                bus.register(GetUserName.class, q -> "X", Duration.ofSeconds(-1)));
        assertThrows(NullPointerException.class, () -> bus.ask(null));
        assertThrows(NullPointerException.class, () -> new CacheableQueryBus(null));
    }
}
