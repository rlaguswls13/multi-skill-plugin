package com.msp.cloud.cronelect;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DistributedCronSlotElectorTest {

    @Test
    void electsOnlySingleWinnerPerSlot() {
        var el = new DistributedCronSlotElector();
        assertTrue(el.tryClaim("billing", 100L, "node-1"));
        assertFalse(el.tryClaim("billing", 100L, "node-2"));
        assertEquals("node-1", el.ownerOf("billing", 100L).orElseThrow());
    }

    @Test
    void isolatesDifferentSlotsAndJobs() {
        var el = new DistributedCronSlotElector();
        assertTrue(el.tryClaim("j1", 1L, "n1"));
        assertTrue(el.tryClaim("j1", 2L, "n2"));
        assertTrue(el.tryClaim("j2", 1L, "n2"));
    }

    @Test
    void onlyOwnerCanReleaseSlot() {
        var el = new DistributedCronSlotElector();
        el.tryClaim("j", 1L, "n1");
        assertFalse(el.release("j", 1L, "n2"));
        assertTrue(el.release("j", 1L, "n1"));
        assertTrue(el.tryClaim("j", 1L, "n2"));
    }
}
