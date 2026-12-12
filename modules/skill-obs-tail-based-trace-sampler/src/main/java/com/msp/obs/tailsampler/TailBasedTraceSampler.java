package com.msp.obs.tailsampler;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.DoubleSupplier;

/**
 * Thread-safe tail-based trace sampler buffering spans per trace until completion and deciding
 * {@link SamplingDecision#KEEP} or {@link SamplingDecision#DROP} based on:
 * <ol>
 *   <li>Error status (if {@code keepOnError} is enabled)</li>
 *   <li>Trace latency threshold ({@code traceDurationMs >= maxDurationMs})</li>
 *   <li>Fallback probabilistic sample rate</li>
 * </ol>
 */
public final class TailBasedTraceSampler {

    private final TailSamplingConfig config;
    private final DoubleSupplier randomSupplier;
    private final ConcurrentHashMap<String, List<TailSpan>> pendingByTrace = new ConcurrentHashMap<>();

    public TailBasedTraceSampler(TailSamplingConfig config) {
        this(config, () -> ThreadLocalRandom.current().nextDouble());
    }

    public TailBasedTraceSampler(TailSamplingConfig config, DoubleSupplier randomSupplier) {
        this.config = Objects.requireNonNull(config, "config must not be null");
        this.randomSupplier = Objects.requireNonNull(randomSupplier, "randomSupplier must not be null");
    }

    public void addSpan(TailSpan span) {
        Objects.requireNonNull(span, "span must not be null");
        pendingByTrace.compute(span.traceId(), (id, list) -> {
            List<TailSpan> target = (list == null) ? new ArrayList<>() : list;
            target.add(span);
            return target;
        });
    }

    public TailSamplingResult completeTrace(String traceId) {
        if (traceId == null || traceId.isBlank()) {
            throw new IllegalArgumentException("traceId must not be null or blank");
        }
        List<TailSpan> spans = pendingByTrace.remove(traceId);
        if (spans == null || spans.isEmpty()) {
            throw new IllegalArgumentException("No buffered spans found for traceId: " + traceId);
        }

        boolean hasError = false;
        long minStart = Long.MAX_VALUE;
        long maxEnd = Long.MIN_VALUE;
        long maxSingleDuration = 0L;

        for (TailSpan span : spans) {
            if (span.error()) {
                hasError = true;
            }
            if (span.startTimeMs() < minStart) {
                minStart = span.startTimeMs();
            }
            if (span.endTimeMs() > maxEnd) {
                maxEnd = span.endTimeMs();
            }
            if (span.durationMs() > maxSingleDuration) {
                maxSingleDuration = span.durationMs();
            }
        }

        long traceDurationMs = Math.max(maxEnd - minStart, maxSingleDuration);

        SamplingDecision decision;
        SamplingReason reason;

        if (config.keepOnError() && hasError) {
            decision = SamplingDecision.KEEP;
            reason = SamplingReason.ERROR_DETECTED;
        } else if (traceDurationMs >= config.maxDurationMs()) {
            decision = SamplingDecision.KEEP;
            reason = SamplingReason.LATENCY_THRESHOLD_EXCEEDED;
        } else if (config.fallbackSampleRate() >= 1.0) {
            decision = SamplingDecision.KEEP;
            reason = SamplingReason.PROBABILISTIC_KEEP;
        } else if (config.fallbackSampleRate() <= 0.0) {
            decision = SamplingDecision.DROP;
            reason = SamplingReason.PROBABILISTIC_DROP;
        } else {
            double roll = randomSupplier.getAsDouble();
            if (roll < config.fallbackSampleRate()) {
                decision = SamplingDecision.KEEP;
                reason = SamplingReason.PROBABILISTIC_KEEP;
            } else {
                decision = SamplingDecision.DROP;
                reason = SamplingReason.PROBABILISTIC_DROP;
            }
        }

        return new TailSamplingResult(traceId, decision, reason, traceDurationMs, hasError, spans);
    }

    public int pendingTraceCount() {
        return pendingByTrace.size();
    }

    public int pendingSpanCount(String traceId) {
        List<TailSpan> list = pendingByTrace.get(traceId);
        return list == null ? 0 : list.size();
    }

    public TailSamplingConfig config() {
        return config;
    }
}
