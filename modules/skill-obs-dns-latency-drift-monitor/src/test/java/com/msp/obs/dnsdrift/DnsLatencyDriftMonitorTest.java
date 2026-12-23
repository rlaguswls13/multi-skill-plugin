package com.msp.obs.dnsdrift;

import org.junit.jupiter.api.Test;

import java.util.Set;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

class DnsLatencyDriftMonitorTest {

    @Test
    void establishesBaselineOnFirstProbeAndDetectsNoDriftWhenUnchanged() {
        AtomicLong nanos = new AtomicLong(1_000L);
        DnsLatencyDriftMonitor mon = new DnsLatencyDriftMonitor(
                host -> Set.of("10.0.0.1", "10.0.0.2"),
                () -> nanos.addAndGet(500L));

        DnsLatencyDriftMonitor.ProbeResult first = mon.probe("api.example.com");
        assertFalse(first.drifted());
        assertEquals(500L, first.latencyNanos());

        DnsLatencyDriftMonitor.ProbeResult second = mon.probe("api.example.com");
        assertFalse(second.drifted());
    }

    @Test
    void detectsAddedAndRemovedIpsOnDrift() {
        AtomicReference<Set<String>> ips = new AtomicReference<>(Set.of("10.0.0.1", "10.0.0.2"));
        DnsLatencyDriftMonitor mon = new DnsLatencyDriftMonitor(host -> ips.get(), () -> 0L);

        mon.probe("api.example.com");
        ips.set(Set.of("10.0.0.2", "10.0.0.3"));

        DnsLatencyDriftMonitor.ProbeResult res = mon.probe("api.example.com");
        assertTrue(res.drifted());
        assertEquals(Set.of("10.0.0.3"), res.addedIps());
        assertEquals(Set.of("10.0.0.1"), res.removedIps());
    }

    @Test
    void updatesBaselineExplicitly() {
        DnsLatencyDriftMonitor mon = new DnsLatencyDriftMonitor(host -> Set.of("1.1.1.1"), () -> 0L);
        mon.updateBaseline("dns.example.com", Set.of("8.8.8.8"));
        DnsLatencyDriftMonitor.ProbeResult res = mon.probe("dns.example.com");
        assertTrue(res.drifted());
        assertEquals(Set.of("1.1.1.1"), res.addedIps());
    }
}
