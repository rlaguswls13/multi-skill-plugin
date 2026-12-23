package com.msp.conc.p2clb;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class HealthAwareP2cLoadBalancerTest {

    @Test
    void avoidsNodeWithHighFailureRate() {
        var lb = new HealthAwareP2cLoadBalancer<>(List.of("node-a", "node-b"), new Random(1));
        // Penalize node-a with failures
        for (int i = 0; i < 5; i++) {
            lb.release("node-a", false);
        }
        lb.release("node-b", true);
        String chosen = lb.selectAndAcquire();
        assertEquals("node-b", chosen);
        assertEquals(1, lb.inFlightCount("node-b"));
        lb.release("node-b", true);
        assertEquals(0, lb.inFlightCount("node-b"));
    }

    @Test
    void prefersLessLoadedNode() {
        var lb = new HealthAwareP2cLoadBalancer<>(List.of("n1", "n2"), new Random(42));
        String first = lb.selectAndAcquire();
        String second = lb.selectAndAcquire();
        assertEquals(1, lb.inFlightCount(first));
        assertEquals(1, lb.inFlightCount(second));
    }

    @Test
    void rejectsEmptyNodeList() {
        assertThrows(IllegalArgumentException.class, () -> new HealthAwareP2cLoadBalancer<>(List.of(), new Random(1)));
    }
}
