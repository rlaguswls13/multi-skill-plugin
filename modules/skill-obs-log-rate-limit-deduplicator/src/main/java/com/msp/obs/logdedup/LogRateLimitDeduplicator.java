package com.msp.obs.logdedup;

import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.LongSupplier;

/**
 * Thread-safe log flood deduplicator that allows up to {@code burstLimit} emissions per key within
 * each tumbling window, suppresses excess duplicates, and emits a suppressed-count summary on the
 * next window (or via explicit flush).
 */
public final class LogRateLimitDeduplicator {

    private final LogRateLimitConfig config;
    private final LongSupplier clockMillis;
    private final LinkedHashMap<String, WindowState> states;
    private long totalEmitted;
    private long totalSuppressed;

    public LogRateLimitDeduplicator(long windowMillis, int burstLimit) {
        this(LogRateLimitConfig.of(windowMillis, burstLimit), System::currentTimeMillis);
    }

    public LogRateLimitDeduplicator(LogRateLimitConfig config) {
        this(config, System::currentTimeMillis);
    }

    public LogRateLimitDeduplicator(LogRateLimitConfig config, LongSupplier clockMillis) {
        this.config = Objects.requireNonNull(config, "config must not be null");
        this.clockMillis = Objects.requireNonNull(clockMillis, "clockMillis must not be null");
        this.states = new LinkedHashMap<>(Math.min(config.maxTrackedKeys(), 256), 0.75f, true);
    }

    public synchronized LogEmitDecision evaluate(String logKey) {
        if (logKey == null || logKey.isEmpty()) {
            throw new IllegalArgumentException("logKey must not be null or empty");
        }
        long now = clockMillis.getAsLong();
        WindowState state = states.get(logKey);

        if (state == null) {
            evictIfNeeded(now);
            state = new WindowState(now, 1L, 0L);
            states.put(logKey, state);
            totalEmitted++;
            return new LogEmitDecision(DeduplicationDecision.EMIT, logKey, 0L, 1L);
        }

        if (now - state.windowStartMillis >= config.windowMillis()) {
            long prevSuppressed = state.suppressedInWindow;
            state.windowStartMillis = now;
            state.emittedInWindow = 1L;
            state.suppressedInWindow = 0L;
            totalEmitted++;
            return new LogEmitDecision(DeduplicationDecision.EMIT, logKey, prevSuppressed, 1L);
        }

        if (state.emittedInWindow < config.burstLimit()) {
            state.emittedInWindow++;
            totalEmitted++;
            return new LogEmitDecision(DeduplicationDecision.EMIT, logKey, 0L, state.emittedInWindow);
        }

        state.suppressedInWindow++;
        totalSuppressed++;
        return new LogEmitDecision(DeduplicationDecision.SUPPRESS, logKey, 0L, state.emittedInWindow);
    }

    public LogEmitDecision logIfAllowed(String logKey, String message, Consumer<String> sink) {
        Objects.requireNonNull(sink, "sink must not be null");
        LogEmitDecision decision = evaluate(logKey);
        if (decision.shouldEmit()) {
            sink.accept(decision.formatMessage(message));
        }
        return decision;
    }

    /**
     * Flushes suppressed-count summaries for keys whose window has already elapsed.
     */
    public synchronized int flushExpiredSuppressedSummaries(BiConsumer<String, Long> summarySink) {
        Objects.requireNonNull(summarySink, "summarySink must not be null");
        long now = clockMillis.getAsLong();
        int flushed = 0;
        Iterator<Map.Entry<String, WindowState>> it = states.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<String, WindowState> entry = it.next();
            WindowState state = entry.getValue();
            if (now - state.windowStartMillis >= config.windowMillis()) {
                if (state.suppressedInWindow > 0) {
                    summarySink.accept(entry.getKey(), state.suppressedInWindow);
                    flushed++;
                }
                it.remove();
            }
        }
        return flushed;
    }

    public synchronized long totalEmitted() {
        return totalEmitted;
    }

    public synchronized long totalSuppressed() {
        return totalSuppressed;
    }

    public synchronized int trackedKeyCount() {
        return states.size();
    }

    public synchronized void reset() {
        states.clear();
        totalEmitted = 0L;
        totalSuppressed = 0L;
    }

    private void evictIfNeeded(long now) {
        if (states.size() < config.maxTrackedKeys()) {
            return;
        }
        // First purge expired entries
        Iterator<Map.Entry<String, WindowState>> it = states.entrySet().iterator();
        while (it.hasNext() && states.size() >= config.maxTrackedKeys()) {
            if (now - it.next().getValue().windowStartMillis >= config.windowMillis()) {
                it.remove();
            }
        }
        // If still full, evict least-recently-used entry
        if (states.size() >= config.maxTrackedKeys()) {
            Iterator<Map.Entry<String, WindowState>> lru = states.entrySet().iterator();
            if (lru.hasNext()) {
                lru.next();
                lru.remove();
            }
        }
    }

    private static final class WindowState {
        long windowStartMillis;
        long emittedInWindow;
        long suppressedInWindow;

        WindowState(long windowStartMillis, long emittedInWindow, long suppressedInWindow) {
            this.windowStartMillis = windowStartMillis;
            this.emittedInWindow = emittedInWindow;
            this.suppressedInWindow = suppressedInWindow;
        }
    }
}
