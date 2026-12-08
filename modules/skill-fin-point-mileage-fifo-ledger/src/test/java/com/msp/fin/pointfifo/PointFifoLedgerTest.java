package com.msp.fin.pointfifo;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class PointFifoLedgerTest {

    @Test
    void deductsEarliestExpiringLotsFirstAcrossMultipleLots() {
        PointFifoLedger ledger = new PointFifoLedger();
        LocalDate d1 = LocalDate.of(2026, 1, 1);

        // Lot B earned later than Lot A, but expires sooner -> must be deducted first
        ledger.earn("LOT-A", 1000, d1, LocalDate.of(2026, 12, 31), "Annual reward");
        ledger.earn("LOT-B", 500, LocalDate.of(2026, 1, 10), LocalDate.of(2026, 3, 31), "Promo bonus");
        ledger.earn("LOT-C", 300, LocalDate.of(2026, 1, 15), LocalDate.of(2026, 6, 30), "Review reward");

        DeductionResult res = ledger.deduct("TX-1", 700, LocalDate.of(2026, 2, 1));
        assertEquals(700, res.deductedAmount());
        assertEquals(1100, res.remainingBalance());
        assertEquals(2, res.allocations().size());
        assertEquals("LOT-B", res.allocations().get(0).lotId());
        assertEquals(500, res.allocations().get(0).deductedAmount());
        assertEquals("LOT-C", res.allocations().get(1).lotId());
        assertEquals(200, res.allocations().get(1).deductedAmount());
    }

    @Test
    void skipsExpiredLotsDuringDeductionAndExpiresOverdueLots() {
        PointFifoLedger ledger = new PointFifoLedger();
        ledger.earn("LOT-OLD", 400, LocalDate.of(2026, 1, 1), LocalDate.of(2026, 1, 31), "Jan promo");
        ledger.earn("LOT-NEW", 600, LocalDate.of(2026, 1, 15), LocalDate.of(2026, 6, 30), "Normal earn");

        LocalDate feb1 = LocalDate.of(2026, 2, 1);
        assertEquals(600, ledger.getAvailableBalance(feb1));

        ExpiryReport report = ledger.expireOverdueLots(feb1);
        assertEquals(400, report.expiredAmount());
        assertEquals(1, report.expiredLotIds().size());
        assertEquals("LOT-OLD", report.expiredLotIds().get(0));
        assertEquals(600, report.remainingAvailableBalance());
    }

    @Test
    void reportsExpiringSoonBalanceWithinWindowInclusive() {
        PointFifoLedger ledger = new PointFifoLedger();
        ledger.earn("LOT-1", 200, LocalDate.of(2026, 1, 1), LocalDate.of(2026, 3, 10), "Expiring in 9 days");
        ledger.earn("LOT-2", 300, LocalDate.of(2026, 1, 1), LocalDate.of(2026, 3, 31), "Expiring in 30 days");
        ledger.earn("LOT-3", 500, LocalDate.of(2026, 1, 1), LocalDate.of(2026, 4, 15), "Expiring later");

        LocalDate mar1 = LocalDate.of(2026, 3, 1);
        assertEquals(200, ledger.getExpiringSoonBalance(mar1, 10));
        assertEquals(500, ledger.getExpiringSoonBalance(mar1, 30));
        assertEquals(1000, ledger.getAvailableBalance(mar1));
    }

    @Test
    void treatsExpiryDateAsInclusiveValidDay() {
        PointFifoLedger ledger = new PointFifoLedger();
        LocalDate expiry = LocalDate.of(2026, 5, 31);
        ledger.earn("LOT-1", 500, LocalDate.of(2026, 5, 1), expiry, "May promo");

        // Still usable on exact expiry date
        assertEquals(500, ledger.getAvailableBalance(expiry));
        DeductionResult res = ledger.deduct("TX-LAST-DAY", 500, expiry);
        assertEquals(0, res.remainingBalance());
    }

    @Test
    void rejectsInsufficientBalanceDuplicateLotAndInvalidArguments() {
        PointFifoLedger ledger = new PointFifoLedger();
        ledger.earn("LOT-1", 300, LocalDate.of(2026, 1, 1), LocalDate.of(2026, 12, 31), "Initial");

        assertThrows(IllegalStateException.class,
                () -> ledger.deduct("TX-OVER", 301, LocalDate.of(2026, 2, 1)));
        assertThrows(IllegalArgumentException.class,
                () -> ledger.earn("LOT-1", 100, LocalDate.of(2026, 1, 1), LocalDate.of(2026, 12, 31), "Dup"));
        assertThrows(IllegalArgumentException.class,
                () -> ledger.earn("LOT-BAD", 100, LocalDate.of(2026, 5, 1), LocalDate.of(2026, 4, 30), "Bad dates"));
        assertThrows(IllegalArgumentException.class,
                () -> ledger.deduct("TX-ZERO", 0, LocalDate.of(2026, 2, 1)));
    }
}
