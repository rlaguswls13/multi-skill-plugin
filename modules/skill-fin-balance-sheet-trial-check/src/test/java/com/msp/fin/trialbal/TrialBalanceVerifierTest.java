package com.msp.fin.trialbal;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class TrialBalanceVerifierTest {

    @Test
    void confirmsBalancedTrialBalance() {
        var report = TrialBalanceVerifier.verify(List.of(
                new TrialBalanceVerifier.AccountLine("1010", "Cash", new BigDecimal("1000.00"), BigDecimal.ZERO),
                new TrialBalanceVerifier.AccountLine("4010", "Revenue", BigDecimal.ZERO, new BigDecimal("900.00")),
                new TrialBalanceVerifier.AccountLine("2100", "VAT Payable", BigDecimal.ZERO, new BigDecimal("100.00"))
        ));
        assertTrue(report.balanced());
        assertEquals(0, report.discrepancy().compareTo(BigDecimal.ZERO));
        assertEquals(3, report.accountCount());
    }

    @Test
    void detectsDiscrepancyWhenUnbalanced() {
        var report = TrialBalanceVerifier.verify(List.of(
                new TrialBalanceVerifier.AccountLine("1010", "Cash", new BigDecimal("500"), BigDecimal.ZERO),
                new TrialBalanceVerifier.AccountLine("4010", "Revenue", BigDecimal.ZERO, new BigDecimal("450"))
        ));
        assertFalse(report.balanced());
        assertEquals(0, report.discrepancy().compareTo(new BigDecimal("50")));
    }

    @Test
    void rejectsNegativeAmounts() {
        assertThrows(IllegalArgumentException.class, () ->
                new TrialBalanceVerifier.AccountLine("1010", "Cash", new BigDecimal("-1"), BigDecimal.ZERO));
    }
}
