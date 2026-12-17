package com.msp.obs.poolprobe;

import org.junit.jupiter.api.Test;

import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

class ThreadPoolSaturationProbeTest {

    @Test
    void classifiesHealthyWarningAndCriticalLevels() {
        var probe = new ThreadPoolSaturationProbe(0.7, 0.9);
        assertEquals(ThreadPoolSaturationProbe.SaturationLevel.HEALTHY, probe.evaluate(2, 10, 1, 10).level());
        assertEquals(ThreadPoolSaturationProbe.SaturationLevel.WARNING, probe.evaluate(8, 10, 2, 10).level());
        assertEquals(ThreadPoolSaturationProbe.SaturationLevel.CRITICAL, probe.evaluate(4, 10, 9, 10).level());
    }

    @Test
    void inspectsLiveThreadPoolExecutor() {
        ThreadPoolExecutor exec = new ThreadPoolExecutor(2, 4, 1, TimeUnit.SECONDS, new ArrayBlockingQueue<>(10));
        try {
            var snap = new ThreadPoolSaturationProbe().inspect(exec);
            assertEquals(4, snap.maxPoolSize());
            assertEquals(10, snap.queueCapacity());
            assertEquals(ThreadPoolSaturationProbe.SaturationLevel.HEALTHY, snap.level());
        } finally {
            exec.shutdownNow();
        }
    }

    @Test
    void validatesThresholds() {
        assertThrows(IllegalArgumentException.class, () -> new ThreadPoolSaturationProbe(0.9, 0.7));
    }
}
