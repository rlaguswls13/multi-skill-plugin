package com.msp.net.connpool;

import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

class GenericConnectionPoolTest {

    private static Clock mutableClock(AtomicReference<Instant> ref) {
        return new Clock() {
            @Override public ZoneOffset getZone() { return ZoneOffset.UTC; }
            @Override public Clock withZone(java.time.ZoneId z) { return this; }
            @Override public Instant instant() { return ref.get(); }
        };
    }

    @Test
    void reusesReturnedConnectionsAndEnforcesMaxTotal() {
        AtomicInteger seq = new AtomicInteger();
        try (var pool = new GenericConnectionPool<>(
                2, Duration.ofMinutes(5), () -> "conn-" + seq.incrementAndGet(), c -> true, c -> {}, Clock.systemUTC())) {
            String first;
            try (var lease = pool.borrow()) {
                first = lease.get();
                assertEquals(1, pool.activeCount());
            }
            assertEquals(1, pool.idleCount());
            try (var l1 = pool.borrow(); var l2 = pool.borrow()) {
                assertEquals(first, l1.get());
                assertEquals(2, pool.activeCount());
                assertThrows(IllegalStateException.class, pool::borrow);
            }
        }
    }

    @Test
    void evictsIdleExpiredConnections() {
        AtomicReference<Instant> now = new AtomicReference<>(Instant.parse("2026-01-01T00:00:00Z"));
        AtomicInteger destroyed = new AtomicInteger();
        try (var pool = new GenericConnectionPool<>(
                2, Duration.ofSeconds(30), () -> "c", c -> true, c -> destroyed.incrementAndGet(), mutableClock(now))) {
            try (var lease = pool.borrow()) {
                assertEquals("c", lease.get());
            }
            now.set(now.get().plusSeconds(31));
            assertEquals(1, pool.evictExpiredIdle());
            assertEquals(1, destroyed.get());
            assertEquals(0, pool.idleCount());
        }
    }

    @Test
    void destroysInvalidatedConnections() {
        AtomicInteger destroyed = new AtomicInteger();
        try (var pool = new GenericConnectionPool<>(
                2, Duration.ofMinutes(1), () -> "c", c -> true, c -> destroyed.incrementAndGet(), Clock.systemUTC())) {
            try (var lease = pool.borrow()) {
                lease.invalidate();
            }
            assertEquals(1, destroyed.get());
            assertEquals(0, pool.idleCount());
        }
    }
}
