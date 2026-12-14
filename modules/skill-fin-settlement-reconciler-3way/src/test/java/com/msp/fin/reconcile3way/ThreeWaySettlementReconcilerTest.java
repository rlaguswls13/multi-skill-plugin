package com.msp.fin.reconcile3way;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class ThreeWaySettlementReconcilerTest {

    @Test
    void reportsCleanMatchWhenAllThreeSourcesAgree() {
        Map<String, Long> order = ThreeWaySettlementReconciler.ofEntries("tx1", 10_000, "tx2", 25_000);
        Map<String, Long> pg = ThreeWaySettlementReconciler.ofEntries("tx1", 10_000, "tx2", 25_000);
        Map<String, Long> bank = ThreeWaySettlementReconciler.ofEntries("tx1", 10_000, "tx2", 25_000);
        var report = ThreeWaySettlementReconciler.reconcile(order, pg, bank);
        assertTrue(report.isClean());
        assertEquals(List.of("tx1", "tx2"), report.matchedTxIds());
        assertEquals(35_000L, report.totalMatchedAmount());
    }

    @Test
    void detectsAmountMismatchAcrossSources() {
        var order = ThreeWaySettlementReconciler.ofEntries("tx1", 10_000);
        var pg = ThreeWaySettlementReconciler.ofEntries("tx1", 10_000);
        var bank = ThreeWaySettlementReconciler.ofEntries("tx1", 9_700);
        var report = ThreeWaySettlementReconciler.reconcile(order, pg, bank);
        assertFalse(report.isClean());
        assertEquals(1, report.discrepancies().size());
        assertEquals(ThreeWaySettlementReconciler.DiscrepancyType.AMOUNT_MISMATCH, report.discrepancies().get(0).type());
    }

    @Test
    void detectsMissingTransactionsInEachSource() {
        var order = ThreeWaySettlementReconciler.ofEntries("tx1", 5_000);
        var pg = ThreeWaySettlementReconciler.ofEntries("tx1", 5_000, "tx2", 3_000);
        var bank = ThreeWaySettlementReconciler.ofEntries("tx2", 3_000);
        var report = ThreeWaySettlementReconciler.reconcile(order, pg, bank);
        assertTrue(report.matchedTxIds().isEmpty());
        assertEquals(2, report.discrepancies().size());
    }
}
