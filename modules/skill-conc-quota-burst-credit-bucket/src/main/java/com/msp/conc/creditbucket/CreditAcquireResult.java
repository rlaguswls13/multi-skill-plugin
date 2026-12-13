package com.msp.conc.creditbucket;

/**
 * Outcome of an acquisition attempt against {@link QuotaBurstCreditBucket}.
 */
public enum CreditAcquireResult {
    /** Satisfied completely from baseline allowance without spending burst credits. */
    ACCEPTED_BASELINE,
    /** Satisfied by spending accumulated burst credits above the baseline allowance. */
    ACCEPTED_BURST_CREDIT,
    /** Rejected because credits are depleted (or burst rate cap exceeded). */
    REJECTED;

    public boolean isAccepted() {
        return this == ACCEPTED_BASELINE || this == ACCEPTED_BURST_CREDIT;
    }
}
