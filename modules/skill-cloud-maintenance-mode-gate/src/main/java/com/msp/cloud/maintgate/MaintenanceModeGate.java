package com.msp.cloud.maintgate;

import java.time.Duration;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArraySet;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Thread-safe maintenance mode gate supporting instant enable/disable, admin bypass IPs
 * and bypass tokens, and standardized HTTP 503 + {@code Retry-After} rejection decisions.
 */
public final class MaintenanceModeGate {

    public record MaintenanceState(boolean active, String message, Duration retryAfter) {}

    public record GateDecision(boolean allowed, int httpStatus, String message, long retryAfterSeconds) {}

    private final AtomicReference<MaintenanceState> state = new AtomicReference<>(
            new MaintenanceState(false, "", Duration.ZERO));
    private final Set<String> bypassIps = new CopyOnWriteArraySet<>();
    private final Set<String> bypassTokens = new CopyOnWriteArraySet<>();

    public MaintenanceModeGate allowBypassIp(String ip) {
        bypassIps.add(Objects.requireNonNull(ip, "ip cannot be null"));
        return this;
    }

    public MaintenanceModeGate allowBypassToken(String token) {
        bypassTokens.add(Objects.requireNonNull(token, "token cannot be null"));
        return this;
    }

    public void enable(String message, Duration retryAfter) {
        Objects.requireNonNull(message, "message cannot be null");
        Objects.requireNonNull(retryAfter, "retryAfter cannot be null");
        state.set(new MaintenanceState(true, message, retryAfter));
    }

    public void disable() {
        state.set(new MaintenanceState(false, "", Duration.ZERO));
    }

    public boolean isMaintenanceActive() {
        return state.get().active();
    }

    public GateDecision evaluate(String clientIp, String bypassToken) {
        MaintenanceState s = state.get();
        if (!s.active()) {
            return new GateDecision(true, 200, "OK", 0);
        }
        if ((clientIp != null && bypassIps.contains(clientIp))
                || (bypassToken != null && bypassTokens.contains(bypassToken))) {
            return new GateDecision(true, 200, "BYPASS", 0);
        }
        return new GateDecision(false, 503, s.message(), Math.max(0L, s.retryAfter().toSeconds()));
    }
}
