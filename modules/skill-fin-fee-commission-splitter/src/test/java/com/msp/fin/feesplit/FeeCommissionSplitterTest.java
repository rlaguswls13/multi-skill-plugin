package com.msp.fin.feesplit;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class FeeCommissionSplitterTest {

    @Test
    void splitsGrossAmountWithExactConservation() {
        var policy = new FeeCommissionSplitter.FeePolicy(500, 100, 300, 1000); // 5%+100, 3% PG, 10% VAT on fees
        var res = FeeCommissionSplitter.split(100_000, policy);
        assertEquals(5_100, res.platformFee());
        assertEquals(3_000, res.pgFee());
        assertEquals(810, res.feeVat());
        assertEquals(91_090, res.sellerPayout());
        assertTrue(res.isBalanced());
    }

    @Test
    void handlesZeroFeePolicy() {
        var policy = new FeeCommissionSplitter.FeePolicy(0, 0, 0, 0);
        var res = FeeCommissionSplitter.split(50_000, policy);
        assertEquals(50_000, res.sellerPayout());
        assertTrue(res.isBalanced());
    }

    @Test
    void rejectsNegativeAmountsOrRates() {
        assertThrows(IllegalArgumentException.class, () -> new FeeCommissionSplitter.FeePolicy(-1, 0, 0, 0));
        var policy = new FeeCommissionSplitter.FeePolicy(100, 0, 0, 0);
        assertThrows(IllegalArgumentException.class, () -> FeeCommissionSplitter.split(-100, policy));
    }
}
