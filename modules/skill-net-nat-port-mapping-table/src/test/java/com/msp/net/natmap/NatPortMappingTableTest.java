package com.msp.net.natmap;

import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

class NatPortMappingTableTest {

    private static Clock mutableClock(AtomicReference<Instant> ref) {
        return new Clock() {
            @Override public ZoneId getZone() { return ZoneOffset.UTC; }
            @Override public Clock withZone(ZoneId zone) { return this; }
            @Override public Instant instant() { return ref.get(); }
        };
    }

    @Test
    void translatesOutboundAndInboundSymmetrically() {
        var nat = new NatPortMappingTable("203.0.113.10", 40000, 40010, Duration.ofMinutes(5), Clock.systemUTC());
        var tuple = new NatPortMappingTable.FiveTuple("TCP", "10.0.0.5", 51234, "93.184.216.34", 443);
        var b1 = nat.translateOutbound(tuple);
        var b2 = nat.translateOutbound(tuple);
        assertEquals(b1.publicPort(), b2.publicPort());
        assertEquals("10.0.0.5", nat.translateInbound(b1.publicPort()).orElseThrow().outboundTuple().srcIp());
    }

    @Test
    void evictsIdleBindingsAfterTimeout() {
        AtomicReference<Instant> now = new AtomicReference<>(Instant.parse("2026-01-01T00:00:00Z"));
        var nat = new NatPortMappingTable("203.0.113.10", 40000, 40001, Duration.ofSeconds(30), mutableClock(now));
        var b = nat.translateOutbound(new NatPortMappingTable.FiveTuple("UDP", "10.0.0.2", 1234, "1.1.1.1", 53));
        now.set(now.get().plusSeconds(31));
        assertTrue(nat.translateInbound(b.publicPort()).isEmpty());
    }

    @Test
    void throwsWhenPortPoolExhausted() {
        var nat = new NatPortMappingTable("203.0.113.10", 50000, 50000, Duration.ofMinutes(5), Clock.systemUTC());
        nat.translateOutbound(new NatPortMappingTable.FiveTuple("TCP", "10.0.0.1", 1, "8.8.8.8", 80));
        assertThrows(IllegalStateException.class, () ->
                nat.translateOutbound(new NatPortMappingTable.FiveTuple("TCP", "10.0.0.2", 2, "8.8.8.8", 80)));
    }
}
