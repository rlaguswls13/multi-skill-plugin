package com.msp.fin.krsocialins;

/**
 * Employee and employer share (KRW) for a single social insurance category.
 */
public record InsuranceShare(long employee, long employer) {

    public InsuranceShare {
        if (employee < 0 || employer < 0) {
            throw new IllegalArgumentException(
                    "Shares must not be negative: employee=" + employee + ", employer=" + employer);
        }
    }

    public long total() {
        return employee + employer;
    }
}
