package com.msp.obs.synthprobe;

import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class SyntheticHttpProbeRunnerTest {

    @Test
    void passesWhenStatusBodyAndLatencyMeetSpec() {
        var runner = new SyntheticHttpProbeRunner(spec ->
                new SyntheticHttpProbeRunner.TransportResponse(200, "{\"status\":\"UP\"}", Duration.ofMillis(40)));
        var res = runner.runOne(new SyntheticHttpProbeRunner.ProbeSpec(
                "health", "https://api.example.com/health", 200, "\"UP\"", Duration.ofMillis(200)));
        assertTrue(res.healthy());
        assertNull(res.failureReason());
    }

    @Test
    void failsOnWrongStatusMissingBodyOrSlowLatency() {
        var runner = new SyntheticHttpProbeRunner(spec -> switch (spec.name()) {
            case "bad-status" -> new SyntheticHttpProbeRunner.TransportResponse(503, "down", Duration.ofMillis(10));
            case "bad-body" -> new SyntheticHttpProbeRunner.TransportResponse(200, "nope", Duration.ofMillis(10));
            default -> new SyntheticHttpProbeRunner.TransportResponse(200, "ok", Duration.ofMillis(500));
        });
        var outcomes = runner.runAll(List.of(
                new SyntheticHttpProbeRunner.ProbeSpec("bad-status", "https://a", 200, null, Duration.ofMillis(100)),
                new SyntheticHttpProbeRunner.ProbeSpec("bad-body", "https://b", 200, "ok", Duration.ofMillis(100)),
                new SyntheticHttpProbeRunner.ProbeSpec("slow", "https://c", 200, "ok", Duration.ofMillis(100))));
        assertTrue(outcomes.stream().noneMatch(SyntheticHttpProbeRunner.ProbeOutcome::healthy));
    }

    @Test
    void capturesTransportExceptionAsUnhealthyOutcome() {
        var runner = new SyntheticHttpProbeRunner(spec -> { throw new RuntimeException("connection refused"); });
        var res = runner.runOne(new SyntheticHttpProbeRunner.ProbeSpec("api", "https://x", 200, null, Duration.ofSeconds(1)));
        assertFalse(res.healthy());
        assertEquals("connection refused", res.failureReason());
    }
}
