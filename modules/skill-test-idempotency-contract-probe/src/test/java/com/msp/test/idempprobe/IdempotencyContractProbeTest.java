package com.msp.test.idempprobe;

import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

class IdempotencyContractProbeTest {

    @Test
    void passesForIdempotentPutOperation() {
        Set<String> store = new HashSet<>();
        var report = IdempotencyContractProbe.verify(4, () -> {
            store.add("item-1");
            return "OK";
        }, () -> Set.copyOf(store));
        assertTrue(report.idempotent());
        assertTrue(report.violations().isEmpty());
    }

    @Test
    void detectsNonIdempotentCounterIncrement() {
        AtomicInteger counter = new AtomicInteger();
        var report = IdempotencyContractProbe.verify(3, counter::incrementAndGet, counter::get);
        assertFalse(report.idempotent());
        assertEquals(4, report.violations().size());
    }

    @Test
    void rejectsRepeatCountBelowTwo() {
        assertThrows(IllegalArgumentException.class,
                () -> IdempotencyContractProbe.verify(1, () -> 1, () -> 1));
    }
}
