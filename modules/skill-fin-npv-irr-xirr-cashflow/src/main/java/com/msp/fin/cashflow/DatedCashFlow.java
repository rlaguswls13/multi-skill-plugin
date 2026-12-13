package com.msp.fin.cashflow;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Objects;

/**
 * Single cash flow occurring on a specific calendar date (negative = outflow, positive = inflow).
 */
public record DatedCashFlow(LocalDate date, BigDecimal amount) {
    public DatedCashFlow {
        Objects.requireNonNull(date, "date must not be null");
        Objects.requireNonNull(amount, "amount must not be null");
    }

    public static DatedCashFlow of(LocalDate date, String amount) {
        return new DatedCashFlow(date, new BigDecimal(amount));
    }
}
