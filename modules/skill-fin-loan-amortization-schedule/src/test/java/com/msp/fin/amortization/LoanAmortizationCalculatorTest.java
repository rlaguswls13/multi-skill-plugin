package com.msp.fin.amortization;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LoanAmortizationCalculatorTest {

    @Test
    void equalInstallmentScheduleClosesToExactZero() {
        AmortizationSchedule schedule = LoanAmortizationCalculator.generate(
                new BigDecimal("10000000"),
                new BigDecimal("0.06"),
                12,
                RepaymentMethod.EQUAL_INSTALLMENT,
                0,
                RoundingMode.HALF_UP,
                LocalDate.of(2026, 1, 25)
        );

        assertEquals(12, schedule.installments().size());
        // Monthly payment for 10,000,000 at 6% over 12 months is ~860,664 KRW
        assertEquals(new BigDecimal("860664"), schedule.installments().get(0).scheduledPayment());
        assertEquals(LocalDate.of(2026, 1, 25), schedule.installments().get(0).paymentDate());
        assertEquals(LocalDate.of(2026, 12, 25), schedule.installments().get(11).paymentDate());

        // Exact zero ending balance & sum of principal == original principal
        assertEquals(0, BigDecimal.ZERO.compareTo(schedule.installments().get(11).endingBalance()));
        assertEquals(0, new BigDecimal("10000000").compareTo(schedule.totalPrincipal()));
        assertEquals(0, schedule.totalPrincipal().add(schedule.totalInterest()).compareTo(schedule.totalPayment()));
    }

    @Test
    void equalPrincipalScheduleHasDecliningInterestAndExactZeroEnding() {
        AmortizationSchedule schedule = LoanAmortizationCalculator.generate(
                new BigDecimal("10000.00"),
                new BigDecimal("0.12"),
                10,
                RepaymentMethod.EQUAL_PRINCIPAL,
                2
        );

        assertEquals(10, schedule.installments().size());
        // First period: principal=1000.00, interest=100.00 (1% of 10000), payment=1100.00
        assertEquals(new BigDecimal("1000.00"), schedule.installments().get(0).principalPayment());
        assertEquals(new BigDecimal("100.00"), schedule.installments().get(0).interestPayment());
        assertEquals(new BigDecimal("1100.00"), schedule.installments().get(0).scheduledPayment());

        // Last period: principal=1000.00, interest=10.00, ending=0.00
        AmortizationInstallment last = schedule.installments().get(9);
        assertEquals(new BigDecimal("10.00"), last.interestPayment());
        assertEquals(new BigDecimal("0.00"), last.endingBalance());
        assertEquals(new BigDecimal("550.00"), schedule.totalInterest());
        assertEquals(new BigDecimal("10000.00"), schedule.totalPrincipal());
    }

    @Test
    void bulletLoanPaysInterestOnlyUntilMaturity() {
        AmortizationSchedule schedule = LoanAmortizationCalculator.generate(
                new BigDecimal("12000000"),
                new BigDecimal("0.05"),
                6,
                RepaymentMethod.BULLET,
                0
        );

        // Monthly interest = 12,000,000 * 0.05 / 12 = 50,000
        for (int i = 0; i < 5; i++) {
            AmortizationInstallment row = schedule.installments().get(i);
            assertEquals(BigDecimal.ZERO, row.principalPayment());
            assertEquals(new BigDecimal("50000"), row.interestPayment());
            assertEquals(new BigDecimal("12000000"), row.endingBalance());
        }
        AmortizationInstallment maturity = schedule.installments().get(5);
        assertEquals(new BigDecimal("12000000"), maturity.principalPayment());
        assertEquals(new BigDecimal("50000"), maturity.interestPayment());
        assertEquals(new BigDecimal("12050000"), maturity.scheduledPayment());
        assertEquals(BigDecimal.ZERO, maturity.endingBalance());
        assertEquals(new BigDecimal("300000"), schedule.totalInterest());
    }

    @Test
    void handlesZeroInterestRateAndPennyAdjustmentForNonDivisiblePrincipal() {
        // 100.00 / 3 = 33.33, 33.33, 33.34 (final penny adjustment)
        AmortizationSchedule schedule = LoanAmortizationCalculator.generate(
                new BigDecimal("100.00"),
                BigDecimal.ZERO,
                3,
                RepaymentMethod.EQUAL_INSTALLMENT,
                2
        );

        assertEquals(new BigDecimal("33.33"), schedule.installments().get(0).principalPayment());
        assertEquals(new BigDecimal("33.33"), schedule.installments().get(1).principalPayment());
        assertEquals(new BigDecimal("33.34"), schedule.installments().get(2).principalPayment());
        assertEquals(new BigDecimal("0.00"), schedule.installments().get(2).endingBalance());
        assertEquals(new BigDecimal("0.00"), schedule.totalInterest());
        assertEquals(new BigDecimal("100.00"), schedule.totalPrincipal());
    }

    @Test
    void equalPrincipalCostsLessTotalInterestThanEqualInstallmentAndBullet() {
        BigDecimal principal = new BigDecimal("50000000");
        BigDecimal rate = new BigDecimal("0.048");
        int months = 24;

        AmortizationSchedule equalPrincipal = LoanAmortizationCalculator.generate(
                principal, rate, months, RepaymentMethod.EQUAL_PRINCIPAL, 0);
        AmortizationSchedule equalInstallment = LoanAmortizationCalculator.generate(
                principal, rate, months, RepaymentMethod.EQUAL_INSTALLMENT, 0);
        AmortizationSchedule bullet = LoanAmortizationCalculator.generate(
                principal, rate, months, RepaymentMethod.BULLET, 0);

        assertTrue(equalPrincipal.totalInterest().compareTo(equalInstallment.totalInterest()) < 0);
        assertTrue(equalInstallment.totalInterest().compareTo(bullet.totalInterest()) < 0);
    }

    @Test
    void rejectsInvalidLoanInputs() {
        assertThrows(IllegalArgumentException.class, () -> LoanAmortizationCalculator.generate(
                BigDecimal.ZERO, new BigDecimal("0.05"), 12, RepaymentMethod.EQUAL_INSTALLMENT, 2));
        assertThrows(IllegalArgumentException.class, () -> LoanAmortizationCalculator.generate(
                new BigDecimal("1000"), new BigDecimal("-0.01"), 12, RepaymentMethod.EQUAL_INSTALLMENT, 2));
        assertThrows(IllegalArgumentException.class, () -> LoanAmortizationCalculator.generate(
                new BigDecimal("1000"), new BigDecimal("0.05"), 0, RepaymentMethod.BULLET, 2));
    }
}
