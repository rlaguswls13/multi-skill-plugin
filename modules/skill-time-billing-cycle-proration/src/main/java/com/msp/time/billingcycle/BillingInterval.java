package com.msp.time.billingcycle;

/**
 * Standard recurring subscription billing intervals.
 */
public enum BillingInterval {
    MONTHLY(1),
    QUARTERLY(3),
    SEMI_ANNUAL(6),
    ANNUAL(12);

    private final int months;

    BillingInterval(int months) {
        this.months = months;
    }

    public int months() {
        return months;
    }
}
