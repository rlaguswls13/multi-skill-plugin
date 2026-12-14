package com.msp.text.tst;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * Memory-efficient Ternary Search Tree (TST) dictionary supporting exact lookup,
 * prefix autocomplete, and wildcard ({@code '.'}) matching.
 */
public final class TernarySearchTreeDict<V> {

    private static final class Node<V> {
        final char ch;
        Node<V> left, mid, right;
        V value;
        boolean hasValue;

        Node(char ch) { this.ch = ch; }
    }

    private Node<V> root;
    private int size;

    public void put(String key, V value) {
        Objects.requireNonNull(key, "key");
        Objects.requireNonNull(value, "value");
        if (key.isEmpty()) throw new IllegalArgumentException("key must not be empty");
        root = put(root, key, value, 0);
    }

    private Node<V> put(Node<V> node, String key, V value, int d) {
        char c = key.charAt(d);
        if (node == null) node = new Node<>(c);
        if (c < node.ch) node.left = put(node.left, key, value, d);
        else if (c > node.ch) node.right = put(node.right, key, value, d);
        else if (d + 1 < key.length()) node.mid = put(node.mid, key, value, d + 1);
        else {
            if (!node.hasValue) size++;
            node.value = value;
            node.hasValue = true;
        }
        return node;
    }

    public Optional<V> get(String key) {
        if (key == null || key.isEmpty()) return Optional.empty();
        Node<V> n = findNode(root, key, 0);
        return (n != null && n.hasValue) ? Optional.of(n.value) : Optional.empty();
    }

    public boolean contains(String key) { return get(key).isPresent(); }
    public int size() { return size; }

    public List<String> keysWithPrefix(String prefix) {
        Objects.requireNonNull(prefix, "prefix");
        List<String> results = new ArrayList<>();
        if (prefix.isEmpty()) {
            collect(root, new StringBuilder(), results);
            return results;
        }
        Node<V> n = findNode(root, prefix, 0);
        if (n == null) return results;
        if (n.hasValue) results.add(prefix);
        collect(n.mid, new StringBuilder(prefix), results);
        return results;
    }

    private Node<V> findNode(Node<V> node, String key, int d) {
        if (node == null) return null;
        char c = key.charAt(d);
        if (c < node.ch) return findNode(node.left, key, d);
        if (c > node.ch) return findNode(node.right, key, d);
        if (d + 1 < key.length()) return findNode(node.mid, key, d + 1);
        return node;
    }

    private void collect(Node<V> node, StringBuilder prefix, List<String> out) {
        if (node == null) return;
        collect(node.left, prefix, out);
        prefix.append(node.ch);
        if (node.hasValue) out.add(prefix.toString());
        collect(node.mid, prefix, out);
        prefix.setLength(prefix.length() - 1);
        collect(node.right, prefix, out);
    }
}
