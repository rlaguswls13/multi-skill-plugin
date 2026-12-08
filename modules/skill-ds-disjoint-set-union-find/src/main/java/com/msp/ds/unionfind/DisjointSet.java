package com.msp.ds.unionfind;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Objects;
import java.util.Set;

/**
 * Generic Disjoint Set Union (Union-Find) data structure with iterative path compression
 * and union-by-rank.
 * <p>
 * Supports amortized {@code O(alpha(N))} (inverse Ackermann, practically constant)
 * {@link #find}, {@link #union}, {@link #connected}, and {@link #componentSize} operations.
 * Backed by compact primitive arrays for minimal object overhead.
 *
 * @param <T> element type (non-null, must implement {@code equals} and {@code hashCode})
 */
public final class DisjointSet<T> {

    private static final int DEFAULT_INITIAL_CAPACITY = 16;

    private final Map<T, Integer> indexMap = new HashMap<>();
    private final List<T> elements = new ArrayList<>();

    private int[] parent;
    private int[] rank;
    private int[] compSize;
    private int componentCount;

    /**
     * Creates an empty disjoint-set structure.
     */
    public DisjointSet() {
        this(DEFAULT_INITIAL_CAPACITY);
    }

    /**
     * Creates an empty disjoint-set structure with an initial capacity hint.
     */
    public DisjointSet(int initialCapacity) {
        if (initialCapacity < 0) {
            throw new IllegalArgumentException("initialCapacity must be >= 0, got: " + initialCapacity);
        }
        int cap = Math.max(1, initialCapacity);
        this.parent = new int[cap];
        this.rank = new int[cap];
        this.compSize = new int[cap];
    }

    /**
     * Creates a disjoint-set structure pre-populated with each distinct element as its own singleton component.
     */
    public DisjointSet(Collection<? extends T> initialElements) {
        this(Objects.requireNonNull(initialElements, "initialElements must not be null").size());
        addAll(initialElements);
    }

    /**
     * Adds {@code element} as a new singleton component if not already present.
     *
     * @return {@code true} if {@code element} was newly added, {@code false} if already present
     */
    public boolean makeSet(T element) {
        Objects.requireNonNull(element, "element must not be null");
        if (indexMap.containsKey(element)) {
            return false;
        }
        int id = elements.size();
        ensureCapacity(id + 1);
        indexMap.put(element, id);
        elements.add(element);
        parent[id] = id;
        rank[id] = 0;
        compSize[id] = 1;
        componentCount++;
        return true;
    }

    /**
     * Adds all elements in {@code collection} as singleton sets (ignoring duplicates).
     */
    public void addAll(Collection<? extends T> collection) {
        Objects.requireNonNull(collection, "collection must not be null");
        for (T element : collection) {
            makeSet(element);
        }
    }

    /**
     * Merges the components containing {@code a} and {@code b}.
     * If either element is not yet registered, it is automatically added first.
     *
     * @return {@code true} if two distinct components were merged, {@code false} if they were already connected
     */
    public boolean union(T a, T b) {
        Objects.requireNonNull(a, "a must not be null");
        Objects.requireNonNull(b, "b must not be null");

        int idA = getOrAddId(a);
        int idB = getOrAddId(b);
        int rootA = findRootId(idA);
        int rootB = findRootId(idB);
        if (rootA == rootB) {
            return false;
        }

        if (rank[rootA] < rank[rootB]) {
            parent[rootA] = rootB;
            compSize[rootB] += compSize[rootA];
        } else if (rank[rootA] > rank[rootB]) {
            parent[rootB] = rootA;
            compSize[rootA] += compSize[rootB];
        } else {
            parent[rootB] = rootA;
            compSize[rootA] += compSize[rootB];
            rank[rootA]++;
        }
        componentCount--;
        return true;
    }

    /**
     * Finds and returns the canonical representative (root) of {@code element}'s component,
     * applying iterative path compression.
     *
     * @throws NoSuchElementException if {@code element} is not present in this structure
     */
    public T find(T element) {
        Objects.requireNonNull(element, "element must not be null");
        Integer id = indexMap.get(element);
        if (id == null) {
            throw new NoSuchElementException("Element not found in DisjointSet: " + element);
        }
        return elements.get(findRootId(id));
    }

    /**
     * Returns {@code true} if both {@code a} and {@code b} are present and belong to the same component.
     */
    public boolean connected(T a, T b) {
        Objects.requireNonNull(a, "a must not be null");
        Objects.requireNonNull(b, "b must not be null");
        Integer idA = indexMap.get(a);
        Integer idB = indexMap.get(b);
        if (idA == null || idB == null) {
            return false;
        }
        return findRootId(idA) == findRootId(idB);
    }

    /**
     * Returns the size of the component containing {@code element}, or {@code 0} if not present.
     */
    public int componentSize(T element) {
        Objects.requireNonNull(element, "element must not be null");
        Integer id = indexMap.get(element);
        if (id == null) {
            return 0;
        }
        return compSize[findRootId(id)];
    }

    /**
     * Returns the total number of disjoint components currently tracked.
     */
    public int componentCount() {
        return componentCount;
    }

    /**
     * Returns the total number of distinct elements tracked.
     */
    public int size() {
        return elements.size();
    }

    /**
     * Returns {@code true} if {@code element} is registered in this structure.
     */
    public boolean contains(T element) {
        Objects.requireNonNull(element, "element must not be null");
        return indexMap.containsKey(element);
    }

    /**
     * Groups all elements into their disjoint connected components.
     */
    public List<Set<T>> components() {
        Map<Integer, Set<T>> grouped = new LinkedHashMap<>();
        for (int i = 0; i < elements.size(); i++) {
            int root = findRootId(i);
            grouped.computeIfAbsent(root, k -> new LinkedHashSet<>()).add(elements.get(i));
        }
        return List.copyOf(grouped.values());
    }

    private int getOrAddId(T element) {
        Integer existing = indexMap.get(element);
        if (existing != null) {
            return existing;
        }
        makeSet(element);
        return indexMap.get(element);
    }

    private int findRootId(int x) {
        int root = x;
        while (parent[root] != root) {
            root = parent[root];
        }
        // Iterative path compression
        int current = x;
        while (parent[current] != root) {
            int next = parent[current];
            parent[current] = root;
            current = next;
        }
        return root;
    }

    private void ensureCapacity(int required) {
        if (required <= parent.length) {
            return;
        }
        int newCap = Math.max(required, parent.length * 2);
        parent = Arrays.copyOf(parent, newCap);
        rank = Arrays.copyOf(rank, newCap);
        compSize = Arrays.copyOf(compSize, newCap);
    }
}
