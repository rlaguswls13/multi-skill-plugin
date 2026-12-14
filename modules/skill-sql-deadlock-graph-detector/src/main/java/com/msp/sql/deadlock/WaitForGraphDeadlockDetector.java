package com.msp.sql.deadlock;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/**
 * Transaction Wait-For-Graph deadlock cycle detector and victim selector (Pure Java 21).
 */
public final class WaitForGraphDeadlockDetector {

    public record DeadlockCycle(List<String> transactionChain, String recommendedVictim) {
    }

    private final Map<String, Set<String>> waitFor = new LinkedHashMap<>();
    private final Map<String, Long> txAgePriority = new LinkedHashMap<>();

    public synchronized void registerTransaction(String txId, long startedAtEpochMillis) {
        Objects.requireNonNull(txId, "txId");
        txAgePriority.putIfAbsent(txId, startedAtEpochMillis);
        waitFor.computeIfAbsent(txId, k -> new LinkedHashSet<>());
    }

    public synchronized void addWaitEdge(String waitingTx, String holdingTx) {
        Objects.requireNonNull(waitingTx, "waitingTx");
        Objects.requireNonNull(holdingTx, "holdingTx");
        waitFor.computeIfAbsent(waitingTx, k -> new LinkedHashSet<>()).add(holdingTx);
        waitFor.computeIfAbsent(holdingTx, k -> new LinkedHashSet<>());
    }

    public synchronized void removeTransaction(String txId) {
        waitFor.remove(txId);
        txAgePriority.remove(txId);
        for (Set<String> edges : waitFor.values()) {
            edges.remove(txId);
        }
    }

    public synchronized Optional<DeadlockCycle> detectDeadlock() {
        Set<String> visited = new LinkedHashSet<>();
        Set<String> inStack = new LinkedHashSet<>();
        List<String> path = new ArrayList<>();

        for (String node : waitFor.keySet()) {
            if (!visited.contains(node)) {
                List<String> cycle = dfs(node, visited, inStack, path);
                if (cycle != null) {
                    String victim = pickYoungestVictim(cycle);
                    return Optional.of(new DeadlockCycle(Collections.unmodifiableList(cycle), victim));
                }
            }
        }
        return Optional.empty();
    }

    private List<String> dfs(String node, Set<String> visited, Set<String> inStack, List<String> path) {
        visited.add(node);
        inStack.add(node);
        path.add(node);

        for (String next : waitFor.getOrDefault(node, Set.of())) {
            if (!visited.contains(next)) {
                List<String> found = dfs(next, visited, inStack, path);
                if (found != null) return found;
            } else if (inStack.contains(next)) {
                int idx = path.indexOf(next);
                List<String> cycle = new ArrayList<>(path.subList(idx, path.size()));
                cycle.add(next);
                return cycle;
            }
        }

        path.remove(path.size() - 1);
        inStack.remove(node);
        return null;
    }

    private String pickYoungestVictim(List<String> cycle) {
        String victim = cycle.get(0);
        long newestTs = txAgePriority.getOrDefault(victim, Long.MIN_VALUE);
        for (int i = 1; i < cycle.size() - 1; i++) {
            String candidate = cycle.get(i);
            long ts = txAgePriority.getOrDefault(candidate, Long.MIN_VALUE);
            if (ts > newestTs || (ts == newestTs && candidate.compareTo(victim) > 0)) {
                newestTs = ts;
                victim = candidate;
            }
        }
        return victim;
    }
}
