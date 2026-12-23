package com.msp.sys.heartbeatfile;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DaemonHeartbeatFileToucherTest {

    private static Clock mutableClock(AtomicReference<Instant> ref) {
        return new Clock() {
            @Override public ZoneId getZone() { return ZoneOffset.UTC; }
            @Override public Clock withZone(ZoneId zone) { return this; }
            @Override public Instant instant() { return ref.get(); }
        };
    }

    @Test
    void touchesHeartbeatAndReportsHealthyWithinMaxAge(@TempDir Path dir) throws Exception {
        var now = new AtomicReference<>(Instant.parse("2026-12-01T00:00:00Z"));
        var toucher = new DaemonHeartbeatFileToucher(dir.resolve("health/alive"), mutableClock(now));
        toucher.touch();
        assertTrue(toucher.isHealthy(Duration.ofSeconds(30)));
    }

    @Test
    void reportsUnhealthyOnceHeartbeatExceedsMaxAge(@TempDir Path dir) throws Exception {
        var now = new AtomicReference<>(Instant.parse("2026-12-01T00:00:00Z"));
        var toucher = new DaemonHeartbeatFileToucher(dir.resolve("alive"), mutableClock(now));
        toucher.touch();
        now.set(now.get().plusSeconds(61));
        assertFalse(toucher.isHealthy(Duration.ofSeconds(60)));
    }

    @Test
    void reportsUnhealthyWhenHeartbeatFileMissing(@TempDir Path dir) throws Exception {
        var toucher = new DaemonHeartbeatFileToucher(dir.resolve("missing"), Clock.systemUTC());
        assertFalse(toucher.isHealthy(Duration.ofSeconds(30)));
    }
}
