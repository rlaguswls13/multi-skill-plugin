package com.msp.time.tumblingwin;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Assigns event timestamps to epoch-aligned Tumbling (fixed non-overlapping) or
 * Hopping (fixed size with slide step) time windows.
 */
public final class TumblingHoppingWindowAssigner {

    public record TimeWindow(Instant start, Instant end) {}

    private TumblingHoppingWindowAssigner() {
    }

    public static TimeWindow assignTumbling(Instant eventTime, Duration windowSize) {
        Objects.requireNonNull(eventTime, "eventTime must not be null");
        long sizeMs = requirePositiveMillis(windowSize, "windowSize");
        long epochMs = eventTime.toEpochMilli();
        long startMs = Math.floorDiv(epochMs, sizeMs) * sizeMs;
        return new TimeWindow(Instant.ofEpochMilli(startMs), Instant.ofEpochMilli(startMs + sizeMs));
    }

    public static List<TimeWindow> assignHopping(Instant eventTime, Duration windowSize, Duration slideStep) {
        Objects.requireNonNull(eventTime, "eventTime must not be null");
        long sizeMs = requirePositiveMillis(windowSize, "windowSize");
        long slideMs = requirePositiveMillis(slideStep, "slideStep");
        if (slideMs > sizeMs) {
            throw new IllegalArgumentException("slideStep must be <= windowSize");
        }
        long epochMs = eventTime.toEpochMilli();
        long lastStart = Math.floorDiv(epochMs, slideMs) * slideMs;
        List<TimeWindow> windows = new ArrayList<>();
        for (long start = lastStart; start > epochMs - sizeMs; start -= slideMs) {
            windows.add(new TimeWindow(Instant.ofEpochMilli(start), Instant.ofEpochMilli(start + sizeMs)));
        }
        return List.copyOf(windows);
    }

    private static long requirePositiveMillis(Duration d, String name) {
        Objects.requireNonNull(d, name + " must not be null");
        long ms = d.toMillis();
        if (ms <= 0) throw new IllegalArgumentException(name + " must be > 0ms");
        return ms;
    }
}
