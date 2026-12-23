package com.msp.sql.timeoutbudget;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Objects;

/**
 * Computes remaining JDBC query timeout (in whole seconds, rounded up, bounded by a max cap)
 * from an end-to-end request deadline, throwing early if the deadline has already expired.
 */
public final class QueryTimeoutBudgetTracker {

    public static final class DeadlineExceededException extends RuntimeException {
        public DeadlineExceededException(String message) { super(message); }
    }

    private final Instant deadline;
    private final Duration reserveMargin;
    private final int maxQuerySeconds;
    private final Clock clock;

    public QueryTimeoutBudgetTracker(Instant deadline, Duration reserveMargin, int maxQuerySeconds, Clock clock) {
        this.deadline = Objects.requireNonNull(deadline, "deadline must not be null");
        this.reserveMargin = Objects.requireNonNull(reserveMargin, "reserveMargin must not be null");
        if (maxQuerySeconds < 1) {
            throw new IllegalArgumentException("maxQuerySeconds must be >= 1");
        }
        this.maxQuerySeconds = maxQuerySeconds;
        this.clock = Objects.requireNonNull(clock, "clock must not be null");
    }

    public Duration remainingBudget() {
        Duration rem = Duration.between(clock.instant(), deadline).minus(reserveMargin);
        return rem.isNegative() ? Duration.ZERO : rem;
    }

    public int nextJdbcTimeoutSeconds() {
        Duration rem = remainingBudget();
        if (rem.isZero() || rem.isNegative()) {
            throw new DeadlineExceededException("Request deadline budget exhausted before SQL execution");
        }
        long millis = rem.toMillis();
        int ceilSec = (int) Math.max(1L, (millis + 999L) / 1000L);
        return Math.min(ceilSec, maxQuerySeconds);
    }
}
