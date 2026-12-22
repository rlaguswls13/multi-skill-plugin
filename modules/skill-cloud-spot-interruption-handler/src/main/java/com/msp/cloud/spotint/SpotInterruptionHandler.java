package com.msp.cloud.spotint;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Handles cloud Spot/Preemptible VM interruption notices by executing registered checkpoint
 * and graceful drain hooks in order while isolating hook failures.
 */
public final class SpotInterruptionHandler {

    public record DrainHook(String name, Runnable action) {
        public DrainHook {
            Objects.requireNonNull(name, "name cannot be null");
            Objects.requireNonNull(action, "action cannot be null");
        }
    }

    public record InterruptionReport(
            Instant terminationAt,
            List<String> succeededHooks,
            List<String> failedHooks,
            boolean alreadyHandled) {
        public boolean allSucceeded() {
            return failedHooks.isEmpty();
        }
    }

    private final List<DrainHook> hooks = new CopyOnWriteArrayList<>();
    private final AtomicBoolean interrupted = new AtomicBoolean(false);

    public SpotInterruptionHandler registerHook(String name, Runnable action) {
        hooks.add(new DrainHook(name, action));
        return this;
    }

    public boolean isInterrupted() {
        return interrupted.get();
    }

    public InterruptionReport onInterruptionNotice(Instant terminationAt) {
        Objects.requireNonNull(terminationAt, "terminationAt cannot be null");
        if (!interrupted.compareAndSet(false, true)) {
            return new InterruptionReport(terminationAt, List.of(), List.of(), true);
        }
        List<String> ok = new ArrayList<>();
        List<String> failed = new ArrayList<>();
        for (DrainHook hook : hooks) {
            try {
                hook.action().run();
                ok.add(hook.name());
            } catch (Exception e) {
                failed.add(hook.name() + ": " + e.getMessage());
            }
        }
        return new InterruptionReport(terminationAt, List.copyOf(ok), List.copyOf(failed), false);
    }
}
