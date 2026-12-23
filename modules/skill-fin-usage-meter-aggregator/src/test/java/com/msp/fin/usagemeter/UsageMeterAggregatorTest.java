package com.msp.fin.usagemeter;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class UsageMeterAggregatorTest {

    @Test
    void aggregatesUsageAndComputesGraduatedTiers() {
        UsageMeterAggregator meter = new UsageMeterAggregator();
        meter.record("cust-1", 80);
        meter.record("cust-1", 70); // total 150
        List<UsageMeterAggregator.BillingTier> tiers = List.of(
                new UsageMeterAggregator.BillingTier(100, new BigDecimal("1.00")),
                new UsageMeterAggregator.BillingTier(Long.MAX_VALUE, new BigDecimal("0.50"))
        );
        BigDecimal bill = meter.calculateGraduatedBill("cust-1", tiers);
        assertEquals(0, bill.compareTo(new BigDecimal("125.00")));
    }

    @Test
    void returnsZeroForUnknownCustomer() {
        UsageMeterAggregator meter = new UsageMeterAggregator();
        assertEquals(0L, meter.totalUnits("none"));
        assertEquals(0, meter.calculateGraduatedBill("none", List.of()).compareTo(BigDecimal.ZERO));
    }

    @Test
    void rejectsNegativeUnits() {
        UsageMeterAggregator meter = new UsageMeterAggregator();
        assertThrows(IllegalArgumentException.class, () -> meter.record("c", -5));
    }
}
