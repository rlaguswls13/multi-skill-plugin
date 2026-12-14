package com.msp.cache.prefixinv;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * Prefix-trie indexed string-keyed cache supporting fast hierarchical namespace prefix invalidation (Pure Java 21).
 */
public final class PrefixTrieInvalidationCache<V> {

    private static final class Node<V> {
        final Map<Character, Node<V>> children = new LinkedHashMap<>();
        boolean hasValue;
        V value;
    }

    private final Node<V> root = new Node<>();
    private int size = 0;

    public synchronized void put(String key, V value) {
        Objects.requireNonNull(key, "key");
        Objects.requireNonNull(value, "value");
        Node<V> cur = root;
        for (int i = 0; i < key.length(); i++) {
            cur = cur.children.computeIfAbsent(key.charAt(i), c -> new Node<>());
        }
        if (!cur.hasValue) {
            size++;
            cur.hasValue = true;
        }
        cur.value = value;
    }

    public synchronized Optional<V> get(String key) {
        Objects.requireNonNull(key, "key");
        Node<V> node = findNode(key);
        return (node != null && node.hasValue) ? Optional.of(node.value) : Optional.empty();
    }

    public synchronized int invalidatePrefix(String prefix) {
        Objects.requireNonNull(prefix, "prefix");
        if (prefix.isEmpty()) {
            int removed = size;
            root.children.clear();
            root.hasValue = false;
            root.value = null;
            size = 0;
            return removed;
        }
        Node<V> parent = root;
        for (int i = 0; i < prefix.length() - 1; i++) {
            parent = parent.children.get(prefix.charAt(i));
            if (parent == null) return 0;
        }
        char last = prefix.charAt(prefix.length() - 1);
        Node<V> target = parent.children.remove(last);
        if (target == null) return 0;
        int removed = countEntries(target);
        size -= removed;
        return removed;
    }

    public synchronized List<String> keysWithPrefix(String prefix) {
        Objects.requireNonNull(prefix, "prefix");
        Node<V> node = findNode(prefix);
        if (node == null) return List.of();
        List<String> out = new ArrayList<>();
        collectKeys(node, new StringBuilder(prefix), out);
        return List.copyOf(out);
    }

    public synchronized int size() {
        return size;
    }

    private Node<V> findNode(String key) {
        Node<V> cur = root;
        for (int i = 0; i < key.length(); i++) {
            cur = cur.children.get(key.charAt(i));
            if (cur == null) return null;
        }
        return cur;
    }

    private int countEntries(Node<V> node) {
        int c = node.hasValue ? 1 : 0;
        for (Node<V> child : node.children.values()) c += countEntries(child);
        return c;
    }

    private void collectKeys(Node<V> node, StringBuilder sb, List<String> out) {
        if (node.hasValue) out.add(sb.toString());
        for (Map.Entry<Character, Node<V>> e : node.children.entrySet()) {
            sb.append(e.getKey());
            collectKeys(e.getValue(), sb, out);
            sb.setLength(sb.length() - 1);
        }
    }
}
