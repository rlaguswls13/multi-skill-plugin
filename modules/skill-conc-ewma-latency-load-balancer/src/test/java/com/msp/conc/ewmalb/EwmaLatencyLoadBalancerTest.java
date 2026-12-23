package com.msp.conc.ewmalb;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class EwmaLatencyLoadBalancerTest {

    @Test
    void selectsBackendWithLowestEwmaLatency() {
        var lb = new EwmaLatencyLoadBalancer<>(List.of("a", "b", "c"), 0.5, 10.0);
        lb.recordLatency("a", 50.0);
        lb.recordLatency("b", 4.0);
        lb.recordLatency("c", 20.0);
        assertEquals("b", lb.selectFastest());
        assertEquals(7.0, lb.currentEwmaMs("b"), 1e-9);
    }

    @Test
    void adaptsWhenSlowNodeRecovers() {
        var lb = new EwmaLatencyLoadBalancer<>(List.of("a", "b"), 0.5, 10.0);
        lb.recordLatency("a", 100.0);
        assertEquals("b", lb.selectFastest());
        lb.recordLatency("b", 80.0);
        for (int i = 0; i < 5; i++) lb.recordLatency("a", 2.0);
        assertEquals("a", lb.selectFastest());
    }

    @Test
    void rejectsInvalidAlphaOrUnknownNode() {
        assertThrows(IllegalArgumentException.class, () -> new EwmaLatencyLoadBalancer<>(List.of("a"), 0.0, 10.0));
        var lb = new EwmaLatencyLoadBalancer<>(List.of("a"), 0.3, 10.0);
        assertThrows(IllegalArgumentException.class, () -> lb.recordLatency("missing", 5.0));
    }
}
