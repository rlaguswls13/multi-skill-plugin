package com.msp.test.awaitility;

import java.time.Duration;
import java.util.Objects;
import java.util.concurrent.Callable;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.LongSupplier;

/**
 * Fluent async polling &amp; backoff assertion utility (Pure Java 21, zero dependencies).
 */
public final class AwaitilityGuard {

    public static final class ConditionTimeoutException extends AssertionError {
        private final int attempts;
        private final Duration elapsed;

        public ConditionTimeoutException(String message, int attempts, Duration elapsed, Throwable cause) {
            super(message, cause);
            this.attempts = attempts;
            this.elapsed = elapsed;
        }

        public int attempts() {
            return attempts;
        }

        public Duration elapsed() {
            return elapsed;
        }
    }

    private Duration timeout = Duration.ofSeconds(5);
    private Duration pollDelay = Duration.ZERO;
    private Duration pollInterval = Duration.ofMillis(20);
    private double backoffMultiplier = 1.0;
    private Duration maxPollInterval = Duration.ofSeconds(1);
    private String alias = "condition";
    private LongSupplier nanoClock = System::nanoTime;
    private Consumer<Duration> sleeper = d -> {
        try {
            Thread.sleep(d.toMillis());
        } catch (InterruptedException ie) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Await interrupted", ie);
        }
    };

    private AwaitilityGuard() {
    }

    public static AwaitilityGuard await() {
        return new AwaitilityGuard();
    }

    public static AwaitilityGuard await(String alias) {
        return new AwaitilityGuard().alias(alias);
    }

    public AwaitilityGuard alias(String alias) {
        this.alias = Objects.requireNonNull(alias, "alias");
        return this;
    }

    public AwaitilityGuard atMost(Duration timeout) {
        Objects.requireNonNull(timeout, "timeout");
        if (timeout.isNegative()) throw new IllegalArgumentException("timeout must be >= 0");
        this.timeout = timeout;
        return this;
    }

    public AwaitilityGuard pollDelay(Duration pollDelay) {
        this.pollDelay = Objects.requireNonNull(pollDelay, "pollDelay");
        return this;
    }

    public AwaitilityGuard pollInterval(Duration pollInterval) {
        Objects.requireNonNull(pollInterval, "pollInterval");
        if (pollInterval.isNegative()) throw new IllegalArgumentException("pollInterval must be >= 0");
        this.pollInterval = pollInterval;
        return this;
    }

    public AwaitilityGuard withBackoff(double multiplier, Duration maxInterval) {
        if (multiplier < 1.0) throw new IllegalArgumentException("multiplier must be >= 1.0");
        this.backoffMultiplier = multiplier;
        this.maxPollInterval = Objects.requireNonNull(maxInterval, "maxInterval");
        return this;
    }

    public AwaitilityGuard withClockAndSleeper(LongSupplier nanoClock, Consumer<Duration> sleeper) {
        this.nanoClock = Objects.requireNonNull(nanoClock, "nanoClock");
        this.sleeper = Objects.requireNonNull(sleeper, "sleeper");
        return this;
    }

    public void until(BooleanSupplier condition) {
        Objects.requireNonNull(condition, "condition");
        untilAsserted(() -> {
            if (!condition.getAsBoolean()) {
                throw new AssertionError("Condition returned false");
            }
        });
    }

    public <T> T untilNotNull(Callable<T> supplier) {
        Objects.requireNonNull(supplier, "supplier");
        final Object[] holder = new Object[1];
        untilAsserted(() -> {
            try {
                T value = supplier.call();
                if (value == null) {
                    throw new AssertionError("Supplied value was null");
                }
                holder[0] = value;
            } catch (AssertionError ae) {
                throw ae;
            } catch (Exception e) {
                throw new AssertionError("Supplier threw " + e.getClass().getSimpleName() + ": " + e.getMessage(), e);
            }
        });
        @SuppressWarnings("unchecked")
        T result = (T) holder[0];
        return result;
    }

    public void untilAsserted(Runnable assertion) {
        Objects.requireNonNull(assertion, "assertion");
        long startNanos = nanoClock.getAsLong();
        long deadlineNanos = startNanos + timeout.toNanos();
        if (!pollDelay.isZero() && !pollDelay.isNegative()) {
            sleeper.accept(pollDelay);
        }

        int attempts = 0;
        long currentSleepNanos = pollInterval.toNanos();
        long maxSleepNanos = Math.max(currentSleepNanos, maxPollInterval.toNanos());
        Throwable lastFailure = null;

        while (true) {
            attempts++;
            try {
                assertion.run();
                return;
            } catch (Throwable t) {
                lastFailure = t;
            }

            long now = nanoClock.getAsLong();
            if (now >= deadlineNanos) {
                Duration elapsed = Duration.ofNanos(Math.max(0L, now - startNanos));
                throw new ConditionTimeoutException(
                        "Condition [" + alias + "] not met within " + timeout.toMillis()
                                + "ms after " + attempts + " attempts",
                        attempts, elapsed, lastFailure);
            }

            long remaining = deadlineNanos - now;
            long sleepNanos = Math.min(currentSleepNanos, remaining);
            if (sleepNanos > 0) {
                sleeper.accept(Duration.ofNanos(sleepNanos));
            }
            if (backoffMultiplier > 1.0 && currentSleepNanos > 0) {
                currentSleepNanos = Math.min(maxSleepNanos, (long) Math.ceil(currentSleepNanos * backoffMultiplier));
            }
        }
    }
}
