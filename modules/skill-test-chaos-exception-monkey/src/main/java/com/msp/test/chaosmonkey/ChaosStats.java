package com.msp.test.chaosmonkey;

/**
 * Immutable snapshot of {@link ChaosMonkey} invocation statistics.
 *
 * @param totalInvocations          total calls observed by the monkey (while enabled)
 * @param faultCount                number of calls where a chaos fault was injected
 * @param successCount              number of calls that passed without a chaos fault
 * @param totalInjectedLatencyMillis cumulative milliseconds of injected latency
 */
public record ChaosStats(
        long totalInvocations,
        long faultCount,
        long successCount,
        long totalInjectedLatencyMillis
) {

    /**
     * Returns the observed fault injection ratio in {@code [0.0, 1.0]}, or {@code 0.0} if no calls occurred.
     */
    public double actualFaultRate() {
        if (totalInvocations == 0) {
            return 0.0;
        }
        return (double) faultCount / totalInvocations;
    }
}
