package com.msp.fin.amortization;

import java.math.BigDecimal;
import java.util.List;

/**
 * Complete period-by-period loan amortization schedule with aggregated totals.
 */
public record AmortizationSchedule(
        BigDecimal principal,
        BigDecimal annualInterestRate,
        int termMonths,
        RepaymentMethod method,
        int scale,
        List<AmortizationInstallment> installments,
        BigDecimal totalPayment,
        BigDecimal totalPrincipal,
        BigDecimal totalInterest
) {
    public AmortizationSchedule {
        installments = List.copyOf(installments);
    }
}
