package com.msp.fin.pointfifo;

import java.util.List;
import java.util.Objects;

/**
 * Audit result of a FIFO point/mileage deduction.
 */
public record DeductionResult(
        String transactionId,
        long requestedAmount,
        long deductedAmount,
        List<DeductionAllocation> allocations,
        long remainingBalance
) {

    public DeductionResult {
        if (transactionId == null || transactionId.isBlank()) {
            throw new IllegalArgumentException("transactionId must not be blank");
        }
        Objects.requireNonNull(allocations, "allocations must not be null");
        allocations = List.copyOf(allocations);
    }
}
