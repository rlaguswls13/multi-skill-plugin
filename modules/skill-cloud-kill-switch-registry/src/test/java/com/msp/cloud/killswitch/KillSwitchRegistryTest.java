package com.msp.cloud.killswitch;

import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

class KillSwitchRegistryTest {

    private static final class MutableClock extends Clock {
        private final AtomicReference<Instant> current;

        MutableClock(Instant initial) {
            this.current = new AtomicReference<>(initial);
        }

        void advance(Duration duration) {
            current.updateAndGet(t -> t.plus(duration));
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
    void tripAndResetPreserveAuditMetadata() {
        Instant t0 = Instant.parse("2026-12-12T10:00:00Z");
        MutableClock clock = new MutableClock(t0);
        KillSwitchRegistry registry = new KillSwitchRegistry(clock);

        assertFalse(registry.isTripped("payments-gateway"));
        assertTrue(registry.getState("payments-gateway").isEmpty());

        KillSwitchState tripped = registry.trip("payments-gateway", "PG 503 spike", "sre-alice");
        assertTrue(tripped.tripped());
        assertEquals("PG 503 spike", tripped.reason());
        assertEquals("sre-alice", tripped.actor());
        assertEquals(t0, tripped.changedAt());
        assertNull(tripped.expiresAt());
        assertTrue(registry.isTripped("payments-gateway"));

        clock.advance(Duration.ofMinutes(5));
        KillSwitchState reset = registry.reset("payments-gateway", "PG recovered", "sre-bob");
        assertFalse(reset.tripped());
        assertEquals("PG recovered", reset.reason());
        assertEquals("sre-bob", reset.actor());
        assertEquals(t0.plus(Duration.ofMinutes(5)), reset.changedAt());
        assertFalse(registry.isTripped("payments-gateway"));
    }

    @Test
    void ttlAutoExpiresWithInjectableClock() {
        Instant t0 = Instant.parse("2026-12-12T12:00:00Z");
        MutableClock clock = new MutableClock(t0);
        KillSwitchRegistry registry = new KillSwitchRegistry(clock);

        List<KillSwitchEvent> events = new ArrayList<>();
        registry.addListener(events::add);

        KillSwitchState state = registry.trip("search-ml-rerank", "High latency", "auto-guard", Duration.ofSeconds(30));
        assertEquals(t0.plusSeconds(30), state.expiresAt());
        assertTrue(registry.isTripped("search-ml-rerank"));

        clock.advance(Duration.ofSeconds(29));
        assertTrue(registry.isTripped("search-ml-rerank"));

        clock.advance(Duration.ofSeconds(1));
        assertFalse(registry.isTripped("search-ml-rerank"));

        assertEquals(2, events.size());
        assertEquals(KillSwitchEvent.Type.TRIPPED, events.get(0).type());
        assertEquals(KillSwitchEvent.Type.EXPIRED, events.get(1).type());
    }

    @Test
    void listenerCallbacksUnsubscribeAndExceptionIsolation() throws Exception {
        KillSwitchRegistry registry = new KillSwitchRegistry();
        List<KillSwitchEvent.Type> received = new ArrayList<>();

        registry.addListener(event -> {
            throw new IllegalStateException("Simulated listener crash");
        });
        AutoCloseable sub = registry.addListener(event -> received.add(event.type()));

        registry.trip("email-dispatch", "SMTP outage", "ops");
        registry.reset("email-dispatch", "ops");
        assertEquals(List.of(KillSwitchEvent.Type.TRIPPED, KillSwitchEvent.Type.RESET), received);

        sub.close();
        registry.trip("email-dispatch", "Second outage", "ops");
        assertEquals(2, received.size());
    }

    @Test
    void activeSwitchesAndPurgeExpiredSnapshot() {
        MutableClock clock = new MutableClock(Instant.parse("2026-12-12T15:00:00Z"));
        KillSwitchRegistry registry = new KillSwitchRegistry(clock);

        registry.trip("permanent-cut", "Maintenance", "ops");
        registry.trip("short-cut", "Burst", "ops", Duration.ofSeconds(10));
        registry.trip("medium-cut", "Warmup", "ops", Duration.ofSeconds(60));

        assertEquals(3, registry.activeSwitches().size());

        clock.advance(Duration.ofSeconds(15));
        assertEquals(1, registry.purgeExpired());

        Map<String, KillSwitchState> active = registry.activeSwitches();
        assertEquals(2, active.size());
        assertTrue(active.containsKey("permanent-cut"));
        assertTrue(active.containsKey("medium-cut"));
        assertFalse(active.containsKey("short-cut"));
    }

    @Test
    void threadSafeUnderConcurrentAccess() throws Exception {
        KillSwitchRegistry registry = new KillSwitchRegistry();
        List<KillSwitchEvent> events = new CopyOnWriteArrayList<>();
        registry.addListener(events::add);

        int threads = 8;
        int iterations = 100;
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        CountDownLatch start = new CountDownLatch(1);
        CountDownLatch done = new CountDownLatch(threads);

        for (int t = 0; t < threads; t++) {
            final int workerId = t;
            pool.submit(() -> {
                try {
                    start.await();
                    for (int i = 0; i < iterations; i++) {
                        String key = "svc-" + (i % 10);
                        registry.trip(key, "load-" + i, "worker-" + workerId);
                        registry.isTripped(key);
                        if (i % 2 == 0) {
                            registry.reset(key, "worker-" + workerId);
                        }
                    }
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                } finally {
                    done.countDown();
                }
            });
        }

        start.countDown();
        assertTrue(done.await(10, TimeUnit.SECONDS));
        pool.shutdown();
        assertFalse(events.isEmpty());
    }

    @Test
    void rejectsInvalidArguments() {
        assertThrows(NullPointerException.class, () -> new KillSwitchRegistry(null));
        KillSwitchRegistry registry = new KillSwitchRegistry();
        assertThrows(IllegalArgumentException.class, () -> registry.trip(" ", "reason", "actor"));
        assertThrows(IllegalArgumentException.class, () -> registry.trip("key", "", "actor"));
        assertThrows(IllegalArgumentException.class, () -> registry.trip("key", "reason", " "));
        assertThrows(IllegalArgumentException.class, () -> registry.trip("key", "reason", "actor", Duration.ZERO));
        assertThrows(IllegalArgumentException.class, () -> registry.trip("key", "reason", "actor", Duration.ofSeconds(-5)));
        assertThrows(NullPointerException.class, () -> registry.addListener(null));
    }
}
