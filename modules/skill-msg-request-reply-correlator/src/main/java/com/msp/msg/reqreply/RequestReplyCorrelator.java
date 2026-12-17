package com.msp.msg.reqreply;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeoutException;

/**
 * Pure Java async Request-Reply correlation ID tracker.
 * Registers pending outbound requests by correlation ID, resolves replies, and expires stale entries.
 */
public final class RequestReplyCorrelator<R> {

    private record Pending<R>(CompletableFuture<R> future, Instant expiresAt) {}

    private final Clock clock;
    private final ConcurrentHashMap<String, Pending<R>> inflight = new ConcurrentHashMap<>();

    public RequestReplyCorrelator(Clock clock) {
        this.clock = Objects.requireNonNull(clock, "clock");
    }

    public RequestReplyCorrelator() {
        this(Clock.systemUTC());
    }

    public CompletableFuture<R> register(String correlationId, Duration timeout) {
        if (correlationId == null || correlationId.isBlank()) {
            throw new IllegalArgumentException("correlationId blank");
        }
        Objects.requireNonNull(timeout, "timeout");
        CompletableFuture<R> future = new CompletableFuture<>();
        Pending<R> prev = inflight.putIfAbsent(correlationId, new Pending<>(future, clock.instant().plus(timeout)));
        if (prev != null) {
            throw new IllegalStateException("Duplicate correlationId: " + correlationId);
        }
        return future;
    }

    public boolean complete(String correlationId, R reply) {
        Pending<R> p = inflight.remove(correlationId);
        if (p == null) return false;
        return p.future().complete(reply);
    }

    public boolean fail(String correlationId, Throwable error) {
        Pending<R> p = inflight.remove(correlationId);
        if (p == null) return false;
        return p.future().completeExceptionally(error);
    }

    public int expireTimedOut() {
        Instant now = clock.instant();
        int expired = 0;
        for (var entry : inflight.entrySet()) {
            if (!now.isBefore(entry.getValue().expiresAt())) {
                if (inflight.remove(entry.getKey(), entry.getValue())) {
                    entry.getValue().future().completeExceptionally(
                            new TimeoutException("Request timed out: " + entry.getKey()));
                    expired++;
                }
            }
        }
        return expired;
    }

    public int inflightCount() {
        return inflight.size();
    }
}
