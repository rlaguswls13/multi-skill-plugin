package com.msp.obs.dnsdrift;

import java.net.InetAddress;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.LongSupplier;
import java.util.stream.Collectors;

/**
 * Pure Java 21 DNS lookup latency and IP-set drift monitor with injectable resolver and clock.
 */
public final class DnsLatencyDriftMonitor {

    @FunctionalInterface
    public interface DnsResolver {
        Set<String> resolve(String host) throws Exception;
    }

    public record ProbeResult(
            String host,
            long latencyNanos,
            Set<String> resolvedIps,
            boolean drifted,
            Set<String> addedIps,
            Set<String> removedIps) {
    }

    private final DnsResolver resolver;
    private final LongSupplier nanoClock;
    private final Map<String, Set<String>> baselines = new ConcurrentHashMap<>();

    public DnsLatencyDriftMonitor(DnsResolver resolver, LongSupplier nanoClock) {
        this.resolver = Objects.requireNonNull(resolver, "resolver must not be null");
        this.nanoClock = Objects.requireNonNull(nanoClock, "nanoClock must not be null");
    }

    public static DnsLatencyDriftMonitor systemDefault() {
        return new DnsLatencyDriftMonitor(
                host -> Arrays.stream(InetAddress.getAllByName(host))
                        .map(InetAddress::getHostAddress)
                        .collect(Collectors.toCollection(TreeSet::new)),
                System::nanoTime);
    }

    public ProbeResult probe(String host) {
        Objects.requireNonNull(host, "host must not be null");
        long start = nanoClock.getAsLong();
        Set<String> current;
        try {
            current = Set.copyOf(resolver.resolve(host));
        } catch (Exception e) {
            throw new IllegalStateException("DNS resolution failed for " + host, e);
        }
        long elapsed = Math.max(0L, nanoClock.getAsLong() - start);

        Set<String> previous = baselines.putIfAbsent(host, current);
        if (previous == null) {
            return new ProbeResult(host, elapsed, current, false, Set.of(), Set.of());
        }
        Set<String> added = new LinkedHashSet<>(current);
        added.removeAll(previous);
        Set<String> removed = new LinkedHashSet<>(previous);
        removed.removeAll(current);
        boolean drifted = !added.isEmpty() || !removed.isEmpty();
        return new ProbeResult(host, elapsed, current, drifted, Set.copyOf(added), Set.copyOf(removed));
    }

    public void updateBaseline(String host, Set<String> ips) {
        baselines.put(host, Set.copyOf(ips));
    }
}
