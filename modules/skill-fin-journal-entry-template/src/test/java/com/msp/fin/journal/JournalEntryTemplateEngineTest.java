package com.msp.fin.journal;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.*;

class JournalEntryTemplateEngineTest {

    @Test
    void generatesBalancedSaleWithVatEntry() {
        var entry = JournalEntryTemplateEngine.saleWithVat(new BigDecimal("11000"), new BigDecimal("0.10"), 0);
        assertTrue(entry.isBalanced());
        assertEquals(3, entry.lines().size());
        assertEquals(new BigDecimal("10000"), entry.lines().get(1).amount());
        assertEquals(new BigDecimal("1000"), entry.lines().get(2).amount());
    }

    @Test
    void generatesBalancedRefundEntry() {
        var entry = JournalEntryTemplateEngine.refundWithVat(new BigDecimal("5500"), new BigDecimal("0.10"), 0);
        assertTrue(entry.isBalanced());
        assertEquals("REFUND_WITH_VAT", entry.templateName());
    }

    @Test
    void generatesBalancedPgSettlementEntry() {
        var entry = JournalEntryTemplateEngine.pgSettlement(new BigDecimal("10000"), new BigDecimal("330"));
        assertTrue(entry.isBalanced());
        assertEquals(new BigDecimal("9670"), entry.lines().get(0).amount());
    }
}
