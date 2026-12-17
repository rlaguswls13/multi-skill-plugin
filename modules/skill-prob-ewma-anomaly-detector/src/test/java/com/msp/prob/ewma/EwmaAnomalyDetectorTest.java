package com.msp.prob.ewma;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class EwmaAnomalyDetectorTest {

    @Test
    void detectsSuddenSpikeAfterWarmup() {
        var det = new EwmaAnomalyDetector(0.2, 3.0, 10);
        for (int i = 0; i < 15; i++) {
            var res = det.observe(100.0 + (i % 2 == 0 ? 1.0 : -1.0));
            assertFalse(res.anomaly());
        }
        var spike = det.observe(250.0);
        assertTrue(spike.anomaly());
        assertTrue(spike.zScore() > 3.0);
    }

    @Test
    void suppressesAlertsDuringWarmup() {
        var det = new EwmaAnomalyDetector(0.3, 2.0, 5);
        assertFalse(det.observe(10.0).anomaly());
        assertFalse(det.observe(1000.0).anomaly());
    }

    @Test
    void validatesHyperparameters() {
        assertThrows(IllegalArgumentException.class, () -> new EwmaAnomalyDetector(0.0, 3.0, 5));
        assertThrows(IllegalArgumentException.class, () -> new EwmaAnomalyDetector(0.2, 0.0, 5));
    }
}
