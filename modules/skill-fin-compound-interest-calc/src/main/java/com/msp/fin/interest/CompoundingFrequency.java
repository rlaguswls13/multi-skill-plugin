package com.msp.fin.interest;

/**
 * Supported compounding frequencies for interest calculations.
 */
public enum CompoundingFrequency {
    DAILY(365),
    WEEKLY(52),
    MONTHLY(12),
    QUARTERLY(4),
    SEMIANNUAL(2),
    ANNUAL(1),
    CONTINUOUS(0);

    private final int periodsPerYear;

    CompoundingFrequency(int periodsPerYear) {
        this.periodsPerYear = periodsPerYear;
    }

    /**
     * Returns the number of compounding periods per year, or {@code 0} for {@link #CONTINUOUS}.
     */
    public int periodsPerYear() {
        return periodsPerYear;
    }
}
