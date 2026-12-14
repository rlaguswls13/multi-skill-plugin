package com.msp.test.linearize;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * Wing-Gong history linearizability checker verifying whether a concurrent execution history
 * admits a valid sequential linearization against a reference state machine (Pure Java 21).
 */
public final class LinearizabilityChecker {

    public record HistoryOp<I, O>(String opId, long startTime, long endTime, I input, O output) {
        public HistoryOp {
            Objects.requireNonNull(opId, "opId");
            if (endTime < startTime) throw new IllegalArgumentException("endTime < startTime");
        }
    }

    public record Transition<S, O>(S nextState, O expectedOutput) {
    }

    @FunctionalInterface
    public interface ReferenceModel<S, I, O> {
        Transition<S, O> step(S currentState, I input);
    }

    public record CheckResult(boolean linearizable, List<String> witnessOrder) {
    }

    private LinearizabilityChecker() {
    }

    public static <S, I, O> CheckResult check(List<HistoryOp<I, O>> history, S initialState,
                                              ReferenceModel<S, I, O> model) {
        Objects.requireNonNull(history, "history");
        Objects.requireNonNull(model, "model");
        if (history.isEmpty()) return new CheckResult(true, List.of());

        List<HistoryOp<I, O>> ops = new ArrayList<>(history);
        ops.sort(Comparator.comparingLong(HistoryOp::endTime));
        int n = ops.size();
        boolean[] used = new boolean[n];
        List<String> path = new ArrayList<>(n);
        Set<String> failedMemo = new HashSet<>();

        boolean ok = dfs(ops, used, 0, initialState, model, path, failedMemo);
        return ok ? new CheckResult(true, List.copyOf(path)) : new CheckResult(false, List.of());
    }

    private static <S, I, O> boolean dfs(List<HistoryOp<I, O>> ops, boolean[] used, int depth,
                                         S state, ReferenceModel<S, I, O> model,
                                         List<String> path, Set<String> failedMemo) {
        int n = ops.size();
        if (depth == n) return true;

        String memoKey = buildMask(used) + "|" + Objects.hashCode(state);
        if (failedMemo.contains(memoKey)) return false;

        // Find minimum endTime among remaining operations (linearizable next op must start <= minEnd)
        long minEnd = Long.MAX_VALUE;
        for (int i = 0; i < n; i++) {
            if (!used[i]) {
                minEnd = Math.min(minEnd, ops.get(i).endTime());
            }
        }

        for (int i = 0; i < n; i++) {
            if (used[i]) continue;
            HistoryOp<I, O> op = ops.get(i);
            if (op.startTime() > minEnd) continue; // violates real-time precedence

            Transition<S, O> tr = model.step(state, op.input());
            if (Objects.equals(tr.expectedOutput(), op.output())) {
                used[i] = true;
                path.add(op.opId());
                if (dfs(ops, used, depth + 1, tr.nextState(), model, path, failedMemo)) {
                    return true;
                }
                path.remove(path.size() - 1);
                used[i] = false;
            }
        }
        failedMemo.add(memoKey);
        return false;
    }

    private static String buildMask(boolean[] used) {
        StringBuilder sb = new StringBuilder(used.length);
        for (boolean b : used) sb.append(b ? '1' : '0');
        return sb.toString();
    }
}
