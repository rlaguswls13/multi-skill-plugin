package com.msp.net.natmap;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * Pure Java 21 5-tuple NAT translation table with dynamic ephemeral port allocation and idle eviction.
 */
public final class NatPortMappingTable {

    public record FiveTuple(String protocol, String srcIp, int srcPort, String dstIp, int dstPort) {
    }

    public record NatBinding(FiveTuple outboundTuple, String publicIp, int publicPort, Instant lastSeenAt) {
    }

    private final String publicIp;
    private final int portRangeStart;
    private final int portRangeEnd;
    private final Duration idleTimeout;
    private final Clock clock;

    private final Map<FiveTuple, NatBinding> outbound = new HashMap<>();
    private final Map<Integer, NatBinding> inboundByPort = new HashMap<>();
    private int nextPort;

    public NatPortMappingTable(String publicIp, int portRangeStart, int portRangeEnd, Duration idleTimeout, Clock clock) {
        this.publicIp = Objects.requireNonNull(publicIp, "publicIp must not be null");
        if (portRangeStart <= 0 || portRangeEnd < portRangeStart || portRangeEnd > 65535) {
            throw new IllegalArgumentException("Invalid port range");
        }
        this.portRangeStart = portRangeStart;
        this.portRangeEnd = portRangeEnd;
        this.idleTimeout = Objects.requireNonNull(idleTimeout, "idleTimeout must not be null");
        this.clock = Objects.requireNonNull(clock, "clock must not be null");
        this.nextPort = portRangeStart;
    }

    public synchronized NatBinding translateOutbound(FiveTuple tuple) {
        Objects.requireNonNull(tuple, "tuple must not be null");
        evictExpired();
        Instant now = clock.instant();
        NatBinding existing = outbound.get(tuple);
        if (existing != null) {
            NatBinding refreshed = new NatBinding(tuple, publicIp, existing.publicPort(), now);
            outbound.put(tuple, refreshed);
            inboundByPort.put(existing.publicPort(), refreshed);
            return refreshed;
        }
        int allocated = allocatePort();
        NatBinding binding = new NatBinding(tuple, publicIp, allocated, now);
        outbound.put(tuple, binding);
        inboundByPort.put(allocated, binding);
        return binding;
    }

    public synchronized Optional<NatBinding> translateInbound(int publicPort) {
        evictExpired();
        return Optional.ofNullable(inboundByPort.get(publicPort));
    }

    public synchronized int evictExpired() {
        Instant cutoff = clock.instant().minus(idleTimeout);
        int evicted = 0;
        var it = outbound.entrySet().iterator();
        while (it.hasNext()) {
            NatBinding b = it.next().getValue();
            if (b.lastSeenAt().isBefore(cutoff)) {
                it.remove();
                inboundByPort.remove(b.publicPort());
                evicted++;
            }
        }
        return evicted;
    }

    private int allocatePort() {
        int span = portRangeEnd - portRangeStart + 1;
        for (int i = 0; i < span; i++) {
            int candidate = portRangeStart + ((nextPort - portRangeStart + i) % span);
            if (!inboundByPort.containsKey(candidate)) {
                nextPort = portRangeStart + ((candidate - portRangeStart + 1) % span);
                return candidate;
            }
        }
        throw new IllegalStateException("NAT ephemeral port pool exhausted");
    }
}
