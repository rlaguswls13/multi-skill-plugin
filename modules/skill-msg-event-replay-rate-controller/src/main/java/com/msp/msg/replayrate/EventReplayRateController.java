package com.msp.msg.replayrate;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Deterministic event replay rate controller limiting how many events can be emitted per second slice.
 */
public final class EventReplayRateController {

    private final int maxEventsPerSecond;
    private long currentWindowSecond = Long.MIN_VALUE;
    private int emittedInWindow = 0;

    public EventReplayRateController(int maxEventsPerSecond) {
        if (maxEventsPerSecond <= 0) {
            throw new IllegalArgumentException("maxEventsPerSecond must be > 0");
        }
        this.maxEventsPerSecond = maxEventsPerSecond;
    }

    public synchronized <T> List<T> takeBatch(List<T> pending, long nowMillis) {
        Objects.requireNonNull(pending, "pending must not be null");
        long sec = Math.floorDiv(nowMillis, 1_000L);
        if (sec != currentWindowSecond) {
            currentWindowSecond = sec;
            emittedInWindow = 0;
        }
        int allowed = Math.max(0, maxEventsPerSecond - emittedInWindow);
        int take = Math.min(allowed, pending.size());
        emittedInWindow += take;
        return List.copyOf(new ArrayList<>(pending.subList(0, take)));
    }

    public synchronized int remainingInCurrentSecond(long nowMillis) {
        long sec = Math.floorDiv(nowMillis, 1_000L);
        return sec != currentWindowSecond ? maxEventsPerSecond : Math.max(0, maxEventsPerSecond - emittedInWindow);
    }
}
