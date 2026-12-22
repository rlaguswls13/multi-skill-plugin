package com.msp.conc.epochreclaim;

import org.junit.jupiter.api.Test;

import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

class EpochReclaimerLiteTest {

    @Test
    void defersReclamationWhileReaderPinsOlderEpoch() {
        var reclaimer = new EpochReclaimerLite();
        AtomicInteger freed = new AtomicInteger(0);

        try (var guard = reclaimer.enter()) {
            assertEquals(1, reclaimer.activeReaderCount());
            reclaimer.retire(freed::incrementAndGet);
            assertEquals(0, reclaimer.advanceAndReclaim());
            assertEquals(0, freed.get());
            assertEquals(1, reclaimer.pendingCount());
        }

        assertEquals(0, reclaimer.activeReaderCount());
        assertEquals(1, reclaimer.advanceAndReclaim());
        assertEquals(1, freed.get());
        assertEquals(0, reclaimer.pendingCount());
    }

    @Test
    void reclaimsImmediatelyWhenNoActiveReadersAfterAdvance() {
        var reclaimer = new EpochReclaimerLite();
        AtomicInteger freed = new AtomicInteger(0);
        reclaimer.retire(freed::incrementAndGet);
        reclaimer.retire(freed::incrementAndGet);

        assertEquals(2, reclaimer.advanceAndReclaim());
        assertEquals(2, freed.get());
    }

    @Test
    void rejectsNullReclaimAction() {
        var reclaimer = new EpochReclaimerLite();
        assertThrows(NullPointerException.class, () -> reclaimer.retire(null));
    }
}
