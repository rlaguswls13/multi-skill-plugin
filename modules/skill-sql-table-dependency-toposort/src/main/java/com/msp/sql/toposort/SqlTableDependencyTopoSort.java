package com.msp.sql.toposort;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.PriorityQueue;
import java.util.Set;

/**
 * Foreign-key dependency topological sorter for safe CREATE and reverse DROP/TRUNCATE ordering.
 */
public final class SqlTableDependencyTopoSort {

    private final Map<String, Set<String>> dependsOn = new LinkedHashMap<>();

    public SqlTableDependencyTopoSort addTable(String table) {
        Objects.requireNonNull(table, "table must not be null");
        dependsOn.computeIfAbsent(table, k -> new LinkedHashSet<>());
        return this;
    }

    public SqlTableDependencyTopoSort addForeignKey(String childTable, String parentTable) {
        addTable(childTable);
        addTable(parentTable);
        if (!childTable.equals(parentTable)) {
            dependsOn.get(childTable).add(parentTable);
        }
        return this;
    }

    public List<String> createOrder() {
        Map<String, Integer> inDegree = new LinkedHashMap<>();
        Map<String, List<String>> dependents = new LinkedHashMap<>();
        for (String t : dependsOn.keySet()) {
            inDegree.put(t, 0);
            dependents.put(t, new ArrayList<>());
        }
        for (var e : dependsOn.entrySet()) {
            String child = e.getKey();
            for (String parent : e.getValue()) {
                dependents.get(parent).add(child);
                inDegree.merge(child, 1, Integer::sum);
            }
        }
        PriorityQueue<String> ready = new PriorityQueue<>();
        inDegree.forEach((t, deg) -> {
            if (deg == 0) ready.offer(t);
        });
        List<String> order = new ArrayList<>(dependsOn.size());
        while (!ready.isEmpty()) {
            String curr = ready.poll();
            order.add(curr);
            for (String dep : dependents.get(curr)) {
                int next = inDegree.merge(dep, -1, Integer::sum);
                if (next == 0) ready.offer(dep);
            }
        }
        if (order.size() != dependsOn.size()) {
            throw new IllegalStateException("Circular foreign-key dependency detected among tables");
        }
        return List.copyOf(order);
    }

    public List<String> dropOrTruncateOrder() {
        List<String> rev = new ArrayList<>(createOrder());
        Collections.reverse(rev);
        return List.copyOf(rev);
    }
}
