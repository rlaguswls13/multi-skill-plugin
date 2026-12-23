package com.msp.time.watermark;

import java.time.Duration;
import java.time.Instant;
import java.util.Objects;

/**
 * Tracks monotonic event-time watermarks with configurable bounded out-of-orderness
 * and classifies late-arriving stream events.
 */
public final class StreamWatermarkTracker {

    public record Observation(Instant eventTime, Instant currentWatermark, boolean late) {}

    private final Duration maxOutOfOrderness;
    private Instant maxObservedEventTime = Instant.MIN;
    private Instant watermark = Instant.MIN;
    private long lateCount = 0L;

    public StreamWatermarkTracker(Duration maxOutOfOrderness) {
        Objects.requireNonNull(maxOutOfOrderness, "maxOutOfOrderness must not be null");
        if (maxOutOfOrderness.isNegative()) {
            throw new IllegalArgumentException("maxOutOfOrderness must be >= 0");
        }
        this.maxOutOfOrderness = maxOutOfOrderness;
    }

    public synchronized Observation observe(Instant eventTime) {
        Objects.requireNonNull(eventTime, "eventTime must not be null");
        boolean late = !watermark.equals(Instant.MIN) && eventTime.isBefore(watermark);
        if (late) {
            lateCount++;
        }
        if (eventTime.isAfter(maxObservedEventTime)) {
            maxObservedEventTime = eventTime;
            Instant candidate = eventTime.minus(maxOutOfOrderness);
            if (candidate.isAfter(watermark)) {
                watermark = candidate;
            }
        }
        return new Observation(eventTime, watermark, late);
    }

    public synchronized Instant currentWatermark() {
        return watermark;
    }

    public synchronized long lateEventCount() {
        return lateCount;
    }
}
