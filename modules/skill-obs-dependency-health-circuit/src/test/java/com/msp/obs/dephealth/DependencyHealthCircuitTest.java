package com.msp.obs.dephealth;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class DependencyHealthCircuitTest {

    @Test
    void transitionsHealthyToDegradedToUnhealthy() {
        var hc = new DependencyHealthCircuit("payments-api", 2, 4, 2);
        assertEquals(DependencyHealthCircuit.DependencyState.HEALTHY, hc.snapshot().state());

        hc.recordFailure();
        assertEquals(DependencyHealthCircuit.DependencyState.HEALTHY, hc.snapshot().state());
        hc.recordFailure();
        assertEquals(DependencyHealthCircuit.DependencyState.DEGRADED, hc.snapshot().state());
        hc.recordFailure();
        hc.recordFailure();
        assertEquals(DependencyHealthCircuit.DependencyState.UNHEALTHY, hc.snapshot().state());
    }

    @Test
    void recoversToHealthyAfterConsecutiveSuccesses() {
        var hc = new DependencyHealthCircuit("redis", 1, 2, 2);
        hc.recordFailure();
        hc.recordFailure();
        assertEquals(DependencyHealthCircuit.DependencyState.UNHEALTHY, hc.snapshot().state());

        hc.recordSuccess();
        assertEquals(DependencyHealthCircuit.DependencyState.UNHEALTHY, hc.snapshot().state());
        hc.recordSuccess();
        assertEquals(DependencyHealthCircuit.DependencyState.HEALTHY, hc.snapshot().state());
    }

    @Test
    void resetsConsecutiveSuccessesOnInterleavedFailure() {
        var hc = new DependencyHealthCircuit("db", 1, 2, 3);
        hc.recordFailure();
        hc.recordFailure();
        hc.recordSuccess();
        hc.recordSuccess();
        hc.recordFailure();
        assertEquals(0, hc.snapshot().consecutiveSuccesses());
        assertEquals(DependencyHealthCircuit.DependencyState.UNHEALTHY, hc.snapshot().state());
    }

    @Test
    void tracksTotalSuccessAndFailureCounts() {
        var hc = new DependencyHealthCircuit("search", 2, 4, 1);
        hc.recordSuccess();
        hc.recordFailure();
        hc.recordSuccess();
        var snap = hc.snapshot();
        assertEquals(2L, snap.totalSuccesses());
        assertEquals(1L, snap.totalFailures());
        assertEquals("search", snap.dependencyName());
    }

    @Test
    void rejectsInvalidThresholdOrdering() {
        assertThrows(IllegalArgumentException.class, () -> new DependencyHealthCircuit("x", 0, 2, 1));
        assertThrows(IllegalArgumentException.class, () -> new DependencyHealthCircuit("x", 5, 2, 1));
    }
}
