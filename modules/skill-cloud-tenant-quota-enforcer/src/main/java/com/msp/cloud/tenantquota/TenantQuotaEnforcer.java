package com.msp.cloud.tenantquota;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Multi-tenant quota enforcer governing per-tenant concurrent in-flight requests,
 * storage byte capacity, and UTC daily API call quotas (Pure Java 21).
 */
public final class TenantQuotaEnforcer {

    public record QuotaPolicy(int maxConcurrentRequests, long maxStorageBytes, long maxDailyApiCalls) {
        public QuotaPolicy {
            if (maxConcurrentRequests < 0) throw new IllegalArgumentException("maxConcurrentRequests must be >= 0");
            if (maxStorageBytes < 0) throw new IllegalArgumentException("maxStorageBytes must be >= 0");
            if (maxDailyApiCalls < 0) throw new IllegalArgumentException("maxDailyApiCalls must be >= 0");
        }
    }

    public record TenantUsageSnapshot(String tenantId, int activeRequests, long usedStorageBytes,
                                      long dailyApiCalls, LocalDate utcDay, QuotaPolicy policy) {
    }

    public interface RequestPermit extends AutoCloseable {
        @Override
        void close();
    }

    private static final class TenantState {
        int activeRequests;
        long usedStorageBytes;
        long dailyApiCalls;
        LocalDate currentDay;

        TenantState(LocalDate day) {
            this.currentDay = day;
        }
    }

    private final Clock clock;
    private final QuotaPolicy defaultPolicy;
    private final Map<String, QuotaPolicy> tenantPolicies = new ConcurrentHashMap<>();
    private final Map<String, TenantState> states = new ConcurrentHashMap<>();

    public TenantQuotaEnforcer(QuotaPolicy defaultPolicy) {
        this(defaultPolicy, Clock.systemUTC());
    }

    public TenantQuotaEnforcer(QuotaPolicy defaultPolicy, Clock clock) {
        this.defaultPolicy = Objects.requireNonNull(defaultPolicy, "defaultPolicy");
        this.clock = Objects.requireNonNull(clock, "clock");
    }

    public void setPolicy(String tenantId, QuotaPolicy policy) {
        tenantPolicies.put(Objects.requireNonNull(tenantId, "tenantId"), Objects.requireNonNull(policy, "policy"));
    }

    public QuotaPolicy policyFor(String tenantId) {
        return tenantPolicies.getOrDefault(Objects.requireNonNull(tenantId, "tenantId"), defaultPolicy);
    }

    public Optional<RequestPermit> tryAcquireRequest(String tenantId) {
        Objects.requireNonNull(tenantId, "tenantId");
        QuotaPolicy policy = policyFor(tenantId);
        LocalDate today = todayUtc();
        TenantState state = states.computeIfAbsent(tenantId, k -> new TenantState(today));

        synchronized (state) {
            rolloverIfNeeded(state, today);
            if (state.activeRequests >= policy.maxConcurrentRequests()) {
                return Optional.empty();
            }
            if (state.dailyApiCalls >= policy.maxDailyApiCalls()) {
                return Optional.empty();
            }
            state.activeRequests++;
            state.dailyApiCalls++;
        }

        AtomicBoolean released = new AtomicBoolean(false);
        return Optional.of(() -> {
            if (released.compareAndSet(false, true)) {
                synchronized (state) {
                    state.activeRequests = Math.max(0, state.activeRequests - 1);
                }
            }
        });
    }

    public boolean tryAllocateStorage(String tenantId, long bytes) {
        if (bytes < 0) throw new IllegalArgumentException("bytes must be >= 0");
        QuotaPolicy policy = policyFor(tenantId);
        TenantState state = states.computeIfAbsent(tenantId, k -> new TenantState(todayUtc()));
        synchronized (state) {
            if (state.usedStorageBytes + bytes > policy.maxStorageBytes()) {
                return false;
            }
            state.usedStorageBytes += bytes;
            return true;
        }
    }

    public void releaseStorage(String tenantId, long bytes) {
        if (bytes < 0) throw new IllegalArgumentException("bytes must be >= 0");
        TenantState state = states.get(Objects.requireNonNull(tenantId, "tenantId"));
        if (state == null) return;
        synchronized (state) {
            state.usedStorageBytes = Math.max(0L, state.usedStorageBytes - bytes);
        }
    }

    public TenantUsageSnapshot usageSnapshot(String tenantId) {
        Objects.requireNonNull(tenantId, "tenantId");
        QuotaPolicy policy = policyFor(tenantId);
        LocalDate today = todayUtc();
        TenantState state = states.computeIfAbsent(tenantId, k -> new TenantState(today));
        synchronized (state) {
            rolloverIfNeeded(state, today);
            return new TenantUsageSnapshot(tenantId, state.activeRequests, state.usedStorageBytes,
                    state.dailyApiCalls, state.currentDay, policy);
        }
    }

    private LocalDate todayUtc() {
        return clock.instant().atZone(ZoneOffset.UTC).toLocalDate();
    }

    private static void rolloverIfNeeded(TenantState state, LocalDate today) {
        if (!today.equals(state.currentDay)) {
            state.currentDay = today;
            state.dailyApiCalls = 0;
        }
    }
}
