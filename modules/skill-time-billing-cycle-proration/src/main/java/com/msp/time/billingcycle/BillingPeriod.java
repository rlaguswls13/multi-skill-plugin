package com.msp.time.billingcycle;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.Objects;

/**
 * Half-open billing period {@code [startDate, endDate)}.
 */
public record BillingPeriod(LocalDate startDate, LocalDate endDate) {

    public BillingPeriod {
        Objects.requireNonNull(startDate, "startDate must not be null");
        Objects.requireNonNull(endDate, "endDate must not be null");
        if (!startDate.isBefore(endDate)) {
            throw new IllegalArgumentException("startDate must be before endDate: " + startDate + " .. " + endDate);
        }
    }

    public long totalDays() {
        return ChronoUnit.DAYS.between(startDate, endDate);
    }

    public boolean contains(LocalDate date) {
        Objects.requireNonNull(date, "date must not be null");
        return !date.isBefore(startDate) && date.isBefore(endDate);
    }
}
