package com.msp.test.impactgraph;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;

/**
 * Pure Java 21 test impact analysis graph finding tests transitively affected by changed source modules.
 */
public final class TestImpactGraphAnalyzer {

    private final Map<String, Set<String>> reverseDeps = new HashMap<>();
    private final Set<String> tests = new HashSet<>();

    public TestImpactGraphAnalyzer addDependency(String dependent, String dependency) {
        Objects.requireNonNull(dependent, "dependent must not be null");
        Objects.requireNonNull(dependency, "dependency must not be null");
        reverseDeps.computeIfAbsent(dependency, k -> new HashSet<>()).add(dependent);
        return this;
    }

    public TestImpactGraphAnalyzer markTest(String testTarget) {
        tests.add(Objects.requireNonNull(testTarget, "testTarget must not be null"));
        return this;
    }

    public Set<String> impactedTests(Set<String> changedTargets) {
        Objects.requireNonNull(changedTargets, "changedTargets must not be null");
        Set<String> visited = new HashSet<>();
        Set<String> impacted = new TreeSet<>();
        Deque<String> queue = new ArrayDeque<>(changedTargets);
        while (!queue.isEmpty()) {
            String cur = queue.poll();
            if (!visited.add(cur)) continue;
            if (tests.contains(cur)) {
                impacted.add(cur);
            }
            for (String next : reverseDeps.getOrDefault(cur, Set.of())) {
                queue.add(next);
            }
        }
        return Set.copyOf(impacted);
    }
}
