package com.msp.fin.saasmetrics;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class SubscriptionMrrArrCalcTest {

    @Test
    void normalizesMixedBillingCyclesIntoMrrAndArr() {
        var subs = List.of(
                new SubscriptionMrrArrCalc.Subscription("c1", new BigDecimal("100.00"), SubscriptionMrrArrCalc.BillingCycle.MONTHLY, true),
                new SubscriptionMrrArrCalc.Subscription("c2", new BigDecimal("1200.00"), SubscriptionMrrArrCalc.BillingCycle.ANNUAL, true),
                new SubscriptionMrrArrCalc.Subscription("c3", new BigDecimal("300.00"), SubscriptionMrrArrCalc.BillingCycle.QUARTERLY, false)
        );
        var snap = SubscriptionMrrArrCalc.calculate(subs);
        assertEquals(new BigDecimal("200.00"), snap.mrr());
        assertEquals(new BigDecimal("2400.00"), snap.arr());
        assertEquals(2, snap.activeSubscriptions());
    }

    @Test
    void computesNetDollarRetentionRatio() {
        BigDecimal ndr = SubscriptionMrrArrCalc.netDollarRetentionRatio(
                new BigDecimal("1000"), new BigDecimal("250"), new BigDecimal("50"), new BigDecimal("100"));
        assertEquals(new BigDecimal("1.1000"), ndr);
    }

    @Test
    void rejectsNonPositiveStartingMrrForNdr() {
        assertThrows(IllegalArgumentException.class, () -> SubscriptionMrrArrCalc.netDollarRetentionRatio(
                BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO));
    }
}
