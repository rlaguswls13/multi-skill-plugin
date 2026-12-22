package com.msp.cloud.readonly;

import java.time.Clock;
import java.time.Instant;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Graceful read-only degradation switch allowing safe read methods ({@code GET}, {@code HEAD}, {@code OPTIONS})
 * while rejecting mutating write operations during primary database failover or maintenance.
 */
public final class ReadOnlyDegradeSwitch {

    private static final Set<String> SAFE_READ_METHODS = Set.of("GET", "HEAD", "OPTIONS");

    public record SwitchState(boolean readOnly, String reason, Instant changedAt) {}

    public record Decision(boolean permitted, int httpStatus, String reason) {}

    private final Clock clock;
    private final AtomicReference<SwitchState> state;

    public ReadOnlyDegradeSwitch(Clock clock) {
        this.clock = Objects.requireNonNull(clock, "clock cannot be null");
        this.state = new AtomicReference<>(new SwitchState(false, "NORMAL", clock.instant()));
    }

    public void enterReadOnly(String reason) {
        Objects.requireNonNull(reason, "reason cannot be null");
        state.set(new SwitchState(true, reason, clock.instant()));
    }

    public void restoreReadWrite() {
        state.set(new SwitchState(false, "NORMAL", clock.instant()));
    }

    public SwitchState currentState() {
        return state.get();
    }

    public Decision evaluateHttpMethod(String httpMethod) {
        Objects.requireNonNull(httpMethod, "httpMethod cannot be null");
        SwitchState s = state.get();
        if (!s.readOnly()) {
            return new Decision(true, 200, "NORMAL");
        }
        String upper = httpMethod.trim().toUpperCase(Locale.ROOT);
        if (SAFE_READ_METHODS.contains(upper)) {
            return new Decision(true, 200, "READ_ONLY_ALLOWED");
        }
        return new Decision(false, 503, s.reason());
    }
}
