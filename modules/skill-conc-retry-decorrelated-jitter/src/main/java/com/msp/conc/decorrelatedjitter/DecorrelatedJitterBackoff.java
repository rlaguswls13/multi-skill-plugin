package com.msp.conc.decorrelatedjitter;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Random;
import java.util.random.RandomGenerator;

/**
 * AWS Decorrelated Jitter backoff calculator with Full and Equal jitter comparison modes.
 *
 * <p>Accepts a seedable {@link RandomGenerator} for deterministic testing.
 */
public final class DecorrelatedJitterBackoff {

    private final BackoffConfig config;
    private final RandomGenerator random;

    public DecorrelatedJitterBackoff(BackoffConfig config) {
        this(config, new Random());
    }

    public DecorrelatedJitterBackoff(BackoffConfig config, long seed) {
        this(config, new Random(seed));
    }

    public DecorrelatedJitterBackoff(BackoffConfig config, RandomGenerator random) {
        this.config = Objects.requireNonNull(config, "config must not be null");
        this.random = Objects.requireNonNull(random, "random must not be null");
    }

    public BackoffConfig config() {
        return config;
    }

    /**
     * Computes one decorrelated jitter step:
     * {@code sleep = min(cap, random_between(base, prev * multiplier))}.
     *
     * @param previousDelayMillis previous sleep delay in milliseconds (values &lt; base are clamped to base)
     * @return next sleep delay in milliseconds within {@code [baseDelayMillis, maxDelayMillis]}
     */
    public long nextDecorrelatedDelayMillis(long previousDelayMillis) {
        if (previousDelayMillis < 0L) {
            throw new IllegalArgumentException("previousDelayMillis must be >= 0, got: " + previousDelayMillis);
        }
        long base = config.baseDelayMillis();
        long cap = config.maxDelayMillis();
        long effectivePrev = Math.max(base, Math.min(cap, previousDelayMillis));
        long upper = safeMultiplyToLong(effectivePrev, config.multiplier());
        if (upper < base) {
            upper = base;
        }
        long sampled = randomBetweenInclusive(base, upper);
        return Math.min(cap, sampled);
    }

    /**
     * Computes the backoff delay for a 0-indexed attempt using {@link JitterStrategy#FULL}
     * or {@link JitterStrategy#EQUAL}.
     *
     * @param attempt 0-indexed retry attempt (must be &gt;= 0)
     * @return delay in milliseconds
     */
    public long delayForAttemptMillis(int attempt) {
        if (attempt < 0) {
            throw new IllegalArgumentException("attempt must be >= 0, got: " + attempt);
        }
        long expCap = exponentialCapMillis(attempt);
        return switch (config.strategy()) {
            case FULL -> randomBetweenInclusive(0L, expCap);
            case EQUAL -> {
                long half = expCap / 2L;
                long remainder = expCap - half;
                yield half + randomBetweenInclusive(0L, remainder);
            }
            case DECORRELATED -> {
                long prev = config.baseDelayMillis();
                long current = prev;
                for (int i = 0; i <= attempt; i++) {
                    current = nextDecorrelatedDelayMillis(prev);
                    prev = current;
                }
                yield current;
            }
        };
    }

    /**
     * Creates a stateful retry session tracking {@code attempt} and {@code previousDelayMillis}.
     */
    public BackoffSession newSession() {
        return new BackoffSession();
    }

    /**
     * Previews {@code attempts} sequential backoff delays in milliseconds.
     */
    public List<Long> previewScheduleMillis(int attempts) {
        if (attempts < 0) {
            throw new IllegalArgumentException("attempts must be >= 0, got: " + attempts);
        }
        BackoffSession session = newSession();
        List<Long> schedule = new ArrayList<>(attempts);
        for (int i = 0; i < attempts; i++) {
            schedule.add(session.nextDelayMillis());
        }
        return List.copyOf(schedule);
    }

    private long exponentialCapMillis(int attempt) {
        long base = config.baseDelayMillis();
        long cap = config.maxDelayMillis();
        if (attempt >= 62) {
            return cap;
        }
        long shift = 1L << attempt;
        if (base > cap / shift) {
            return cap;
        }
        return Math.min(cap, base * shift);
    }

    private long randomBetweenInclusive(long minInclusive, long maxInclusive) {
        if (maxInclusive <= minInclusive) {
            return minInclusive;
        }
        long span = maxInclusive - minInclusive;
        if (span < 0L || span == Long.MAX_VALUE) {
            // Span exceeds signed Long.MAX_VALUE; sample via double ratio safely
            double fraction = random.nextDouble();
            long offset = (long) Math.floor(fraction * (double) Long.MAX_VALUE);
            return minInclusive + Math.min(offset, Long.MAX_VALUE - minInclusive);
        }
        return minInclusive + random.nextLong(span + 1L);
    }

    private static long safeMultiplyToLong(long value, double multiplier) {
        double product = (double) value * multiplier;
        if (product >= (double) Long.MAX_VALUE) {
            return Long.MAX_VALUE;
        }
        return Math.max(value, Math.round(product));
    }

    /**
     * Stateful backoff session for an individual retry loop.
     */
    public final class BackoffSession {
        private int attempt;
        private long previousDelayMillis;

        private BackoffSession() {
            reset();
        }

        public long nextDelayMillis() {
            long delay = switch (config.strategy()) {
                case DECORRELATED -> {
                    long next = nextDecorrelatedDelayMillis(previousDelayMillis);
                    previousDelayMillis = next;
                    yield next;
                }
                case FULL, EQUAL -> delayForAttemptMillis(attempt);
            };
            attempt++;
            return delay;
        }

        public Duration nextDelay() {
            return Duration.ofMillis(nextDelayMillis());
        }

        public int attempt() {
            return attempt;
        }

        public long previousDelayMillis() {
            return previousDelayMillis;
        }

        public void reset() {
            this.attempt = 0;
            this.previousDelayMillis = config.baseDelayMillis();
        }
    }
}
