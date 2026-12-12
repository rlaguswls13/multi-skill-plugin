package com.msp.conc.littlelaw;

/**
 * Immutable capacity sizing estimate derived from Little's Law ({@code L = lambda * W}).
 *
 * @param arrivalRatePerSecond       observed or input arrival rate ({@code lambda}, requests/sec)
 * @param averageLatencySeconds      observed or input average residence time ({@code W}, seconds)
 * @param meanConcurrency            theoretical mean concurrency ({@code L = lambda * W})
 * @param headroomFactor             safety headroom multiplier (&gt;= 1.0)
 * @param targetUtilization          target worker utilization in (0.0, 1.0]
 * @param recommendedConcurrency     recommended concurrency limit ({@code ceil(L * headroomFactor)})
 * @param recommendedThreadPoolSize  recommended thread-pool size ({@code ceil(L * headroomFactor / targetUtilization)})
 * @param recommendedQueueCapacity   recommended queue buffer size for the configured burst window
 */
public record CapacityEstimate(
        double arrivalRatePerSecond,
        double averageLatencySeconds,
        double meanConcurrency,
        double headroomFactor,
        double targetUtilization,
        int recommendedConcurrency,
        int recommendedThreadPoolSize,
        int recommendedQueueCapacity
) {
}
