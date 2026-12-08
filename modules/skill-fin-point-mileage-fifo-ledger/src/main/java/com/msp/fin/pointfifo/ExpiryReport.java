package com.msp.fin.pointfifo;

import java.time.LocalDate;
import java.util.List;
import java.util.Objects;

/**
 * Summary of overdue point lots expired on a given cutoff date.
 */
public record ExpiryReport(
        LocalDate asOfDate,
        long expiredAmount,
        List<String> expiredLotIds,
        long remainingAvailableBalance
) {

    public ExpiryReport {
        Objects.requireNonNull(asOfDate, "asOfDate must not be null");
        Objects.requireNonNull(expiredLotIds, "expiredLotIds must not be null");
        expiredLotIds = List.copyOf(expiredLotIds);
    }
}
