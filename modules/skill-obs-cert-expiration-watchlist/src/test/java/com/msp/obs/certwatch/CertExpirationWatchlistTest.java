package com.msp.obs.certwatch;

import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class CertExpirationWatchlistTest {

    @Test
    void classifiesOkWarningCriticalAndExpired() {
        Instant now = Instant.parse("2026-01-01T00:00:00Z");
        var wl = new CertExpirationWatchlist(Clock.fixed(now, ZoneOffset.UTC), 30, 7);
        wl.register("ok", now.plus(Duration.ofDays(90)));
        wl.register("warn", now.plus(Duration.ofDays(20)));
        wl.register("crit", now.plus(Duration.ofDays(3)));
        wl.register("exp", now.minus(Duration.ofDays(1)));

        var all = wl.evaluateAll();
        assertEquals(4, all.size());
        assertEquals(CertExpirationWatchlist.Status.EXPIRED, all.get(0).status());
        assertEquals(CertExpirationWatchlist.Status.CRITICAL, all.get(1).status());
        assertEquals(CertExpirationWatchlist.Status.WARNING, all.get(2).status());
        assertEquals(CertExpirationWatchlist.Status.OK, all.get(3).status());
    }

    @Test
    void alertsOnlyExcludesHealthyCerts() {
        Instant now = Instant.parse("2026-01-01T00:00:00Z");
        var wl = new CertExpirationWatchlist(Clock.fixed(now, ZoneOffset.UTC), 30, 7);
        wl.register("healthy", now.plus(Duration.ofDays(100)));
        wl.register("soon", now.plus(Duration.ofDays(5)));
        assertEquals(1, wl.alertsOnly().size());
        assertEquals("soon", wl.alertsOnly().get(0).alias());
    }

    @Test
    void rejectsInvalidThresholds() {
        assertThrows(IllegalArgumentException.class,
                () -> new CertExpirationWatchlist(Clock.systemUTC(), 5, 10));
    }
}
