package com.msp.obs.tailsampler;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class TailBasedTraceSamplerTest {

    @Test
    void shouldKeepTraceWhenAnyBufferedSpanHasError() {
        TailBasedTraceSampler sampler = new TailBasedTraceSampler(TailSamplingConfig.of(500, 0.0));
        sampler.addSpan(new TailSpan("trace-err", "s1", "http.in", 1000, 30, false));
        sampler.addSpan(new TailSpan("trace-err", "s2", "db.query", 1005, 15, true));

        assertEquals(1, sampler.pendingTraceCount());
        assertEquals(2, sampler.pendingSpanCount("trace-err"));

        TailSamplingResult result = sampler.completeTrace("trace-err");
        assertTrue(result.isKept());
        assertEquals(SamplingDecision.KEEP, result.decision());
        assertEquals(SamplingReason.ERROR_DETECTED, result.reason());
        assertTrue(result.hasError());
        assertEquals(30L, result.traceDurationMs());
        assertEquals(2, result.spans().size());
        assertEquals(0, sampler.pendingTraceCount());
    }

    @Test
    void shouldKeepTraceWhenEndToEndLatencyMeetsOrExceedsThreshold() {
        TailBasedTraceSampler sampler = new TailBasedTraceSampler(TailSamplingConfig.of(250, 0.0));
        sampler.addSpan(new TailSpan("trace-slow", "s1", "gateway", 1000, 100, false));
        sampler.addSpan(new TailSpan("trace-slow", "s2", "downstream", 1150, 100, false));

        TailSamplingResult result = sampler.completeTrace("trace-slow");
        assertTrue(result.isKept());
        assertEquals(SamplingReason.LATENCY_THRESHOLD_EXCEEDED, result.reason());
        assertEquals(250L, result.traceDurationMs());
    }

    @Test
    void shouldUseFallbackProbabilisticRateForHealthyFastTraces() {
        TailBasedTraceSampler keepSampler = new TailBasedTraceSampler(
                TailSamplingConfig.of(500, 0.2), () -> 0.15);
        keepSampler.addSpan(new TailSpan("t-fast-1", "s1", "ping", 100, 12, false));
        TailSamplingResult kept = keepSampler.completeTrace("t-fast-1");
        assertEquals(SamplingDecision.KEEP, kept.decision());
        assertEquals(SamplingReason.PROBABILISTIC_KEEP, kept.reason());

        TailBasedTraceSampler dropSampler = new TailBasedTraceSampler(
                TailSamplingConfig.of(500, 0.2), () -> 0.75);
        dropSampler.addSpan(new TailSpan("t-fast-2", "s1", "ping", 100, 12, false));
        TailSamplingResult dropped = dropSampler.completeTrace("t-fast-2");
        assertEquals(SamplingDecision.DROP, dropped.decision());
        assertEquals(SamplingReason.PROBABILISTIC_DROP, dropped.reason());
    }

    @Test
    void shouldRespectKeepOnErrorFalseConfiguration() {
        TailBasedTraceSampler sampler = new TailBasedTraceSampler(
                new TailSamplingConfig(500, 0.0, false));
        sampler.addSpan(new TailSpan("t-ignore-err", "s1", "op", 0, 20, true));

        TailSamplingResult result = sampler.completeTrace("t-ignore-err");
        assertFalse(result.isKept());
        assertEquals(SamplingReason.PROBABILISTIC_DROP, result.reason());
        assertTrue(result.hasError());
    }

    @Test
    void shouldThrowWhenCompletingUnknownOrAlreadyCompletedTrace() {
        TailBasedTraceSampler sampler = new TailBasedTraceSampler(TailSamplingConfig.of(100, 0.5));
        assertThrows(IllegalArgumentException.class, () -> sampler.completeTrace("unknown"));

        sampler.addSpan(new TailSpan("t1", "s1", "op", 0, 10, false));
        sampler.completeTrace("t1");
        assertThrows(IllegalArgumentException.class, () -> sampler.completeTrace("t1"));
    }

    @Test
    void shouldRejectInvalidConfigAndSpanParameters() {
        assertThrows(IllegalArgumentException.class, () -> TailSamplingConfig.of(0, 0.1));
        assertThrows(IllegalArgumentException.class, () -> TailSamplingConfig.of(100, -0.01));
        assertThrows(IllegalArgumentException.class, () -> TailSamplingConfig.of(100, 1.5));
        assertThrows(IllegalArgumentException.class, () -> new TailSpan("t1", "s1", "op", -1, 10, false));
        assertThrows(IllegalArgumentException.class, () -> new TailSpan("t1", "s1", "op", 0, -5, false));
    }
}
