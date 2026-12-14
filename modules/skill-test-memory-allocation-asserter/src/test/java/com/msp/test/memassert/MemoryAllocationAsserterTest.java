package com.msp.test.memassert;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class MemoryAllocationAsserterTest {

    private static volatile byte[] sink;

    @Test
    void passesWhenHotPathStaysWithinAllocationBudget() {
        var res = MemoryAllocationAsserter.assertAllocatedAtMost(4096, () -> {
            int sum = 0;
            for (int i = 0; i < 100; i++) sum += i;
            if (sum < 0) sink = new byte[1];
        });
        assertTrue(res.allocatedBytes() <= 4096);
    }

    @Test
    void failsAssertionWhenAllocationExceedsBudget() {
        assertThrows(AssertionError.class, () ->
                MemoryAllocationAsserter.assertAllocatedAtMost(1024, () -> {
                    sink = new byte[64 * 1024];
                }));
    }

    @Test
    void rejectsNegativeBudget() {
        assertThrows(IllegalArgumentException.class, () ->
                MemoryAllocationAsserter.assertAllocatedAtMost(-1, () -> {}));
    }
}
