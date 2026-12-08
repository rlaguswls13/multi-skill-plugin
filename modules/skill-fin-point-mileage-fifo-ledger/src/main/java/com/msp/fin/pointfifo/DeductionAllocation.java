package com.msp.fin.pointfifo;

import java.time.LocalDate;
import java.util.Objects;

/**
 * Portion of a point deduction drawn from a specific {@link PointLot}.
 */
public record DeductionAllocation(String lotId, long deductedAmount, LocalDate expiryDate) {

    public DeductionAllocation {
        if (lotId == null || lotId.isBlank()) {
            throw new IllegalArgumentException("lotId must not be blank");
        }
        if (deductedAmount <= 0) {
            throw new IllegalArgumentException("deductedAmount must be strictly positive: " + deductedAmount);
        }
        Objects.requireNonNull(expiryDate, "expiryDate must not be null");
    }
}
