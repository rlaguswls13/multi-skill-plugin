package com.msp.fin.interest;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.math.RoundingMode;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CompoundInterestCalculatorTest {

    @Test
    void simpleInterestCalculation() {
        InterestResult res = CompoundInterestCalculator.simpleInterest(
                new BigDecimal("1000000"),
                new BigDecimal("0.05"),
                new BigDecimal("3"),
                0,
                RoundingMode.HALF_UP
        );

        assertEquals(new BigDecimal("1000000"), res.principal());
        assertEquals(new BigDecimal("150000"), res.totalInterest());
        assertEquals(new BigDecimal("1150000"), res.futureValue());
        assertNull(res.frequency());
    }

    @Test
    void compoundInterestMonthlyVsDailyVsContinuous() {
        BigDecimal principal = new BigDecimal("10000.00");
        BigDecimal rate = new BigDecimal("0.06");
        BigDecimal years = new BigDecimal("5");

        InterestResult monthly = CompoundInterestCalculator.compoundInterest(
                principal, rate, years, CompoundingFrequency.MONTHLY, 2, RoundingMode.HALF_UP);
        InterestResult daily = CompoundInterestCalculator.compoundInterest(
                principal, rate, years, CompoundingFrequency.DAILY, 2, RoundingMode.HALF_UP);
        InterestResult continuous = CompoundInterestCalculator.compoundInterest(
                principal, rate, years, CompoundingFrequency.CONTINUOUS, 2, RoundingMode.HALF_UP);

        // 10000 * (1 + 0.06/12)^60 = 13488.5015... -> 13488.50
        assertEquals(new BigDecimal("13488.50"), monthly.futureValue());
        assertEquals(new BigDecimal("3488.50"), monthly.totalInterest());
        // 10000 * (1 + 0.06/365)^1825 = 13498.2564... -> 13498.26
        assertEquals(new BigDecimal("13498.26"), daily.futureValue());
        // 10000 * e^(0.30) = 13498.5880... -> 13498.59
        assertEquals(new BigDecimal("13498.59"), continuous.futureValue());
        assertTrue(continuous.futureValue().compareTo(daily.futureValue()) > 0);
        assertTrue(daily.futureValue().compareTo(monthly.futureValue()) > 0);
    }

    @Test
    void effectiveAnnualRateMatchesStandardFinancialFormulas() {
        BigDecimal earMonthly = CompoundInterestCalculator.effectiveAnnualRate(
                new BigDecimal("0.12"), CompoundingFrequency.MONTHLY, 6, RoundingMode.HALF_UP);
        // (1 + 0.01)^12 - 1 = 0.12682503...
        assertEquals(new BigDecimal("0.126825"), earMonthly);

        BigDecimal earContinuous = CompoundInterestCalculator.effectiveAnnualRate(
                new BigDecimal("0.12"), CompoundingFrequency.CONTINUOUS, 6, RoundingMode.HALF_UP);
        // e^0.12 - 1 = 0.12749685...
        assertEquals(new BigDecimal("0.127497"), earContinuous);
    }

    @Test
    void futureValueWithPeriodicContributionsOrdinaryAndAnnuityDue() {
        // $1,000 initial + $100/month for 2 years at 12% nominal (1%/month)
        InterestResult ordinary = CompoundInterestCalculator.futureValueWithContributions(
                new BigDecimal("1000.00"),
                new BigDecimal("100.00"),
                new BigDecimal("0.12"),
                2,
                CompoundingFrequency.MONTHLY,
                false,
                2,
                RoundingMode.HALF_UP
        );
        // Principal FV = 1000 * 1.01^24 = 1269.7346...
        // Contrib FV   = 100 * ((1.01^24 - 1) / 0.01) = 2697.3464...
        // Total FV     = 3967.0811... -> 3967.08
        assertEquals(new BigDecimal("2400.00"), ordinary.totalContributions());
        assertEquals(new BigDecimal("3967.08"), ordinary.futureValue());
        assertEquals(new BigDecimal("567.08"), ordinary.totalInterest());

        InterestResult due = CompoundInterestCalculator.futureValueWithContributions(
                new BigDecimal("1000.00"),
                new BigDecimal("100.00"),
                new BigDecimal("0.12"),
                2,
                CompoundingFrequency.MONTHLY,
                true,
                2,
                RoundingMode.HALF_UP
        );
        // Annuity due adds 1 extra month of compounding on contributions: 1269.7346 + 2697.3464 * 1.01 = 3994.0546 -> 3994.05
        assertEquals(new BigDecimal("3994.05"), due.futureValue());
    }

    @Test
    void handlesFractionalYearsAndZeroRateCleanly() {
        // 1.5 years annual compounding at 10%: 1000 * 1.1^1.5 = 1153.68973... -> 1153.69
        InterestResult fractional = CompoundInterestCalculator.compoundInterest(
                new BigDecimal("1000"),
                new BigDecimal("0.10"),
                new BigDecimal("1.5"),
                CompoundingFrequency.ANNUAL,
                2,
                RoundingMode.HALF_UP
        );
        assertEquals(new BigDecimal("1153.69"), fractional.futureValue());

        // Zero interest rate with periodic contributions
        InterestResult zeroRate = CompoundInterestCalculator.futureValueWithContributions(
                new BigDecimal("500"),
                new BigDecimal("100"),
                BigDecimal.ZERO,
                1,
                CompoundingFrequency.MONTHLY,
                false,
                2,
                RoundingMode.HALF_UP
        );
        assertEquals(new BigDecimal("1700.00"), zeroRate.futureValue());
        assertEquals(new BigDecimal("0.00"), zeroRate.totalInterest());
    }

    @Test
    void rejectsInvalidParameters() {
        assertThrows(IllegalArgumentException.class, () -> CompoundInterestCalculator.simpleInterest(
                new BigDecimal("-100"), new BigDecimal("0.05"), BigDecimal.ONE, 2, RoundingMode.HALF_UP));
        assertThrows(IllegalArgumentException.class, () -> CompoundInterestCalculator.futureValueWithContributions(
                BigDecimal.TEN, BigDecimal.TEN, new BigDecimal("0.05"), 1,
                CompoundingFrequency.CONTINUOUS, false, 2, RoundingMode.HALF_UP));
    }
}
