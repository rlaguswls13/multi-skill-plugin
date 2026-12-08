package com.msp.time.errorbudget;

import java.time.Duration;

/**
 * Snapshot of time-based SLO error budget consumption over a compliance window.
 */
public record ErrorBudgetReport(
        double sloTargetPercent,
        Duration window,
        Duration allowedDowntime,
        Duration consumedDowntime,
        Duration remainingDowntime,
        double consumedPercent,
        double remainingBudgetPercent,
        boolean exhausted
) {
}
