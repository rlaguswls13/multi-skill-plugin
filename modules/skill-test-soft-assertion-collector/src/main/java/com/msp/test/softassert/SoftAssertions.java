package com.msp.test.softassert;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;

/**
 * Thread-safe soft assertion collector that records all check failures without aborting early,
 * throwing a single aggregated {@link MultipleAssertionError} when {@link #assertAll()} is invoked.
 */
public final class SoftAssertions {

    private final List<AssertionFailure> failures = new ArrayList<>();

    /**
     * Convenience entry point that creates a {@code SoftAssertions} instance, passes it to
     * {@code block}, and automatically invokes {@link #assertAll()} upon completion.
     */
    public static void assertSoftly(Consumer<SoftAssertions> block) {
        Objects.requireNonNull(block, "block must not be null");
        SoftAssertions softly = new SoftAssertions();
        block.accept(softly);
        softly.assertAll();
    }

    public SoftAssertions assertEquals(Object expected, Object actual) {
        return assertEquals(expected, actual, null);
    }

    public SoftAssertions assertEquals(Object expected, Object actual, String message) {
        if (!Objects.equals(expected, actual)) {
            String detail = "expected: <" + expected + "> but was: <" + actual + ">";
            record("assertEquals", prefix(message, detail), null);
        }
        return this;
    }

    public SoftAssertions assertNotEquals(Object unexpected, Object actual) {
        return assertNotEquals(unexpected, actual, null);
    }

    public SoftAssertions assertNotEquals(Object unexpected, Object actual, String message) {
        if (Objects.equals(unexpected, actual)) {
            String detail = "expected value not equal to: <" + unexpected + ">";
            record("assertNotEquals", prefix(message, detail), null);
        }
        return this;
    }

    public SoftAssertions assertTrue(boolean condition) {
        return assertTrue(condition, null);
    }

    public SoftAssertions assertTrue(boolean condition, String message) {
        if (!condition) {
            record("assertTrue", prefix(message, "expected: <true> but was: <false>"), null);
        }
        return this;
    }

    public SoftAssertions assertFalse(boolean condition) {
        return assertFalse(condition, null);
    }

    public SoftAssertions assertFalse(boolean condition, String message) {
        if (condition) {
            record("assertFalse", prefix(message, "expected: <false> but was: <true>"), null);
        }
        return this;
    }

    public SoftAssertions assertNotNull(Object actual) {
        return assertNotNull(actual, null);
    }

    public SoftAssertions assertNotNull(Object actual, String message) {
        if (actual == null) {
            record("assertNotNull", prefix(message, "expected non-null value but was <null>"), null);
        }
        return this;
    }

    public SoftAssertions assertNull(Object actual) {
        return assertNull(actual, null);
    }

    public SoftAssertions assertNull(Object actual, String message) {
        if (actual != null) {
            record("assertNull", prefix(message, "expected <null> but was: <" + actual + ">"), null);
        }
        return this;
    }

    /**
     * Asserts that executing {@code executable} throws an exception assignable to {@code expectedType}.
     * Does not abort on mismatch; returns the caught exception on match or {@code null} on failure.
     */
    public <T extends Throwable> T assertThrows(Class<T> expectedType, ThrowingRunnable executable) {
        return assertThrows(expectedType, executable, null);
    }

    /**
     * Asserts that executing {@code executable} throws an exception assignable to {@code expectedType},
     * attaching an optional custom message on failure.
     */
    public <T extends Throwable> T assertThrows(Class<T> expectedType, ThrowingRunnable executable, String message) {
        Objects.requireNonNull(expectedType, "expectedType must not be null");
        Objects.requireNonNull(executable, "executable must not be null");
        try {
            executable.run();
        } catch (Throwable actual) {
            if (expectedType.isInstance(actual)) {
                return expectedType.cast(actual);
            }
            String detail = "expected exception <" + expectedType.getName()
                    + "> but caught <" + actual.getClass().getName() + ">";
            record("assertThrows", prefix(message, detail), actual);
            return null;
        }
        String detail = "expected exception <" + expectedType.getName() + "> to be thrown, but nothing was thrown";
        record("assertThrows", prefix(message, detail), null);
        return null;
    }

    /**
     * Unconditionally records a custom failure message.
     */
    public SoftAssertions fail(String message) {
        record("fail", message == null ? "explicit failure" : message, null);
        return this;
    }

    /**
     * Throws {@link MultipleAssertionError} if one or more failures have been recorded.
     */
    public void assertAll() {
        List<AssertionFailure> snapshot = failures();
        if (!snapshot.isEmpty()) {
            throw new MultipleAssertionError(snapshot);
        }
    }

    /**
     * Returns an immutable snapshot of all recorded failures so far.
     */
    public synchronized List<AssertionFailure> failures() {
        return List.copyOf(failures);
    }

    public synchronized int failureCount() {
        return failures.size();
    }

    public synchronized boolean hasFailures() {
        return !failures.isEmpty();
    }

    public synchronized void clear() {
        failures.clear();
    }

    private synchronized void record(String label, String message, Throwable cause) {
        failures.add(new AssertionFailure(failures.size() + 1, label, message, cause));
    }

    private static String prefix(String message, String detail) {
        if (message == null || message.isBlank()) {
            return detail;
        }
        return message + " ==> " + detail;
    }
}
