package com.msp.conc.wfq;

/**
 * Telemetry snapshot of a {@link WeightedFairQueueScheduler}.
 */
public record WfqSnapshot(
        int registeredFlows,
        int activeFlows,
        int totalPending,
        double virtualTime,
        long totalEnqueued,
        long totalDispatched
) {
}
