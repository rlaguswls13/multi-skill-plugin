package com.msp.fin.pointfifo;

import java.time.LocalDate;
import java.util.Objects;

/**
 * Immutable snapshot of an earned point/mileage lot with expiration tracking.
 */
public record PointLot(
        String lotId,
        long originalAmount,
        long remainingAmount,
        LocalDate earnedDate,
        LocalDate expiryDate,
        String memo
) {

    public PointLot {
        if (lotId == null || lotId.isBlank()) {
            throw new IllegalArgumentException("lotId must not be blank");
        }
        if (originalAmount <= 0) {
            throw new IllegalArgumentException("originalAmount must be strictly positive: " + originalAmount);
        }
        if (remainingAmount < 0 || remainingAmount > originalAmount) {
            throw new IllegalArgumentException(
                    "remainingAmount must be in [0, " + originalAmount + "]: " + remainingAmount);
        }
        Objects.requireNonNull(earnedDate, "earnedDate must not be null");
        Objects.requireNonNull(expiryDate, "expiryDate must not be null");
        if (expiryDate.isBefore(earnedDate)) {
            throw new IllegalArgumentException(
                    "expiryDate (" + expiryDate + ") must not be before earnedDate (" + earnedDate + ")");
        }
        lotId = lotId.trim();
        memo = memo == null ? "" : memo.trim();
    }

    public boolean isExpiredAsOf(LocalDate asOfDate) {
        Objects.requireNonNull(asOfDate, "asOfDate must not be null");
        return expiryDate.isBefore(asOfDate);
    }

    public PointLot withRemainingAmount(long newRemaining) {
        return new PointLot(lotId, originalAmount, newRemaining, earnedDate, expiryDate, memo);
    }
}
