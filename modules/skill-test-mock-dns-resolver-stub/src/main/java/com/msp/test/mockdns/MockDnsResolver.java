package com.msp.test.mockdns;

import java.net.UnknownHostException;
import java.time.Duration;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * In-memory mock DNS resolver stub with A/AAAA/CNAME/TXT/MX records, wildcard support,
 * latency and fault injection, and query counting (Pure Java 21).
 */
public final class MockDnsResolver {

    public enum RecordType {
        A, AAAA, CNAME, TXT, MX
    }

    private record RecordKey(String host, RecordType type) {
    }

    private final Map<RecordKey, List<String>> records = new ConcurrentHashMap<>();
    private final Map<String, Duration> latencies = new ConcurrentHashMap<>();
    private final Map<String, String> faults = new ConcurrentHashMap<>();
    private final Map<String, AtomicInteger> queryCounts = new ConcurrentHashMap<>();

    public MockDnsResolver addRecord(String host, RecordType type, String... values) {
        String norm = normalize(host);
        Objects.requireNonNull(type, "type");
        records.put(new RecordKey(norm, type), List.of(values));
        return this;
    }

    public MockDnsResolver addA(String host, String... ipv4Addresses) {
        return addRecord(host, RecordType.A, ipv4Addresses);
    }

    public MockDnsResolver addAAAA(String host, String... ipv6Addresses) {
        return addRecord(host, RecordType.AAAA, ipv6Addresses);
    }

    public MockDnsResolver addCname(String host, String target) {
        return addRecord(host, RecordType.CNAME, target);
    }

    public MockDnsResolver addTxt(String host, String... txtValues) {
        return addRecord(host, RecordType.TXT, txtValues);
    }

    public MockDnsResolver addMx(String host, String... mxValues) {
        return addRecord(host, RecordType.MX, mxValues);
    }

    public MockDnsResolver injectLatency(String host, Duration latency) {
        latencies.put(normalize(host), Objects.requireNonNull(latency, "latency"));
        return this;
    }

    public MockDnsResolver injectFailure(String host, String errorMessage) {
        faults.put(normalize(host), errorMessage == null ? "NXDOMAIN" : errorMessage);
        return this;
    }

    public MockDnsResolver clearFailure(String host) {
        faults.remove(normalize(host));
        return this;
    }

    public List<String> resolve(String host, RecordType type) throws UnknownHostException {
        String norm = normalize(host);
        Objects.requireNonNull(type, "type");
        queryCounts.computeIfAbsent(norm, k -> new AtomicInteger()).incrementAndGet();

        Duration delay = latencies.get(norm);
        if (delay != null && !delay.isZero() && !delay.isNegative()) {
            try {
                Thread.sleep(delay.toMillis());
            } catch (InterruptedException ie) {
                Thread.currentThread().interrupt();
            }
        }

        String fault = faults.get(norm);
        if (fault != null) {
            throw new UnknownHostException(norm + ": " + fault);
        }

        List<String> direct = lookupWithWildcard(norm, type);
        if (direct != null) {
            return direct;
        }

        if (type != RecordType.CNAME) {
            List<String> cname = lookupWithWildcard(norm, RecordType.CNAME);
            if (cname != null && !cname.isEmpty()) {
                List<String> targetRecords = lookupWithWildcard(normalize(cname.get(0)), type);
                if (targetRecords != null) {
                    return targetRecords;
                }
            }
        }
        throw new UnknownHostException("No " + type + " record for " + norm);
    }

    public List<String> resolveA(String host) throws UnknownHostException {
        return resolve(host, RecordType.A);
    }

    public int queryCount(String host) {
        AtomicInteger c = queryCounts.get(normalize(host));
        return c == null ? 0 : c.get();
    }

    public void reset() {
        records.clear();
        latencies.clear();
        faults.clear();
        queryCounts.clear();
    }

    private List<String> lookupWithWildcard(String normHost, RecordType type) {
        List<String> exact = records.get(new RecordKey(normHost, type));
        if (exact != null) return exact;
        int dot = normHost.indexOf('.');
        if (dot > 0 && dot < normHost.length() - 1) {
            String wildcard = "*" + normHost.substring(dot);
            return records.get(new RecordKey(wildcard, type));
        }
        return null;
    }

    private static String normalize(String host) {
        Objects.requireNonNull(host, "host");
        String trimmed = host.trim().toLowerCase(Locale.ROOT);
        return trimmed.endsWith(".") ? trimmed.substring(0, trimmed.length() - 1) : trimmed;
    }
}
