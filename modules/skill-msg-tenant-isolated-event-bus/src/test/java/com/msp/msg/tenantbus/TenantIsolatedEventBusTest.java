package com.msp.msg.tenantbus;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class TenantIsolatedEventBusTest {

    @Test
    void isolatesEventsStrictlyPerTenant() {
        TenantIsolatedEventBus<String> bus = new TenantIsolatedEventBus<>(10);
        List<String> aEvents = new ArrayList<>();
        List<String> bEvents = new ArrayList<>();
        bus.subscribe("tenant-a", aEvents::add);
        bus.subscribe("tenant-b", bEvents::add);

        assertTrue(bus.publish("tenant-a", "hello-a"));
        assertTrue(bus.publish("tenant-b", "hello-b"));

        assertEquals(List.of("hello-a"), aEvents);
        assertEquals(List.of("hello-b"), bEvents);
    }

    @Test
    void enforcesPerTenantQuotaWithoutAffectingOtherTenants() {
        TenantIsolatedEventBus<String> bus = new TenantIsolatedEventBus<>(2);
        assertTrue(bus.publish("t1", "e1"));
        assertTrue(bus.publish("t1", "e2"));
        assertFalse(bus.publish("t1", "e3"));
        assertTrue(bus.publish("t2", "e1"));
        assertEquals(2L, bus.publishedCount("t1"));
    }

    @Test
    void resetsQuotaPerTenant() {
        TenantIsolatedEventBus<String> bus = new TenantIsolatedEventBus<>(1);
        assertTrue(bus.publish("t1", "e1"));
        assertFalse(bus.publish("t1", "e2"));
        bus.resetQuota("t1");
        assertTrue(bus.publish("t1", "e3"));
    }
}
