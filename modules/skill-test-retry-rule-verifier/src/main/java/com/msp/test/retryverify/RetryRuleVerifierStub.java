package com.msp.test.retryverify;

import java.util.Objects;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.IntFunction;
import java.util.function.Supplier;

/**
 * Deterministic counting stub that fails the first {@code failCount} calls and succeeds thereafter,
 * making retry/backoff policy unit tests completely deterministic.
 */
public final class RetryRuleVerifierStub<T> implements Supplier<T> {

    private final int failCount;
    private final IntFunction<? extends RuntimeException> exceptionFactory;
    private final Supplier<T> successSupplier;
    private final AtomicInteger attempts = new AtomicInteger();

    public RetryRuleVerifierStub(
            int failCount,
            IntFunction<? extends RuntimeException> exceptionFactory,
            Supplier<T> successSupplier) {
        if (failCount < 0) {
            throw new IllegalArgumentException("failCount must be >= 0");
        }
        this.failCount = failCount;
        this.exceptionFactory = Objects.requireNonNull(exceptionFactory, "exceptionFactory must not be null");
        this.successSupplier = Objects.requireNonNull(successSupplier, "successSupplier must not be null");
    }

    public static <T> RetryRuleVerifierStub<T> failTimesThenReturn(int failCount, T value) {
        return new RetryRuleVerifierStub<>(
                failCount,
                attempt -> new IllegalStateException("Transient failure on attempt #" + attempt),
                () -> value);
    }

    @Override
    public T get() {
        int current = attempts.incrementAndGet();
        if (current <= failCount) {
            throw exceptionFactory.apply(current);
        }
        return successSupplier.get();
    }

    public int attempts() {
        return attempts.get();
    }

    public void reset() {
        attempts.set(0);
    }
}
