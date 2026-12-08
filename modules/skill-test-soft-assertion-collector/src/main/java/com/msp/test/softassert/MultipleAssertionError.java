package com.msp.test.softassert;

import java.util.List;
import java.util.Objects;

/**
 * Aggregated {@link AssertionError} thrown by {@link SoftAssertions#assertAll()} when one or more
 * soft assertions failed.
 */
public final class MultipleAssertionError extends AssertionError {

    private final List<AssertionFailure> failures;

    public MultipleAssertionError(List<AssertionFailure> failures) {
        super(buildMessage(failures));
        this.failures = List.copyOf(failures);
        for (AssertionFailure failure : this.failures) {
            if (failure.cause() != null) {
                addSuppressed(failure.cause());
            }
        }
    }

    public List<AssertionFailure> getFailures() {
        return failures;
    }

    public int getFailureCount() {
        return failures.size();
    }

    private static String buildMessage(List<AssertionFailure> failures) {
        Objects.requireNonNull(failures, "failures must not be null");
        StringBuilder sb = new StringBuilder();
        sb.append("Multiple soft assertions failed (")
                .append(failures.size())
                .append(failures.size() == 1 ? " failure" : " failures")
                .append("):");
        for (AssertionFailure failure : failures) {
            sb.append(System.lineSeparator()).append(failure.formatted());
        }
        return sb.toString();
    }
}
