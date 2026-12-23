package com.msp.obs.queuelag;

import org.junit.jupiter.api.Test;

import java.time.Duration;

import static org.junit.jupiter.api.Assertions.*;

class QueueLagConsumerMonitorTest {

    @Test
    void sumsLagAcrossPartitionsAndComputesEta() {
        QueueLagConsumerMonitor mon = new QueueLagConsumerMonitor();
        mon.updateOffsets(0, 1000, 600);
        mon.updateOffsets(1, 500, 400);
        assertEquals(500L, mon.totalLag());

        QueueLagConsumerMonitor.LagSummary summary = mon.summarize(50.0, 150.0);
        assertEquals(500L, summary.totalLag());
        assertEquals(Duration.ofSeconds(5), summary.drainEta().orElseThrow());
    }

    @Test
    void returnsEmptyEtaWhenConsumerCannotKeepUp() {
        QueueLagConsumerMonitor mon = new QueueLagConsumerMonitor();
        mon.updateOffsets(0, 100, 50);
        assertTrue(mon.summarize(200.0, 100.0).drainEta().isEmpty());
    }

    @Test
    void returnsZeroEtaWhenCaughtUp() {
        QueueLagConsumerMonitor mon = new QueueLagConsumerMonitor();
        mon.updateOffsets(0, 500, 500);
        assertEquals(Duration.ZERO, mon.summarize(100.0, 50.0).drainEta().orElseThrow());
    }
}
