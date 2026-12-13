package com.msp.fin.cashflow;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CashFlowAnalyzerTest {

    @Test
    void npvAndIrrAreMutuallyConsistent() {
        List<BigDecimal> cfs = List.of(
                new BigDecimal("-1000"),
                new BigDecimal("400"),
                new BigDecimal("400"),
                new BigDecimal("400")
        );

        BigDecimal npv10 = CashFlowAnalyzer.npv(new BigDecimal("0.10"), cfs, 2, RoundingMode.HALF_UP);
        // -1000 + 400/1.1 + 400/1.21 + 400/1.331 = -5.26
        assertEquals(new BigDecimal("-5.26"), npv10);

        BigDecimal irr = CashFlowAnalyzer.irr(cfs, 6, RoundingMode.HALF_UP);
        // Expected IRR ≈ 0.097010 (9.7010%)
        assertEquals(new BigDecimal("0.097010"), irr);

        // NPV evaluated at IRR should be 0.00
        BigDecimal npvAtIrr = CashFlowAnalyzer.npv(irr, cfs, 2, RoundingMode.HALF_UP);
        assertEquals(new BigDecimal("0.00"), npvAtIrr);
    }

    @Test
    void xirrAndXnpvForIrregularDates() {
        List<DatedCashFlow> dated = List.of(
                DatedCashFlow.of(LocalDate.of(2025, 1, 1), "-10000"),
                DatedCashFlow.of(LocalDate.of(2025, 7, 2), "2750"),
                DatedCashFlow.of(LocalDate.of(2026, 1, 1), "4250"),
                DatedCashFlow.of(LocalDate.of(2026, 7, 2), "4500")
        );

        BigDecimal xirr = CashFlowAnalyzer.xirr(dated, 4, RoundingMode.HALF_UP);
        // Verify XNPV at solved XIRR is ~0.00
        BigDecimal xnpvAtXirr = CashFlowAnalyzer.xnpv(xirr, dated, 0, RoundingMode.HALF_UP);
        assertTrue(xnpvAtXirr.abs().compareTo(BigDecimal.ONE) <= 0);
        assertTrue(xirr.compareTo(new BigDecimal("0.10")) > 0);
    }

    @Test
    void xirrExactOneYearReturnMatchesSimpleAnnualGrowth() {
        // -10,000 on 2025-01-01, +11,000 on 2026-01-01 (365 days) -> exact 10.0000%
        List<DatedCashFlow> dated = List.of(
                DatedCashFlow.of(LocalDate.of(2025, 1, 1), "-10000"),
                DatedCashFlow.of(LocalDate.of(2026, 1, 1), "11000")
        );
        BigDecimal xirr = CashFlowAnalyzer.xirr(dated, 6, RoundingMode.HALF_UP);
        assertEquals(new BigDecimal("0.100000"), xirr);
    }

    @Test
    void irrHandlesNegativeReturnViaSolver() {
        // Invest 1000, recover only 800 after 1 period -> IRR = -20%
        List<BigDecimal> cfs = List.of(new BigDecimal("-1000"), new BigDecimal("800"));
        BigDecimal irr = CashFlowAnalyzer.irr(cfs, 4, RoundingMode.HALF_UP);
        assertEquals(new BigDecimal("-0.2000"), irr);
    }

    @Test
    void mirrAndPaybackPeriodCalculations() {
        List<BigDecimal> cfs = List.of(
                new BigDecimal("-1000"),
                new BigDecimal("300"),
                new BigDecimal("400"),
                new BigDecimal("600")
        );

        // Payback: after period 2 cumulative = -300, period 3 inflow = 600 -> 2 + 300/600 = 2.50
        Optional<BigDecimal> payback = CashFlowAnalyzer.paybackPeriod(cfs, 2, RoundingMode.HALF_UP);
        assertTrue(payback.isPresent());
        assertEquals(new BigDecimal("2.50"), payback.get());

        // Never pays back
        Optional<BigDecimal> never = CashFlowAnalyzer.paybackPeriod(
                List.of(new BigDecimal("-1000"), new BigDecimal("200"), new BigDecimal("200")),
                2, RoundingMode.HALF_UP
        );
        assertTrue(never.isEmpty());

        // MIRR with financeRate=10%, reinvestRate=12%
        // FV_pos = 300*1.12^2 + 400*1.12 + 600 = 376.32 + 448 + 600 = 1424.32
        // MIRR = (1424.32 / 1000)^(1/3) - 1 = 0.125130...
        BigDecimal mirr = CashFlowAnalyzer.mirr(
                cfs, new BigDecimal("0.10"), new BigDecimal("0.12"), 4, RoundingMode.HALF_UP);
        assertEquals(new BigDecimal("0.1251"), mirr);
    }

    @Test
    void rejectsInvalidCashFlowsWithoutSignChange() {
        assertThrows(IllegalArgumentException.class, () -> CashFlowAnalyzer.irr(
                List.of(new BigDecimal("100"), new BigDecimal("200")), 4, RoundingMode.HALF_UP));
        assertThrows(IllegalArgumentException.class, () -> CashFlowAnalyzer.xirr(
                List.of(
                        DatedCashFlow.of(LocalDate.of(2025, 1, 1), "-100"),
                        DatedCashFlow.of(LocalDate.of(2025, 1, 1), "120")
                ), 4, RoundingMode.HALF_UP));
    }
}
