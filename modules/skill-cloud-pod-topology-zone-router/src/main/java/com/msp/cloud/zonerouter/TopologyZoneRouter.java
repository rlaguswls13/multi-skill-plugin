package com.msp.cloud.zonerouter;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Kubernetes Topology-Aware Zone Router preferring healthy local-zone endpoints before cross-zone fallback (Pure Java 21).
 */
public final class TopologyZoneRouter {

    public record Endpoint(String id, String zone, String address, boolean healthy) {
        public Endpoint {
            Objects.requireNonNull(id, "id");
            Objects.requireNonNull(zone, "zone");
            Objects.requireNonNull(address, "address");
        }
    }

    public record Selection(Endpoint endpoint, boolean localZone) {
    }

    private final List<Endpoint> endpoints;
    private final AtomicInteger roundRobin = new AtomicInteger();

    public TopologyZoneRouter(List<Endpoint> endpoints) {
        this.endpoints = List.copyOf(Objects.requireNonNull(endpoints, "endpoints"));
    }

    public Optional<Selection> select(String callerZone) {
        Objects.requireNonNull(callerZone, "callerZone");
        List<Endpoint> localHealthy = new ArrayList<>();
        List<Endpoint> remoteHealthy = new ArrayList<>();
        for (Endpoint ep : endpoints) {
            if (!ep.healthy()) continue;
            if (callerZone.equals(ep.zone())) localHealthy.add(ep);
            else remoteHealthy.add(ep);
        }
        if (!localHealthy.isEmpty()) {
            int idx = Math.floorMod(roundRobin.getAndIncrement(), localHealthy.size());
            return Optional.of(new Selection(localHealthy.get(idx), true));
        }
        if (!remoteHealthy.isEmpty()) {
            int idx = Math.floorMod(roundRobin.getAndIncrement(), remoteHealthy.size());
            return Optional.of(new Selection(remoteHealthy.get(idx), false));
        }
        return Optional.empty();
    }
}
