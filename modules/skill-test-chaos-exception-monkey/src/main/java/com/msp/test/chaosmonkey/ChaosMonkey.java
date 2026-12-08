package com.msp.test.chaosmonkey;

import java.time.Duration;
import java.util.Collections;
import java.util.HashSet;
import java.util.Objects;
import java.util.Random;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.LongFunction;
import java.util.function.Supplier;

/**
 * Thread-safe deterministic and probabilistic chaos fault &amp; latency injector for resilience testing.
 * <p>
 * Supports:
 * <ul>
 *   <li>Seedable probabilistic failure rate ({@code [0.0, 1.0]}) for reproducible CI runs</li>
 *   <li>Scheduled exact 1-based call numbers ({@code failOnCalls}) and periodic Nth-call failures ({@code failEveryNthCall})</li>
 *   <li>Fixed or bounded random latency injection</li>
 *   <li>Custom exception factory and live invocation statistics ({@link ChaosStats})</li>
 * </ul>
 */
public final class ChaosMonkey {

    private final Long seed;
    private final double failureRate;
    private final Set<Long> failOnCalls;
    private final long failEveryNthCall;
    private final long minLatencyMillis;
    private final long maxLatencyMillis;
    private final LongFunction<? extends RuntimeException> exceptionFactory;
    private final LatencySleeper sleeper;

    private final AtomicBoolean enabled;
    private final AtomicLong totalInvocations = new AtomicLong();
    private final AtomicLong faultCount = new AtomicLong();
    private final AtomicLong successCount = new AtomicLong();
    private final AtomicLong totalInjectedLatencyMillis = new AtomicLong();

    private final Object randomLock = new Object();
    private Random random;

    private ChaosMonkey(Builder builder) {
        this.seed = builder.seed;
        this.failureRate = builder.failureRate;
        this.failOnCalls = Collections.unmodifiableSet(new HashSet<>(builder.failOnCalls));
        this.failEveryNthCall = builder.failEveryNthCall;
        this.minLatencyMillis = builder.minLatencyMillis;
        this.maxLatencyMillis = builder.maxLatencyMillis;
        this.exceptionFactory = builder.exceptionFactory;
        this.sleeper = builder.sleeper;
        this.enabled = new AtomicBoolean(builder.enabled);
        this.random = builder.seed != null ? new Random(builder.seed) : new Random();
    }

    public static Builder builder() {
        return new Builder();
    }

    /**
     * Evaluates chaos rules for the current invocation. May inject latency and/or throw a fault exception.
     */
    public void maybeFault() {
        if (!enabled.get()) {
            return;
        }

        long callNumber = totalInvocations.incrementAndGet();
        injectLatencyIfConfigured();

        if (shouldFail(callNumber)) {
            faultCount.incrementAndGet();
            RuntimeException ex = exceptionFactory.apply(callNumber);
            throw ex != null ? ex : new ChaosException("Chaos fault injected on call #" + callNumber, callNumber);
        }

        successCount.incrementAndGet();
    }

    /**
     * Guards a {@link Supplier} with chaos fault &amp; latency injection.
     */
    public <T> T execute(Supplier<T> action) {
        Objects.requireNonNull(action, "action must not be null");
        maybeFault();
        return action.get();
    }

    /**
     * Guards a {@link Runnable} with chaos fault &amp; latency injection.
     */
    public void run(Runnable action) {
        Objects.requireNonNull(action, "action must not be null");
        maybeFault();
        action.run();
    }

    public void enable() {
        enabled.set(true);
    }

    public void disable() {
        enabled.set(false);
    }

    public boolean isEnabled() {
        return enabled.get();
    }

    /**
     * Returns an immutable snapshot of current invocation statistics.
     */
    public ChaosStats stats() {
        return new ChaosStats(
                totalInvocations.get(),
                faultCount.get(),
                successCount.get(),
                totalInjectedLatencyMillis.get()
        );
    }

    /**
     * Resets all invocation counters and re-initializes the PRNG to the configured seed (if seeded).
     */
    public void reset() {
        totalInvocations.set(0);
        faultCount.set(0);
        successCount.set(0);
        totalInjectedLatencyMillis.set(0);
        synchronized (randomLock) {
            this.random = seed != null ? new Random(seed) : new Random();
        }
    }

