package com.msp.text.bktree;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/**
 * Burkhard-Keller Tree (BK-Tree) indexed over Levenshtein edit distance for fast
 * spell-checking and fuzzy dictionary lookup using triangle-inequality pruning.
 */
public final class BkTree {

    private final boolean caseSensitive;
    private Node root;
    private int size;

    public BkTree() {
        this(true);
    }

    public BkTree(boolean caseSensitive) {
        this.caseSensitive = caseSensitive;
    }

    /**
     * Adds a word to the BK-Tree.
     *
     * @return {@code true} if the word was newly inserted, {@code false} if an equivalent key already exists.
     */
    public boolean add(String word) {
        if (word == null) {
            throw new IllegalArgumentException("Word must not be null");
        }
        String key = normalize(word);
        if (root == null) {
            root = new Node(word, key);
            size = 1;
            return true;
        }

        Node current = root;
        while (true) {
            int distance = LevenshteinDistance.compute(key, current.key);
            if (distance == 0) {
                return false;
            }
            Node child = current.children.get(distance);
            if (child == null) {
                current.children.put(distance, new Node(word, key));
                size++;
                return true;
            }
            current = child;
        }
    }

    /**
     * Adds all words in {@code words} and returns the count of newly inserted entries.
     */
    public int addAll(Collection<String> words) {
        if (words == null) {
            throw new IllegalArgumentException("Words collection must not be null");
        }
        int added = 0;
        for (String w : words) {
            if (add(w)) {
                added++;
            }
        }
        return added;
    }

    /**
     * Returns {@code true} if the exact word (subject to case sensitivity) is indexed in this tree.
     */
    public boolean contains(String word) {
        if (word == null || root == null) {
            return false;
        }
        String key = normalize(word);
        Node current = root;
        while (current != null) {
            int distance = LevenshteinDistance.compute(key, current.key);
            if (distance == 0) {
                return true;
            }
            current = current.children.get(distance);
        }
        return false;
    }

    /**
     * Finds all dictionary terms within {@code maxDistance} Levenshtein edits of {@code query},
     * sorted by edit distance ascending and then lexicographically.
     */
    public List<BkTreeMatch> search(String query, int maxDistance) {
        if (query == null) {
            throw new IllegalArgumentException("Query must not be null");
        }
        if (maxDistance < 0) {
            throw new IllegalArgumentException("maxDistance must be >= 0, got: " + maxDistance);
        }
        if (root == null) {
            return List.of();
        }

        String normalizedQuery = normalize(query);
        List<BkTreeMatch> matches = new ArrayList<>();
        Deque<Node> stack = new ArrayDeque<>();
        stack.push(root);

        while (!stack.isEmpty()) {
            Node node = stack.pop();
            int dist = LevenshteinDistance.compute(normalizedQuery, node.key);
            if (dist <= maxDistance) {
                matches.add(new BkTreeMatch(node.term, dist));
            }
            int minBound = dist - maxDistance;
            int maxBound = dist + maxDistance;
            for (Map.Entry<Integer, Node> entry : node.children.entrySet()) {
                int edgeDist = entry.getKey();
                if (edgeDist >= minBound && edgeDist <= maxBound) {
                    stack.push(entry.getValue());
                }
            }
        }

        Collections.sort(matches);
        return matches;
    }

    /**
     * Returns the closest match within {@code maxDistance}, if any.
     */
    public Optional<BkTreeMatch> findClosest(String query, int maxDistance) {
        List<BkTreeMatch> results = search(query, maxDistance);
        return results.isEmpty() ? Optional.empty() : Optional.of(results.get(0));
    }

    public int size() {
        return size;
    }

    public boolean isEmpty() {
        return size == 0;
    }

    public boolean isCaseSensitive() {
        return caseSensitive;
    }

    private String normalize(String s) {
        return caseSensitive ? s : s.toLowerCase(Locale.ROOT);
    }

    private static final class Node {
        final String term;
        final String key;
        final Map<Integer, Node> children = new HashMap<>();

        Node(String term, String key) {
            this.term = term;
            this.key = key;
        }
    }
}
