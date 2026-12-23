package com.msp.ds.art;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;

/**
 * Pure Java 21 path-compressed Adaptive Radix Tree (ART-lite) supporting exact and prefix lookups.
 */
public final class AdaptiveRadixTree<V> {

    private static final class Node<V> {
        String prefix;
        V value;
        boolean hasValue;
        final TreeMap<Character, Node<V>> children = new TreeMap<>();

        Node(String prefix) {
            this.prefix = prefix;
        }
    }

    private final Node<V> root = new Node<>("");
    private int size;

    public V put(String key, V value) {
        Objects.requireNonNull(key, "key must not be null");
        Node<V> curr = root;
        String rem = key;
        while (true) {
            if (rem.isEmpty()) {
                V old = curr.hasValue ? curr.value : null;
                if (!curr.hasValue) size++;
                curr.value = value;
                curr.hasValue = true;
                return old;
            }
            char first = rem.charAt(0);
            Node<V> child = curr.children.get(first);
            if (child == null) {
                Node<V> leaf = new Node<>(rem);
                leaf.value = value;
                leaf.hasValue = true;
                curr.children.put(first, leaf);
                size++;
                return null;
            }
            int common = commonPrefixLength(rem, child.prefix);
            if (common == child.prefix.length()) {
                curr = child;
                rem = rem.substring(common);
            } else {
                // Split edge
                Node<V> split = new Node<>(child.prefix.substring(0, common));
                child.prefix = child.prefix.substring(common);
                split.children.put(child.prefix.charAt(0), child);
                curr.children.put(first, split);

                String rest = rem.substring(common);
                if (rest.isEmpty()) {
                    split.value = value;
                    split.hasValue = true;
                } else {
                    Node<V> leaf = new Node<>(rest);
                    leaf.value = value;
                    leaf.hasValue = true;
                    split.children.put(rest.charAt(0), leaf);
                }
                size++;
                return null;
            }
        }
    }

    public V get(String key) {
        Objects.requireNonNull(key, "key must not be null");
        Node<V> curr = root;
        String rem = key;
        while (!rem.isEmpty()) {
            Node<V> child = curr.children.get(rem.charAt(0));
            if (child == null || !rem.startsWith(child.prefix)) {
                return null;
            }
            rem = rem.substring(child.prefix.length());
            curr = child;
        }
        return curr.hasValue ? curr.value : null;
    }

    public Map<String, V> prefixSearch(String prefix) {
        Objects.requireNonNull(prefix, "prefix must not be null");
        Node<V> curr = root;
        String rem = prefix;
        StringBuilder matched = new StringBuilder();
        while (!rem.isEmpty()) {
            Node<V> child = curr.children.get(rem.charAt(0));
            if (child == null) {
                return Map.of();
            }
            if (rem.startsWith(child.prefix)) {
                matched.append(child.prefix);
                rem = rem.substring(child.prefix.length());
                curr = child;
            } else if (child.prefix.startsWith(rem)) {
                matched.append(child.prefix);
                curr = child;
                rem = "";
            } else {
                return Map.of();
            }
        }
        Map<String, V> out = new LinkedHashMap<>();
        collect(curr, matched.toString(), out);
        return out;
    }

    public int size() {
        return size;
    }

    private void collect(Node<V> node, String path, Map<String, V> out) {
        if (node.hasValue) {
            out.put(path, node.value);
        }
        for (Node<V> child : node.children.values()) {
            collect(child, path + child.prefix, out);
        }
    }

    private static int commonPrefixLength(String a, String b) {
        int len = Math.min(a.length(), b.length());
        int i = 0;
        while (i < len && a.charAt(i) == b.charAt(i)) {
            i++;
        }
        return i;
    }
}
