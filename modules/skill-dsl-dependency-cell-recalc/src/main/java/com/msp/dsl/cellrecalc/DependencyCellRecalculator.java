package com.msp.dsl.cellrecalc;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;

/**
 * Tracks reactive cell dependencies as a DAG, detects circular references, and performs
 * topologically ordered incremental recalculation when source cells change.
 */
public final class DependencyCellRecalculator {

    private final Map<String, Double> values = new LinkedHashMap<>();
    private final Map<String, Set<String>> dependencies = new LinkedHashMap<>();
    private final Map<String, Set<String>> dependents = new LinkedHashMap<>();
    private final Map<String, Function<Map<String, Double>, Double>> formulas = new LinkedHashMap<>();

    public void setConstant(String cellId, double value) {
        Objects.requireNonNull(cellId, "cellId");
        clearDependencies(cellId);
        formulas.remove(cellId);
        values.put(cellId, value);
        recalculateFrom(cellId);
    }

    public void setFormula(String cellId, Set<String> dependsOn, Function<Map<String, Double>, Double> evaluator) {
        Objects.requireNonNull(cellId, "cellId");
        Objects.requireNonNull(dependsOn, "dependsOn");
        Objects.requireNonNull(evaluator, "evaluator");
        clearDependencies(cellId);
        Set<String> deps = new LinkedHashSet<>(dependsOn);
        dependencies.put(cellId, deps);
        for (String d : deps) {
            dependents.computeIfAbsent(d, k -> new LinkedHashSet<>()).add(cellId);
        }
        if (hasCycle(cellId)) {
            clearDependencies(cellId);
            throw new IllegalStateException("Circular cell reference detected involving " + cellId);
        }
        formulas.put(cellId, evaluator);
        recalculateFrom(cellId);
    }

    public double valueOf(String cellId) {
        Double v = values.get(cellId);
        if (v == null) throw new IllegalArgumentException("Unknown cell: " + cellId);
        return v;
    }

    public Map<String, Double> snapshot() { return Map.copyOf(values); }

    private void recalculateFrom(String root) {
        // Collect affected subgraph
        Set<String> affected = new LinkedHashSet<>();
        Deque<String> q = new ArrayDeque<>();
        if (formulas.containsKey(root)) { affected.add(root); q.add(root); }
        else {
            for (String dep : dependents.getOrDefault(root, Set.of())) {
                if (affected.add(dep)) q.add(dep);
            }
        }
        while (!q.isEmpty()) {
            String cur = q.poll();
            for (String next : dependents.getOrDefault(cur, Set.of())) {
                if (affected.add(next)) q.add(next);
            }
        }

        // Topological sort within affected set
        Map<String, Integer> inDegree = new HashMap<>();
        for (String c : affected) inDegree.put(c, 0);
        for (String c : affected) {
            for (String dep : dependencies.getOrDefault(c, Set.of())) {
                if (affected.contains(dep)) inDegree.merge(c, 1, Integer::sum);
            }
        }
        Deque<String> ready = new ArrayDeque<>();
        inDegree.forEach((k, v) -> { if (v == 0) ready.add(k); });

        List<String> order = new ArrayList<>(affected.size());
        while (!ready.isEmpty()) {
            String cur = ready.poll();
            order.add(cur);
            for (String next : dependents.getOrDefault(cur, Set.of())) {
                if (affected.contains(next)) {
                    int rem = inDegree.merge(next, -1, Integer::sum);
                    if (rem == 0) ready.add(next);
                }
            }
        }

        for (String cell : order) {
            Function<Map<String, Double>, Double> fn = formulas.get(cell);
            if (fn != null) values.put(cell, fn.apply(Map.copyOf(values)));
        }
    }

    private boolean hasCycle(String start) {
        Set<String> visited = new LinkedHashSet<>();
        Deque<String> stack = new ArrayDeque<>();
        stack.push(start);
        while (!stack.isEmpty()) {
            String cur = stack.pop();
            for (String next : dependents.getOrDefault(cur, Set.of())) {
                if (next.equals(start)) return true;
                if (visited.add(next)) stack.push(next);
            }
        }
        return false;
    }

    private void clearDependencies(String cellId) {
        Set<String> old = dependencies.remove(cellId);
        if (old != null) {
            for (String d : old) {
                Set<String> set = dependents.get(d);
                if (set != null) set.remove(cellId);
            }
        }
    }
}
