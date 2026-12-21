package com.msp.cloud.lifecycle;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Pure Java DAG-ordered Module Lifecycle Graph.
 * Starts modules in topological dependency order and stops them in strict reverse order,
 * rolling back already-started modules if any startup hook fails.
 */
public final class ModuleLifecycleGraph {

    private record ModuleEntry(String name, Set<String> dependsOn, Runnable onStart, Runnable onStop) {}

    private final Map<String, ModuleEntry> modules = new LinkedHashMap<>();
    private final List<String> startedOrder = new ArrayList<>();

    public ModuleLifecycleGraph register(String name, Set<String> dependsOn, Runnable onStart, Runnable onStop) {
        if (name == null || name.isBlank()) throw new IllegalArgumentException("name blank");
        Objects.requireNonNull(onStart, "onStart");
        Objects.requireNonNull(onStop, "onStop");
        Set<String> deps = dependsOn == null ? Set.of() : Collections.unmodifiableSet(new LinkedHashSet<>(dependsOn));
        modules.put(name, new ModuleEntry(name, deps, onStart, onStop));
        return this;
    }

    public List<String> startAll() {
        List<String> order = topologicalOrder();
        startedOrder.clear();
        for (String name : order) {
            try {
                modules.get(name).onStart().run();
                startedOrder.add(name);
            } catch (RuntimeException ex) {
                stopStartedInReverse();
                throw ex;
            }
        }
        return List.copyOf(startedOrder);
    }

    public List<String> stopAll() {
        return stopStartedInReverse();
    }

    private List<String> stopStartedInReverse() {
        List<String> stopped = new ArrayList<>();
        for (int i = startedOrder.size() - 1; i >= 0; i--) {
            String name = startedOrder.get(i);
            modules.get(name).onStop().run();
            stopped.add(name);
        }
        startedOrder.clear();
        return List.copyOf(stopped);
    }

    public List<String> topologicalOrder() {
        Map<String, Integer> inDegree = new LinkedHashMap<>();
        Map<String, List<String>> dependents = new LinkedHashMap<>();
        for (var e : modules.entrySet()) {
            inDegree.put(e.getKey(), 0);
            dependents.put(e.getKey(), new ArrayList<>());
        }
        for (var e : modules.entrySet()) {
            for (String dep : e.getValue().dependsOn()) {
                if (!modules.containsKey(dep)) {
                    throw new IllegalArgumentException("Unknown dependency '" + dep + "' for module " + e.getKey());
                }
                dependents.get(dep).add(e.getKey());
                inDegree.merge(e.getKey(), 1, Integer::sum);
            }
        }
        Deque<String> queue = new ArrayDeque<>();
        for (var e : inDegree.entrySet()) {
            if (e.getValue() == 0) queue.addLast(e.getKey());
        }
        List<String> order = new ArrayList<>();
        while (!queue.isEmpty()) {
            String cur = queue.pollFirst();
            order.add(cur);
            for (String next : dependents.get(cur)) {
                int rem = inDegree.merge(next, -1, Integer::sum);
                if (rem == 0) queue.addLast(next);
            }
        }
        if (order.size() != modules.size()) {
            throw new IllegalStateException("Cycle detected in module lifecycle graph");
        }
        return List.copyOf(order);
    }
}
