package com.msp.time.slatimer;

import java.time.Duration;
import java.time.ZonedDateTime;

/**
 * Result of evaluating an SLA target against a start timestamp and current evaluation time.
 */
public record SlaBreachStatus(
        boolean breached,
        Duration elapsedBusinessTime,
        Duration remainingBusinessTime,
        Duration overdueBusinessTime,
        ZonedDateTime deadline
) {
}