    private boolean shouldFail(long callNumber) {
        if (failOnCalls.contains(callNumber)) {
            return true;
        }
        if (failEveryNthCall > 0 && (callNumber % failEveryNthCall == 0)) {
            return true;
        }
        if (failureRate <= 0.0) {
            return false;
        }
        if (failureRate >= 1.0) {
            return true;
        }
        double roll;
        synchronized (randomLock) {
            roll = random.nextDouble();
        }
        return roll < failureRate;
    }

    private void injectLatencyIfConfigured() {
        if (maxLatencyMillis <= 0) {
            return;
        }
        long delayMillis;
        if (minLatencyMillis == maxLatencyMillis) {
            delayMillis = minLatencyMillis;
        } else {
            long bound = (maxLatencyMillis - minLatencyMillis) + 1;
            synchronized (randomLock) {
                delayMillis = minLatencyMillis + Math.floorMod(random.nextLong(), bound);
            }
        }
        if (delayMillis > 0) {
            try {
                sleeper.sleepMillis(delayMillis);
                totalInjectedLatencyMillis.addAndGet(delayMillis);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new ChaosException("Interrupted during chaos latency injection", totalInvocations.get());
            }
        }
    }

    public static final class Builder {
        private Long seed;
        private double failureRate = 0.0;
        private final Set<Long> failOnCalls = new HashSet<>();
        private long failEveryNthCall = 0;
        private long minLatencyMillis = 0;
        private long maxLatencyMillis = 0;
        private LongFunction<? extends RuntimeException> exceptionFactory =
                callNum -> new ChaosException("Chaos fault injected on call #" + callNum, callNum);
        private LatencySleeper sleeper = Thread::sleep;
        private boolean enabled = true;

        private Builder() {
        }

        public Builder seed(long seed) {
            this.seed = seed;
            return this;
        }

        public Builder failureRate(double failureRate) {
            if (Double.isNaN(failureRate) || failureRate < 0.0 || failureRate > 1.0) {
                throw new IllegalArgumentException("failureRate must be in [0.0, 1.0]: " + failureRate);
            }
            this.failureRate = failureRate;
            return this;
        }

        public Builder failOnCalls(long... callNumbers) {
            Objects.requireNonNull(callNumbers, "callNumbers must not be null");
            for (long n : callNumbers) {
                if (n <= 0) {
                    throw new IllegalArgumentException("Call number must be >= 1: " + n);
                }
                this.failOnCalls.add(n);
            }
            return this;
        }

        public Builder failEveryNthCall(long n) {
            if (n <= 0) {
                throw new IllegalArgumentException("failEveryNthCall must be >= 1: " + n);
            }
            this.failEveryNthCall = n;
            return this;
        }

        public Builder fixedLatency(Duration latency) {
            return latency(latency, latency);
        }

        public Builder latency(Duration minLatency, Duration maxLatency) {
            Objects.requireNonNull(minLatency, "minLatency must not be null");
            Objects.requireNonNull(maxLatency, "maxLatency must not be null");
            if (minLatency.isNegative() || maxLatency.isNegative()) {
                throw new IllegalArgumentException("Latency durations must be non-negative");
            }
            if (minLatency.compareTo(maxLatency) > 0) {
                throw new IllegalArgumentException("minLatency must not exceed maxLatency");
            }
            this.minLatencyMillis = minLatency.toMillis();
            this.maxLatencyMillis = maxLatency.toMillis();
            return this;
        }

        public Builder exceptionSupplier(Supplier<? extends RuntimeException> supplier) {
            Objects.requireNonNull(supplier, "supplier must not be null");
            this.exceptionFactory = ignored -> supplier.get();
            return this;
        }

        public Builder exceptionFactory(LongFunction<? extends RuntimeException> factory) {
            this.exceptionFactory = Objects.requireNonNull(factory, "factory must not be null");
            return this;
        }

        public Builder sleeper(LatencySleeper sleeper) {
            this.sleeper = Objects.requireNonNull(sleeper, "sleeper must not be null");
            return this;
        }

        public Builder enabled(boolean enabled) {
            this.enabled = enabled;
            return this;
        }

        public ChaosMonkey build() {
            return new ChaosMonkey(this);
        }
    }
}
