package com.msp.test.softassert;

/**
 * Functional interface for code blocks that may throw any {@link Throwable}, used by
 * {@link SoftAssertions#assertThrows(Class, ThrowingRunnable)}.
 */
@FunctionalInterface
public interface ThrowingRunnable {
    void run() throws Throwable;
}
