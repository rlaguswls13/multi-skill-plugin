package com.msp.cloud.serviceregistry;

import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

class InMemoryServiceRegistryTest {

    private static Clock mutableClock(AtomicReference<Instant> ref) {
        return new Clock() {
            @Override public ZoneOffset getZone() { return ZoneOffset.UTC; }
            @Override public Clock withZone(java.time.ZoneId zone) { return this; }
            @Override public Instant instant() { return ref.get(); }
        };
    }

    @Test
    void registersAndDiscoversHealthyInstances() {
        AtomicReference<Instant> now = new AtomicReference<>(Instant.parse("2026-01-01T00:00:00Z"));
        InMemoryServiceRegistry reg = new InMemoryServiceRegistry(mutableClock(now));

        reg.register("orders", "ord-2", "10.0.0.2", 8080, Set.of("v2"), Map.of("zone", "ap-ne-2a"), Duration.ofSeconds(30));
        reg.register("orders", "ord-1", "10.0.0.1", 8080, Set.of("v1"), Map.of("zone", "ap-ne-2a"), Duration.ofSeconds(30));

        List<InMemoryServiceRegistry.ServiceInstance> found = reg.discover("orders");
        assertEquals(2, found.size());
        assertEquals("ord-1", found.get(0).instanceId());
        assertEquals("ord-2", found.get(1).instanceId());
    }

    @Test
    void filtersByTagsAndMetadata() {
        AtomicReference<Instant> now = new AtomicReference<>(Instant.parse("2026-01-01T00:00:00Z"));
        InMemoryServiceRegistry reg = new InMemoryServiceRegistry(mutableClock(now));

        reg.register("pay", "p1", "10.0.1.1", 8080, Set.of("canary", "http2"), Map.of("region", "kr", "tier", "gold"), Duration.ofSeconds(30));
        reg.register("pay", "p2", "10.0.1.2", 8080, Set.of("stable"), Map.of("region", "us", "tier", "gold"), Duration.ofSeconds(30));

        List<InMemoryServiceRegistry.ServiceInstance> canaryKr = reg.discover("pay", Set.of("canary"), Map.of("region", "kr"));
        assertEquals(1, canaryKr.size());
        assertEquals("p1", canaryKr.get(0).instanceId());
    }

    @Test
    void heartbeatExtendsTtlWhileUnrenewedInstancesExpire() {
        AtomicReference<Instant> now = new AtomicReference<>(Instant.parse("2026-01-01T00:00:00Z"));
        InMemoryServiceRegistry reg = new InMemoryServiceRegistry(mutableClock(now));

        reg.register("auth", "a1", "10.0.2.1", 8080, Set.of(), Map.of(), Duration.ofSeconds(10));
        reg.register("auth", "a2", "10.0.2.2", 8080, Set.of(), Map.of(), Duration.ofSeconds(10));

        now.set(now.get().plusSeconds(6));
        assertTrue(reg.heartbeat("auth", "a1"));

        now.set(now.get().plusSeconds(6)); // t=12s: a1 valid until 16s, a2 expired at 10s
        assertEquals(1, reg.discover("auth").size());
        assertEquals("a1", reg.discover("auth").get(0).instanceId());
        assertEquals(1, reg.evictExpired());
        assertFalse(reg.heartbeat("auth", "a2"));
    }

    @Test
    void emitsLifecycleEventsToListeners() {
        AtomicReference<Instant> now = new AtomicReference<>(Instant.parse("2026-01-01T00:00:00Z"));
        InMemoryServiceRegistry reg = new InMemoryServiceRegistry(mutableClock(now));
        List<InMemoryServiceRegistry.EventType> events = new ArrayList<>();
        reg.addListener(e -> events.add(e.type()));

        reg.register("billing", "b1", "10.0.3.1", 8080, Set.of(), Map.of(), Duration.ofSeconds(5));
        reg.register("billing", "b2", "10.0.3.2", 8080, Set.of(), Map.of(), Duration.ofSeconds(5));
        assertTrue(reg.deregister("billing", "b1"));

        now.set(now.get().plusSeconds(10));
        assertEquals(1, reg.evictExpired());

        assertEquals(List.of(
                InMemoryServiceRegistry.EventType.REGISTERED,
                InMemoryServiceRegistry.EventType.REGISTERED,
                InMemoryServiceRegistry.EventType.DEREGISTERED,
                InMemoryServiceRegistry.EventType.EXPIRED
        ), events);
    }

    @Test
    void rejectsNonPositiveTtlAndMissingFindReturnsEmpty() {
        InMemoryServiceRegistry reg = new InMemoryServiceRegistry();
        assertThrows(IllegalArgumentException.class, () ->
                reg.register("svc", "i1", "127.0.0.1", 80, Set.of(), Map.of(), Duration.ZERO));
        assertTrue(reg.find("svc", "missing").isEmpty());
    }
}
