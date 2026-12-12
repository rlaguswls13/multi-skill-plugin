package com.msp.fin.krsocialins;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class KoreanSocialInsuranceCalculatorTest {

    @Test
    void calculatesStandard4MajorInsurancesWith10WonTruncation() {
        KoreanSocialInsuranceCalculator calc = KoreanSocialInsuranceCalculator.standard();
        SocialInsuranceDeduction res = calc.calculate(4_000_000L);

        assertEquals(4_000_000L, res.pensionAppliedBase());
        // Pension: 4,000,000 * 4.5% = 180,000
        assertEquals(180_000L, res.nationalPension().employee());
        assertEquals(180_000L, res.nationalPension().employer());
        // Health: 4,000,000 * 3.545% = 141,800
        assertEquals(141_800L, res.healthInsurance().employee());
        assertEquals(141_800L, res.healthInsurance().employer());
        // Long-Term Care: 141,800 * 12.95% = 18,363.1 -> 18,360
        assertEquals(18_360L, res.longTermCare().employee());
        assertEquals(18_360L, res.longTermCare().employer());
        // Employment: emp 4,000,000 * 0.9% = 36,000; empr 4,000,000 * 1.15% = 46,000
        assertEquals(36_000L, res.employmentInsurance().employee());
        assertEquals(46_000L, res.employmentInsurance().employer());

        assertEquals(376_160L, res.totalEmployeeDeduction());
        assertEquals(386_160L, res.totalEmployerContribution());
        assertEquals(762_320L, res.totalCombined());
        assertEquals(3_623_840L, res.netAfterInsurance());
    }

    @Test
    void clampsNationalPensionAtMaximumMonthlyIncomeCap() {
        KoreanSocialInsuranceCalculator calc = KoreanSocialInsuranceCalculator.standard();
        SocialInsuranceDeduction res = calc.calculate(10_000_000L);

        // Capped at 6,170,000 -> 6,170,000 * 4.5% = 277,650
        assertEquals(6_170_000L, res.pensionAppliedBase());
        assertEquals(277_650L, res.nationalPension().employee());
        assertEquals(277_650L, res.nationalPension().employer());
        // Health uses full 10,000,000 -> 354,500
        assertEquals(354_500L, res.healthInsurance().employee());
    }

    @Test
    void clampsNationalPensionAtMinimumMonthlyIncomeFloor() {
        KoreanSocialInsuranceCalculator calc = KoreanSocialInsuranceCalculator.standard();
        SocialInsuranceDeduction res = calc.calculate(200_000L);

        // Floored at 390,000 -> 390,000 * 4.5% = 17,550
        assertEquals(390_000L, res.pensionAppliedBase());
        assertEquals(17_550L, res.nationalPension().employee());
        assertEquals(17_550L, res.nationalPension().employer());
    }

    @Test
    void handlesZeroMonthlyWage() {
        SocialInsuranceDeduction res = KoreanSocialInsuranceCalculator.standard().calculate(0L);
        assertEquals(0L, res.pensionAppliedBase());
        assertEquals(0L, res.totalEmployeeDeduction());
        assertEquals(0L, res.totalEmployerContribution());
        assertEquals(0L, res.netAfterInsurance());
    }

    @Test
    void supportsCustomRateTableForLargeEnterpriseEmployerRate() {
        // Large enterprise (>=1000 employees): employer employment rate 0.9% + 0.85% = 1.75%
        SocialInsuranceRates largeCompany = SocialInsuranceRates.standard2025()
                .withEmploymentEmployerRate(new BigDecimal("0.0175"));
        KoreanSocialInsuranceCalculator calc = KoreanSocialInsuranceCalculator.withRates(largeCompany);

        SocialInsuranceDeduction res = calc.calculate(4_000_000L);
        assertEquals(36_000L, res.employmentInsurance().employee());
        assertEquals(70_000L, res.employmentInsurance().employer());
        assertEquals(106_000L, res.employmentInsurance().total());
    }

    @Test
    void rejectsNegativeWageAndInvalidRateTable() {
        assertThrows(IllegalArgumentException.class,
                () -> KoreanSocialInsuranceCalculator.standard().calculate(-1L));
        assertThrows(IllegalArgumentException.class,
                () -> new SocialInsuranceRates(
                        new BigDecimal("0.045"), new BigDecimal("0.045"),
                        5_000_000L, 1_000_000L,
                        new BigDecimal("0.03545"), new BigDecimal("0.03545"),
                        new BigDecimal("0.1295"), new BigDecimal("0.009"), new BigDecimal("0.0115")));
        assertThrows(IllegalArgumentException.class,
                () -> KoreanSocialInsuranceCalculator.truncateTo10Won(new BigDecimal("-10")));
    }
}
