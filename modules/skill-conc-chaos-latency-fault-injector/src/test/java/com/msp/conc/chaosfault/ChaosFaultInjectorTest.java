package com.msp.conc.chaosfault;

import org.junit.jupiter.api.Test;

import java.util.Random;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.*;

class ChaosFaultInjectorTest {

    @Test
    void alwaysInjectsLatencyAndFaultWhenProbabilitiesAreOne() {
        AtomicLong slept = new AtomicLong();
        var injector = new ChaosFaultInjector(1.0, 1.0, 50L, new Random(42), slept::addAndGet);
        assertThrows(ChaosFaultInjector.InjectedFaultException.class, () -> injector.execute(() -> "ok"));
        assertTrue(slept.get() >= 1L && slept.get() <= 50L);
    }

    @Test
    void passesThroughCleanlyWhenProbabilitiesAreZero() {
        AtomicLong slept = new AtomicLong();
        var injector = new ChaosFaultInjector(0.0, 0.0, 100L, new Random(1), slept::addAndGet);
        assertEquals("ok", injector.execute(() -> "ok"));
        assertEquals(0L, slept.get());
    }

    @Test
    void rejectsInvalidProbabilities() {
        assertThrows(IllegalArgumentException.class, () ->
                new ChaosFaultInjector(1.5, 0.0, 10L, new Random(1), d -> {}));
    }
}
