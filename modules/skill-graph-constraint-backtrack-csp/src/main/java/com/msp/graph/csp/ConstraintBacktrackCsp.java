package com.msp.graph.csp;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.BiPredicate;

/**
 * Pure Java Backtracking Constraint Satisfaction Problem (CSP) solver.
 * Supports arbitrary variable domains, binary constraints, and Minimum Remaining Values (MRV) heuristic.
 */
public final class ConstraintBacktrackCsp<V, D> {

    private record BinaryConstraint<V, D>(V other, BiPredicate<D, D> predicate) {}

    private final Map<V, List<D>> domains = new LinkedHashMap<>();
    private final Map<V, List<BinaryConstraint<V, D>>> constraints = new LinkedHashMap<>();

    public ConstraintBacktrackCsp<V, D> addVariable(V variable, List<D> domain) {
        Objects.requireNonNull(variable, "variable");
        if (domain == null || domain.isEmpty()) throw new IllegalArgumentException("domain must not be empty");
        domains.put(variable, List.copyOf(domain));
        constraints.computeIfAbsent(variable, k -> new ArrayList<>());
        return this;
    }

    public ConstraintBacktrackCsp<V, D> addConstraint(V varA, V varB, BiPredicate<D, D> predicate) {
        Objects.requireNonNull(predicate, "predicate");
        if (!domains.containsKey(varA) || !domains.containsKey(varB)) {
            throw new IllegalArgumentException("Both variables must be registered first");
        }
        constraints.get(varA).add(new BinaryConstraint<>(varB, predicate));
        constraints.get(varB).add(new BinaryConstraint<>(varA, (b, a) -> predicate.test(a, b)));
        return this;
    }

    public ConstraintBacktrackCsp<V, D> addAllDifferent(List<V> vars) {
        for (int i = 0; i < vars.size(); i++) {
            for (int j = i + 1; j < vars.size(); j++) {
                addConstraint(vars.get(i), vars.get(j), (a, b) -> !Objects.equals(a, b));
            }
        }
        return this;
    }

    public Optional<Map<V, D>> solve() {
        Map<V, D> assignment = new LinkedHashMap<>();
        if (backtrack(assignment)) {
            return Optional.of(Collections.unmodifiableMap(assignment));
        }
        return Optional.empty();
    }

    private boolean backtrack(Map<V, D> assignment) {
        if (assignment.size() == domains.size()) return true;
        V nextVar = selectUnassignedMrv(assignment);
        for (D value : domains.get(nextVar)) {
            if (isConsistent(nextVar, value, assignment)) {
                assignment.put(nextVar, value);
                if (backtrack(assignment)) return true;
                assignment.remove(nextVar);
            }
        }
        return false;
    }

    private V selectUnassignedMrv(Map<V, D> assignment) {
        V best = null;
        int bestCount = Integer.MAX_VALUE;
        for (var e : domains.entrySet()) {
            if (assignment.containsKey(e.getKey())) continue;
            int legal = 0;
            for (D val : e.getValue()) {
                if (isConsistent(e.getKey(), val, assignment)) legal++;
            }
            if (legal < bestCount) {
                bestCount = legal;
                best = e.getKey();
            }
        }
        return best;
    }

    private boolean isConsistent(V var, D value, Map<V, D> assignment) {
        for (BinaryConstraint<V, D> c : constraints.get(var)) {
            if (assignment.containsKey(c.other())) {
                if (!c.predicate().test(value, assignment.get(c.other()))) {
                    return false;
                }
            }
        }
        return true;
    }
}
