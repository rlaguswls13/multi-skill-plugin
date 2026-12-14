package com.msp.cloud.tenantquota;

import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

class TenantQuotaEnforcerTest {

    private static Clock mutableClock(AtomicReference<Instant> ref) {
        return new Clock() {
            @Override public ZoneOffset getZone() { return ZoneOffset.UTC; }
            @Override public Clock withZone(java.time.ZoneId zone) { return this; }
            @Override public Instant instant() { return ref.get(); }
        };
    }

    @Test
    void enforcesConcurrentRequestLimitAndReleasesOnClose() {
        AtomicReference<Instant> now = new AtomicReference<>(Instant.parse("2026-01-01T10:00:00Z"));
        TenantQuotaEnforcer enforcer = new TenantQuotaEnforcer(
                new TenantQuotaEnforcer.QuotaPolicy(2, 1024, 100), mutableClock(now));

        TenantQuotaEnforcer.RequestPermit p1 = enforcer.tryAcquireRequest("t1").orElseThrow();
        TenantQuotaEnforcer.RequestPermit p2 = enforcer.tryAcquireRequest("t1").orElseThrow();
        assertTrue(enforcer.tryAcquireRequest("t1").isEmpty());

        p1.close();
        p1.close(); // idempotent close
        assertEquals(1, enforcer.usageSnapshot("t1").activeRequests());

        Optional<TenantQuotaEnforcer.RequestPermit> p3 = enforcer.tryAcquireRequest("t1");
        assertTrue(p3.isPresent());
        p2.close();
        p3.get().close();
        assertEquals(0, enforcer.usageSnapshot("t1").activeRequests());
    }

    @Test
    void enforcesDailyApiQuotaAndResetsOnUtcDayRollover() {
        AtomicReference<Instant> now = new AtomicReference<>(Instant.parse("2026-01-01T23:59:50Z"));
        TenantQuotaEnforcer enforcer = new TenantQuotaEnforcer(
                new TenantQuotaEnforcer.QuotaPolicy(10, 1024, 2), mutableClock(now));

        try (var p1 = enforcer.tryAcquireRequest("t1").orElseThrow()) { /* ok */ }
        try (var p2 = enforcer.tryAcquireRequest("t1").orElseThrow()) { /* ok */ }
        assertTrue(enforcer.tryAcquireRequest("t1").isEmpty());

        now.set(Instant.parse("2026-01-02T00:00:01Z"));
        try (var p3 = enforcer.tryAcquireRequest("t1").orElseThrow()) {
            assertEquals(1, enforcer.usageSnapshot("t1").dailyApiCalls());
        }
    }

    @Test
    void enforcesStorageCapAndAllowsRelease() {
        TenantQuotaEnforcer enforcer = new TenantQuotaEnforcer(
                new TenantQuotaEnforcer.QuotaPolicy(5, 1000, 100));

        assertTrue(enforcer.tryAllocateStorage("t1", 600));
        assertFalse(enforcer.tryAllocateStorage("t1", 500));
        enforcer.releaseStorage("t1", 200);
        assertTrue(enforcer.tryAllocateStorage("t1", 500));
        assertEquals(900, enforcer.usageSnapshot("t1").usedStorageBytes());
    }

    @Test
    void supportsPerTenantCustomPolicyOverride() {
        TenantQuotaEnforcer enforcer = new TenantQuotaEnforcer(
                new TenantQuotaEnforcer.QuotaPolicy(1, 100, 10));
        enforcer.setPolicy("vip", new TenantQuotaEnforcer.QuotaPolicy(5, 10_000, 1000));

        assertTrue(enforcer.tryAllocateStorage("vip", 5000));
        assertFalse(enforcer.tryAllocateStorage("free", 500));
    }

    @Test
    void rejectsNegativeQuotaArguments() {
        assertThrows(IllegalArgumentException.class, () -> new TenantQuotaEnforcer.QuotaPolicy(-1, 0, 0));
        TenantQuotaEnforcer enforcer = new TenantQuotaEnforcer(new TenantQuotaEnforcer.QuotaPolicy(1, 100, 10));
        assertThrows(IllegalArgumentException.class, () -> enforcer.tryAllocateStorage("t1", -5));
        assertThrows(IllegalArgumentException.class, () -> enforcer.releaseStorage("t1", -1));
    }
}
