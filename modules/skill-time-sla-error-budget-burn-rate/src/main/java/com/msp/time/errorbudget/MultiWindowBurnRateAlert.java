package com.msp.time.errorbudget;

import java.time.Duration;
import java.util.Optional;

/**
 * Result of a Google SRE multi-window burn-rate check.
 * Fires only when BOTH short-window and long-window burn rates meet or exceed {@code threshold}.
 */
public record MultiWindowBurnRateAlert(
        double shortWindowBurnRate,
        double longWindowBurnRate,
        double threshold,
        boolean firing,
        BurnRateSeverity severity,
        Optional<Duration> estimatedTimeToExhaustion
) {
}
