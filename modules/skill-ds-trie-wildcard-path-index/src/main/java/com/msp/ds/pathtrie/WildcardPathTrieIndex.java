package com.msp.ds.pathtrie;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * Segment-based slash-path trie supporting exact matches, single-segment '*' wildcards, and '**' catch-all.
 */
public final class WildcardPathTrieIndex<V> {

    private static final class Node<V> {
        final Map<String, Node<V>> children = new HashMap<>();
        Node<V> singleWildcard;
        Node<V> multiWildcard;
        boolean hasValue;
        V value;
    }

    private final Node<V> root = new Node<>();

    public WildcardPathTrieIndex<V> register(String pattern, V value) {
        Objects.requireNonNull(pattern, "pattern must not be null");
        String[] segs = split(pattern);
        Node<V> cur = root;
        for (String seg : segs) {
            if ("**".equals(seg)) {
                if (cur.multiWildcard == null) cur.multiWildcard = new Node<>();
                cur = cur.multiWildcard;
                break;
            } else if ("*".equals(seg)) {
                if (cur.singleWildcard == null) cur.singleWildcard = new Node<>();
                cur = cur.singleWildcard;
            } else {
                cur = cur.children.computeIfAbsent(seg, k -> new Node<>());
            }
        }
        cur.hasValue = true;
        cur.value = value;
        return this;
    }

    public Optional<V> match(String path) {
        Objects.requireNonNull(path, "path must not be null");
        return search(root, split(path), 0);
    }

    private Optional<V> search(Node<V> node, String[] segs, int idx) {
        if (idx == segs.length) {
            if (node.hasValue) return Optional.ofNullable(node.value);
            if (node.multiWildcard != null && node.multiWildcard.hasValue) {
                return Optional.ofNullable(node.multiWildcard.value);
            }
            return Optional.empty();
        }
        Node<V> exact = node.children.get(segs[idx]);
        if (exact != null) {
            Optional<V> found = search(exact, segs, idx + 1);
            if (found.isPresent()) return found;
        }
        if (node.singleWildcard != null) {
            Optional<V> found = search(node.singleWildcard, segs, idx + 1);
            if (found.isPresent()) return found;
        }
        if (node.multiWildcard != null && node.multiWildcard.hasValue) {
            return Optional.ofNullable(node.multiWildcard.value);
        }
        return Optional.empty();
    }

    private static String[] split(String path) {
        String trimmed = path.startsWith("/") ? path.substring(1) : path;
        if (trimmed.isEmpty()) return new String[0];
        return trimmed.split("/");
    }
}
