package com.msp.conc.chaosfault;

import java.util.Objects;
import java.util.Random;
import java.util.function.LongConsumer;
import java.util.function.Supplier;

/**
 * Pure Java 21 deterministic chaos latency and exception fault injector with injectable Random and delay hook.
 */
public final class ChaosFaultInjector {

    public static final class InjectedFaultException extends RuntimeException {
        public InjectedFaultException(String message) {
            super(message);
        }
    }

    private final double faultProbability;
    private final double latencyProbability;
    private final long maxDelayMillis;
    private final Random random;
    private final LongConsumer delayConsumer;

    public ChaosFaultInjector(
            double faultProbability,
            double latencyProbability,
            long maxDelayMillis,
            Random random,
            LongConsumer delayConsumer) {
        if (faultProbability < 0.0 || faultProbability > 1.0 || latencyProbability < 0.0 || latencyProbability > 1.0) {
            throw new IllegalArgumentException("Probabilities must be in [0, 1]");
        }
        if (maxDelayMillis < 0) {
            throw new IllegalArgumentException("maxDelayMillis must be >= 0");
        }
        this.faultProbability = faultProbability;
        this.latencyProbability = latencyProbability;
        this.maxDelayMillis = maxDelayMillis;
        this.random = Objects.requireNonNull(random, "random must not be null");
        this.delayConsumer = Objects.requireNonNull(delayConsumer, "delayConsumer must not be null");
    }

    public <T> T execute(Supplier<T> supplier) {
        Objects.requireNonNull(supplier, "supplier must not be null");
        if (random.nextDouble() < latencyProbability && maxDelayMillis > 0) {
            long delay = 1L + (Math.abs(random.nextLong()) % maxDelayMillis);
            delayConsumer.accept(delay);
        }
        if (random.nextDouble() < faultProbability) {
            throw new InjectedFaultException("Chaos fault injected");
        }
        return supplier.get();
    }
}
