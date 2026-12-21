package com.msp.test.idempprobe;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Supplier;

/**
 * Pure Java Idempotency Contract Test Probe.
 * Invokes an operation {@code repeatCount} times and verifies that all results and captured state snapshots
 * remain equal after the first execution.
 */
public final class IdempotencyContractProbe {

    public record ProbeReport<R, S>(boolean idempotent, R firstResult, S firstState, List<String> violations) {}

    private IdempotencyContractProbe() {
    }

    public static <R, S> ProbeReport<R, S> verify(
            int repeatCount,
            Supplier<R> operation,
            Supplier<S> stateSnapshotter
    ) {
        if (repeatCount < 2) throw new IllegalArgumentException("repeatCount must be >= 2");
        Objects.requireNonNull(operation, "operation");
        Objects.requireNonNull(stateSnapshotter, "stateSnapshotter");

        R firstResult = operation.get();
        S firstState = stateSnapshotter.get();
        List<String> violations = new ArrayList<>();

        for (int i = 2; i <= repeatCount; i++) {
            R nextResult = operation.get();
            S nextState = stateSnapshotter.get();
            if (!Objects.equals(firstResult, nextResult)) {
                violations.add("Run #" + i + " result diverged: expected=" + firstResult + ", actual=" + nextResult);
            }
            if (!Objects.equals(firstState, nextState)) {
                violations.add("Run #" + i + " state diverged: expected=" + firstState + ", actual=" + nextState);
            }
        }
        return new ProbeReport<>(violations.isEmpty(), firstResult, firstState, List.copyOf(violations));
    }
}
