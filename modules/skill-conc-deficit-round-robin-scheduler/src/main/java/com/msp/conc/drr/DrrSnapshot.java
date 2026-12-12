package com.msp.conc.drr;

/**
 * Telemetry snapshot of a {@link DeficitRoundRobinScheduler}.
 */
public record DrrSnapshot(
        int registeredFlows,
        int activeFlows,
        int totalPending,
        long totalEnqueued,
        long totalDispatched,
        long totalCostDispatched
) {
}
