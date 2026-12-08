package com.msp.graph.tarjanscc;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Iterative Tarjan's Strongly Connected Components (SCC) detector for identifying
 * circular dependency groups in directed graphs in {@code O(V + E)} time without recursion limits.
 *
 * @param <T> node identifier type
 */
public final class TarjanSccDetector<T> {

    private final Map<T, Set<T>> adjacency = new LinkedHashMap<>();

    /**
     * Creates a detector populated from an adjacency map.
     */
    public static <T> TarjanSccDetector<T> fromAdjacency(Map<T, ? extends Collection<T>> adjacencyMap) {
        Objects.requireNonNull(adjacencyMap, "Adjacency map must not be null");
        TarjanSccDetector<T> detector = new TarjanSccDetector<>();
        for (Map.Entry<T, ? extends Collection<T>> entry : adjacencyMap.entrySet()) {
            T from = entry.getKey();
            detector.addNode(from);
            Collection<T> targets = entry.getValue();
            if (targets != null) {
                for (T to : targets) {
                    detector.addEdge(from, to);
                }
            }
        }
        return detector;
    }

    /**
     * Registers a node in the graph.
     */
    public TarjanSccDetector<T> addNode(T node) {
        Objects.requireNonNull(node, "Node must not be null");
        adjacency.computeIfAbsent(node, ignored -> new LinkedHashSet<>());
        return this;
    }

    /**
     * Adds a directed edge {@code from -> to}.
     */
    public TarjanSccDetector<T> addEdge(T from, T to) {
        Objects.requireNonNull(from, "Source node must not be null");
        Objects.requireNonNull(to, "Target node must not be null");
        adjacency.computeIfAbsent(from, ignored -> new LinkedHashSet<>()).add(to);
        adjacency.computeIfAbsent(to, ignored -> new LinkedHashSet<>());
        return this;
    }

    /**
     * Finds all Strongly Connected Components (SCCs) in reverse topological order of the condensation DAG.
     *
     * @return immutable list of immutable component sets
     */
    public List<Set<T>> findSccs() {
        if (adjacency.isEmpty()) {
            return List.of();
        }

        Map<T, Integer> indices = new HashMap<>(adjacency.size() * 2);
        Map<T, Integer> lowLinks = new HashMap<>(adjacency.size() * 2);
        Set<T> onStack = new HashSet<>(adjacency.size() * 2);
        Deque<T> tarjanStack = new ArrayDeque<>();
        List<Set<T>> sccs = new ArrayList<>();
        int nextIndex = 0;

        for (T start : adjacency.keySet()) {
            if (indices.containsKey(start)) {
                continue;
            }

            Deque<Frame<T>> callStack = new ArrayDeque<>();
            indices.put(start, nextIndex);
            lowLinks.put(start, nextIndex);
            nextIndex++;
            tarjanStack.push(start);
            onStack.add(start);
            callStack.push(new Frame<>(start, adjacency.get(start).iterator()));

            while (!callStack.isEmpty()) {
                Frame<T> frame = callStack.peek();
                T v = frame.node;
                if (frame.neighbors.hasNext()) {
                    T w = frame.neighbors.next();
                    if (!indices.containsKey(w)) {
                        indices.put(w, nextIndex);
                        lowLinks.put(w, nextIndex);
                        nextIndex++;
                        tarjanStack.push(w);
                        onStack.add(w);
                        callStack.push(new Frame<>(w, adjacency.get(w).iterator()));
                    } else if (onStack.contains(w)) {
                        lowLinks.put(v, Math.min(lowLinks.get(v), indices.get(w)));
                    }
                } else {
                    callStack.pop();
                    if (!callStack.isEmpty()) {
                        T parent = callStack.peek().node;
                        lowLinks.put(parent, Math.min(lowLinks.get(parent), lowLinks.get(v)));
                    }
                    if (lowLinks.get(v).equals(indices.get(v))) {
                        Set<T> component = new LinkedHashSet<>();
                        while (true) {
                            T member = tarjanStack.pop();
                            onStack.remove(member);
                            component.add(member);
                            if (member.equals(v)) {
                                break;
                            }
                        }
                        sccs.add(Collections.unmodifiableSet(component));
                    }
                }
            }
        }

        return List.copyOf(sccs);
    }

    /**
     * Returns only SCCs that form circular dependency groups:
     * components containing 2 or more nodes, or a single node with a self-loop ({@code u -> u}).
     */
    public List<Set<T>> findCyclicComponents() {
        List<Set<T>> sccs = findSccs();
        List<Set<T>> cyclic = new ArrayList<>();
        for (Set<T> component : sccs) {
            if (component.size() > 1) {
                cyclic.add(component);
            } else if (component.size() == 1) {
                T only = component.iterator().next();
                if (adjacency.getOrDefault(only, Set.of()).contains(only)) {
                    cyclic.add(component);
                }
            }
        }
        return List.copyOf(cyclic);
    }

    /**
     * Returns {@code true} if the graph contains at least one cycle (including self-loops).
     */
    public boolean hasCycle() {
        return !findCyclicComponents().isEmpty();
    }

    private record Frame<T>(T node, Iterator<T> neighbors) {
    }
}
