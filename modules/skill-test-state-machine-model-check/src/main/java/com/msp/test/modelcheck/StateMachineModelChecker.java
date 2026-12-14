package com.msp.test.modelcheck;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.function.Predicate;

/**
 * Exhaustive BFS state-space model checker that explores reachable states up to a state cap,
 * verifies safety invariants with shortest counterexample traces, and detects deadlock states.
 */
public final class StateMachineModelChecker {

    public record CheckReport<S>(
            boolean invariantHeld,
            int exploredStates,
            List<S> counterexampleTrace,
            List<S> deadlockStates) {
        public CheckReport {
            counterexampleTrace = List.copyOf(counterexampleTrace);
            deadlockStates = List.copyOf(deadlockStates);
        }
    }

    private StateMachineModelChecker() {}

    public static <S> CheckReport<S> check(
            S initialState,
            Function<S, List<S>> nextStatesFn,
            Predicate<S> safetyInvariant,
            int maxStates) {
        Objects.requireNonNull(initialState, "initialState");
        Objects.requireNonNull(nextStatesFn, "nextStatesFn");
        Objects.requireNonNull(safetyInvariant, "safetyInvariant");
        if (maxStates <= 0) throw new IllegalArgumentException("maxStates must be positive");

        Map<S, S> parent = new LinkedHashMap<>();
        Deque<S> queue = new ArrayDeque<>();
        List<S> deadlocks = new ArrayList<>();

        parent.put(initialState, null);
        queue.add(initialState);

        while (!queue.isEmpty() && parent.size() <= maxStates) {
            S cur = queue.poll();
            if (!safetyInvariant.test(cur)) {
                return new CheckReport<>(false, parent.size(), reconstructTrace(parent, cur), deadlocks);
            }
            List<S> nexts = nextStatesFn.apply(cur);
            if (nexts == null || nexts.isEmpty()) {
                deadlocks.add(cur);
            } else {
                for (S n : nexts) {
                    if (!parent.containsKey(n) && parent.size() < maxStates) {
                        parent.put(n, cur);
                        queue.add(n);
                    }
                }
            }
        }
        return new CheckReport<>(true, parent.size(), List.of(), deadlocks);
    }

    private static <S> List<S> reconstructTrace(Map<S, S> parent, S badState) {
        List<S> trace = new ArrayList<>();
        S cur = badState;
        while (cur != null) {
            trace.add(cur);
            cur = parent.get(cur);
        }
        java.util.Collections.reverse(trace);
        return trace;
    }
}
