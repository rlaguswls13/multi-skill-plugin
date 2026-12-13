package com.msp.fin.amortization;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Single period row of a loan amortization schedule.
 */
public record AmortizationInstallment(
        int period,
        LocalDate paymentDate,
        BigDecimal beginningBalance,
        BigDecimal scheduledPayment,
        BigDecimal principalPayment,
        BigDecimal interestPayment,
        BigDecimal endingBalance
) {
}
