package com.msp.graph.toposort;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.PriorityQueue;
import java.util.Set;

/**
 * Kahn's topological sorting algorithm with:
 * <ul>
 *     <li>Deterministic lexicographical tie-breaking via a min-heap ({@link PriorityQueue})</li>
 *     <li>Dependency level grouping for parallel execution scheduling</li>
 *     <li>Explicit cycle-member reporting when the graph contains cycles</li>
 * </ul>
 */
public final class KahnTopologicalSorter {

    private KahnTopologicalSorter() {
    }

    /**
     * Sorts a directed graph using natural ordering for lexicographical tie-breaking.
     */
    public static <T extends Comparable<? super T>> TopologicalSortResult<T> sort(DirectedGraph<T> graph) {
        return sort(graph, Comparator.naturalOrder());
    }

    /**
     * Sorts a directed graph using the supplied {@code comparator} for deterministic tie-breaking.
     */
    public static <T> TopologicalSortResult<T> sort(DirectedGraph<T> graph, Comparator<? super T> comparator) {
        Objects.requireNonNull(graph, "Graph must not be null");
        Objects.requireNonNull(comparator, "Comparator must not be null");

        Set<T> nodes = graph.nodes();
        if (nodes.isEmpty()) {
            return new TopologicalSortResult<>(true, List.of(), List.of(), Set.of());
        }

        Map<T, Integer> inDegree = new HashMap<>(nodes.size() * 2);
        for (T node : nodes) {
            inDegree.put(node, 0);
        }
        for (T from : nodes) {
            for (T to : graph.neighborsOf(from)) {
                inDegree.merge(to, 1, Integer::sum);
            }
        }

        // 1. Deterministic lexicographical Kahn pass
        Map<T, Integer> kahnInDegree = new HashMap<>(inDegree);
        PriorityQueue<T> ready = new PriorityQueue<>(comparator);
        for (Map.Entry<T, Integer> entry : kahnInDegree.entrySet()) {
            if (entry.getValue() == 0) {
                ready.add(entry.getKey());
            }
        }

        List<T> order = new ArrayList<>(nodes.size());
        while (!ready.isEmpty()) {
            T current = ready.poll();
            order.add(current);
            for (T neighbor : graph.neighborsOf(current)) {
                int updated = kahnInDegree.get(neighbor) - 1;
                kahnInDegree.put(neighbor, updated);
                if (updated == 0) {
                    ready.add(neighbor);
                }
            }
        }

        if (order.size() < nodes.size()) {
            Set<T> unresolved = new LinkedHashSet<>();
            for (T node : nodes) {
                if (kahnInDegree.get(node) > 0) {
                    unresolved.add(node);
                }
            }
            Set<T> cycleMembers = extractExactCycleMembers(graph, unresolved, comparator);
            return new TopologicalSortResult<>(false, List.of(), List.of(), cycleMembers);
        }

        // 2. Dependency level grouping pass (parallel waves)
        List<List<T>> levels = computeLevels(graph, inDegree, comparator);
        return new TopologicalSortResult<>(true, order, levels, Set.of());
    }

    private static <T> List<List<T>> computeLevels(
            DirectedGraph<T> graph, Map<T, Integer> initialInDegree, Comparator<? super T> comparator) {
        Map<T, Integer> remainingInDegree = new HashMap<>(initialInDegree);
        List<T> currentLevel = new ArrayList<>();
        for (Map.Entry<T, Integer> entry : remainingInDegree.entrySet()) {
            if (entry.getValue() == 0) {
                currentLevel.add(entry.getKey());
            }
        }
        currentLevel.sort(comparator);

        List<List<T>> levels = new ArrayList<>();
        while (!currentLevel.isEmpty()) {
            levels.add(List.copyOf(currentLevel));
            List<T> nextLevel = new ArrayList<>();
            for (T node : currentLevel) {
                for (T neighbor : graph.neighborsOf(node)) {
                    int updated = remainingInDegree.get(neighbor) - 1;
                    remainingInDegree.put(neighbor, updated);
                    if (updated == 0) {
                        nextLevel.add(neighbor);
                    }
                }
            }
            nextLevel.sort(comparator);
            currentLevel = nextLevel;
        }
        return levels;
    }

    /**
     * Identifies nodes that actually belong to at least one directed cycle within {@code candidates}
     * (excluding downstream non-cycle nodes blocked by an upstream cycle).
     */
    private static <T> Set<T> extractExactCycleMembers(
            DirectedGraph<T> graph, Set<T> candidates, Comparator<? super T> comparator) {
        Map<T, Integer> indexMap = new HashMap<>();
        Map<T, Integer> lowLinkMap = new HashMap<>();
        Set<T> onStack = new HashSet<>();
        Deque<T> tarjanStack = new ArrayDeque<>();
        List<T> cyclicNodes = new ArrayList<>();
        int nextIndex = 0;

        for (T start : candidates) {
            if (indexMap.containsKey(start)) {
                continue;
            }
            Deque<Frame<T>> callStack = new ArrayDeque<>();
            indexMap.put(start, nextIndex);
            lowLinkMap.put(start, nextIndex);
            nextIndex++;
            tarjanStack.push(start);
            onStack.add(start);
            callStack.push(new Frame<>(start, filteredNeighbors(graph, start, candidates).iterator()));

            while (!callStack.isEmpty()) {
                Frame<T> frame = callStack.peek();
                T v = frame.node;
                if (frame.neighbors.hasNext()) {
                    T w = frame.neighbors.next();
                    if (!indexMap.containsKey(w)) {
                        indexMap.put(w, nextIndex);
                        lowLinkMap.put(w, nextIndex);
                        nextIndex++;
                        tarjanStack.push(w);
                        onStack.add(w);
                        callStack.push(new Frame<>(w, filteredNeighbors(graph, w, candidates).iterator()));
                    } else if (onStack.contains(w)) {
                        lowLinkMap.put(v, Math.min(lowLinkMap.get(v), indexMap.get(w)));
                    }
                } else {
                    callStack.pop();
                    if (!callStack.isEmpty()) {
                        T parent = callStack.peek().node;
                        lowLinkMap.put(parent, Math.min(lowLinkMap.get(parent), lowLinkMap.get(v)));
                    }
                    if (lowLinkMap.get(v).equals(indexMap.get(v))) {
                        List<T> component = new ArrayList<>();
                        while (true) {
                            T member = tarjanStack.pop();
                            onStack.remove(member);
                            component.add(member);
                            if (member.equals(v)) {
                                break;
                            }
                        }
                        if (component.size() > 1 || graph.neighborsOf(v).contains(v)) {
                            cyclicNodes.addAll(component);
                        }
                    }
                }
            }
        }

        cyclicNodes.sort(comparator);
        return new LinkedHashSet<>(cyclicNodes);
    }

    private static <T> List<T> filteredNeighbors(DirectedGraph<T> graph, T node, Set<T> candidates) {
        List<T> list = new ArrayList<>();
        for (T neighbor : graph.neighborsOf(node)) {
            if (candidates.contains(neighbor)) {
                list.add(neighbor);
            }
        }
        return list;
    }

    private record Frame<T>(T node, Iterator<T> neighbors) {
    }
}
