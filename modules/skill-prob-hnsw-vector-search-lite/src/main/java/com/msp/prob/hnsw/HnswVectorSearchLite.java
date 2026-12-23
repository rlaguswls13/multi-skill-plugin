package com.msp.prob.hnsw;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.PriorityQueue;
import java.util.Random;
import java.util.Set;

/**
 * Pure Java lightweight HNSW (Hierarchical Navigable Small World) graph index
 * for approximate Euclidean nearest-neighbor vector search.
 */
public final class HnswVectorSearchLite<T> {

    public record SearchHit<T>(T id, double distance) {}

    private static final class Node<T> {
        final T id;
        final double[] vector;
        final List<List<Node<T>>> neighborsPerLevel = new ArrayList<>();

        Node(T id, double[] vector, int maxLevel) {
            this.id = id;
            this.vector = vector;
            for (int l = 0; l <= maxLevel; l++) {
                neighborsPerLevel.add(new ArrayList<>());
            }
        }
    }

    private final int dimensions;
    private final int maxNeighbors;
    private final int efSearch;
    private final double levelMult;
    private final Random random;
    private final Map<T, Node<T>> nodes = new HashMap<>();
    private Node<T> entryPoint;
    private int topLevel = -1;

    public HnswVectorSearchLite(int dimensions, int maxNeighbors, int efSearch, Random random) {
        if (dimensions < 1 || maxNeighbors < 2 || efSearch < 1) {
            throw new IllegalArgumentException("Invalid HNSW parameters");
        }
        this.dimensions = dimensions;
        this.maxNeighbors = maxNeighbors;
        this.efSearch = efSearch;
        this.levelMult = 1.0 / Math.log(maxNeighbors);
        this.random = Objects.requireNonNull(random, "random must not be null");
    }

    public void insert(T id, double[] vector) {
        Objects.requireNonNull(id, "id must not be null");
        if (vector == null || vector.length != dimensions) {
            throw new IllegalArgumentException("Vector dimension mismatch");
        }
        int level = (int) Math.floor(-Math.log(Math.max(1e-9, random.nextDouble())) * levelMult);
        Node<T> node = new Node<>(id, vector.clone(), level);
        nodes.put(id, node);

        if (entryPoint == null) {
            entryPoint = node;
            topLevel = level;
            return;
        }

        Node<T> curr = entryPoint;
        for (int l = topLevel; l > level; l--) {
            curr = greedyClosest(curr, vector, l);
        }
        for (int l = Math.min(level, topLevel); l >= 0; l--) {
            List<Node<T>> candidates = searchLayer(curr, vector, efSearch, l);
            int m = Math.min(maxNeighbors, candidates.size());
            for (int i = 0; i < m; i++) {
                Node<T> nb = candidates.get(i);
                node.neighborsPerLevel.get(l).add(nb);
                List<Node<T>> nbList = nb.neighborsPerLevel.get(l);
                nbList.add(node);
                if (nbList.size() > maxNeighbors) {
                    nbList.sort(Comparator.comparingDouble(x -> dist(nb.vector, x.vector)));
                    nbList.subList(maxNeighbors, nbList.size()).clear();
                }
            }
            if (!candidates.isEmpty()) {
                curr = candidates.get(0);
            }
        }
        if (level > topLevel) {
            topLevel = level;
            entryPoint = node;
        }
    }

    public List<SearchHit<T>> search(double[] query, int k) {
        if (query == null || query.length != dimensions || k < 1) {
            throw new IllegalArgumentException("Invalid query or k");
        }
        if (entryPoint == null) return List.of();
        Node<T> curr = entryPoint;
        for (int l = topLevel; l > 0; l--) {
            curr = greedyClosest(curr, query, l);
        }
        List<Node<T>> found = searchLayer(curr, query, Math.max(efSearch, k), 0);
        return found.stream()
                .limit(k)
                .map(n -> new SearchHit<>(n.id, dist(query, n.vector)))
                .toList();
    }

    public int size() {
        return nodes.size();
    }

    private Node<T> greedyClosest(Node<T> start, double[] target, int level) {
        Node<T> curr = start;
        double currDist = dist(curr.vector, target);
        boolean improved = true;
        while (improved) {
            improved = false;
            for (Node<T> nb : curr.neighborsPerLevel.get(level)) {
                double d = dist(nb.vector, target);
                if (d < currDist) {
                    curr = nb;
                    currDist = d;
                    improved = true;
                }
            }
        }
        return curr;
    }

    private List<Node<T>> searchLayer(Node<T> start, double[] target, int ef, int level) {
        Set<Node<T>> visited = new HashSet<>();
        PriorityQueue<Node<T>> candidates = new PriorityQueue<>(Comparator.comparingDouble(n -> dist(n.vector, target)));
        PriorityQueue<Node<T>> best = new PriorityQueue<>(Comparator.comparingDouble((Node<T> n) -> dist(n.vector, target)).reversed());

        visited.add(start);
        candidates.add(start);
        best.add(start);

        while (!candidates.isEmpty()) {
            Node<T> c = candidates.poll();
            double worstBest = dist(best.peek().vector, target);
            if (dist(c.vector, target) > worstBest && best.size() >= ef) {
                break;
            }
            for (Node<T> nb : c.neighborsPerLevel.get(level)) {
                if (visited.add(nb)) {
                    double d = dist(nb.vector, target);
                    if (best.size() < ef || d < dist(best.peek().vector, target)) {
                        candidates.add(nb);
                        best.add(nb);
                        if (best.size() > ef) {
                            best.poll();
                        }
                    }
                }
            }
        }
        List<Node<T>> result = new ArrayList<>(best);
        result.sort(Comparator.comparingDouble(n -> dist(n.vector, target)));
        return result;
    }

    private static double dist(double[] a, double[] b) {
        double s = 0.0;
        for (int i = 0; i < a.length; i++) {
            double d = a[i] - b[i];
            s += d * d;
        }
        return Math.sqrt(s);
    }
}
