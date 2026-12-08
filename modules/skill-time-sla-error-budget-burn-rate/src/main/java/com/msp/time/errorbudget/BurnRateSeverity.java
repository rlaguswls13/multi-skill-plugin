package com.msp.time.errorbudget;

/**
 * Alert severity levels aligned with Google SRE multi-window burn-rate alerting.
 */
public enum BurnRateSeverity {
    OK,
    TICKET,
    WARNING,
    CRITICAL
}
