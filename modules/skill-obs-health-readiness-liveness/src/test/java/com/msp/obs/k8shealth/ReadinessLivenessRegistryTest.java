package com.msp.obs.k8shealth;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ReadinessLivenessRegistryTest {

    @Test
    void returns200WhenAllLivenessAndReadinessChecksPass() {
        var reg = new ReadinessLivenessRegistry()
                .registerLiveness("jvm", ReadinessLivenessRegistry.CheckResult::up)
                .registerReadiness("db", () -> ReadinessLivenessRegistry.CheckResult.up("pool=10"));

        assertEquals(200, reg.checkLiveness().httpStatusCode());
        assertTrue(reg.checkReadiness().isHealthy());
    }

    @Test
    void failsReadinessOnSingleDownDependencyWhileLivenessStaysUp() {
        var reg = new ReadinessLivenessRegistry()
                .registerLiveness("jvm", ReadinessLivenessRegistry.CheckResult::up)
                .registerReadiness("redis", () -> ReadinessLivenessRegistry.CheckResult.down("timeout"));

        assertTrue(reg.checkLiveness().isHealthy());
        var ready = reg.checkReadiness();
        assertFalse(ready.isHealthy());
        assertEquals(503, ready.httpStatusCode());
    }

    @Test
    void drainingMarksReadinessDownWithoutAffectingLiveness() {
        var reg = new ReadinessLivenessRegistry()
                .registerLiveness("jvm", ReadinessLivenessRegistry.CheckResult::up)
                .registerReadiness("db", ReadinessLivenessRegistry.CheckResult::up);

        reg.startDraining();
        assertTrue(reg.checkLiveness().isHealthy());
        assertEquals(503, reg.checkReadiness().httpStatusCode());

        reg.stopDraining();
        assertEquals(200, reg.checkReadiness().httpStatusCode());
    }

    @Test
    void catchesProbeExceptionsAndReportsDown() {
        var reg = new ReadinessLivenessRegistry()
                .registerReadiness("broken", () -> { throw new IllegalStateException("conn refused"); });
        var rep = reg.checkReadiness();
        assertEquals(503, rep.httpStatusCode());
        assertTrue(rep.checks().get("broken").detail().contains("conn refused"));
    }

    @Test
    void emptyRegistryReportsHealthy200() {
        var reg = new ReadinessLivenessRegistry();
        assertEquals(200, reg.checkLiveness().httpStatusCode());
        assertEquals(200, reg.checkReadiness().httpStatusCode());
    }
}
