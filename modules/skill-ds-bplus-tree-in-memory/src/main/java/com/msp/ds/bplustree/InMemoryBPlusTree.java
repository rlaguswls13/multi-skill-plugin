package com.msp.ds.bplustree;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * Pure Java 21 in-memory B+Tree storing all values in doubly-linked leaf nodes
 * for fast O(log N) point lookup and sequential O(log N + K) range scans.
 */
public final class InMemoryBPlusTree<K extends Comparable<K>, V> {

    private final int order; // max keys per node
    private Node<K, V> root;
    private int size;

    private abstract static class Node<K extends Comparable<K>, V> {
        final List<K> keys = new ArrayList<>();
        abstract boolean isLeaf();
    }

    private static final class LeafNode<K extends Comparable<K>, V> extends Node<K, V> {
        final List<V> values = new ArrayList<>();
        LeafNode<K, V> next;
        @Override boolean isLeaf() { return true; }
    }

    private static final class InternalNode<K extends Comparable<K>, V> extends Node<K, V> {
        final List<Node<K, V>> children = new ArrayList<>();
        @Override boolean isLeaf() { return false; }
    }

    private record SplitResult<K extends Comparable<K>, V>(K promotedKey, Node<K, V> rightNode) {}

    public InMemoryBPlusTree(int order) {
        if (order < 3) throw new IllegalArgumentException("B+Tree order must be >= 3");
        this.order = order;
        this.root = new LeafNode<>();
    }

    public void put(K key, V value) {
        Objects.requireNonNull(key, "key");
        Objects.requireNonNull(value, "value");
        SplitResult<K, V> split = insert(root, key, value);
        if (split != null) {
            InternalNode<K, V> newRoot = new InternalNode<>();
            newRoot.keys.add(split.promotedKey());
            newRoot.children.add(root);
            newRoot.children.add(split.rightNode());
            root = newRoot;
        }
    }

    private SplitResult<K, V> insert(Node<K, V> node, K key, V value) {
        if (node.isLeaf()) {
            LeafNode<K, V> leaf = (LeafNode<K, V>) node;
            int idx = Collections.binarySearch(leaf.keys, key);
            if (idx >= 0) {
                leaf.values.set(idx, value);
                return null;
            }
            int ins = -idx - 1;
            leaf.keys.add(ins, key);
            leaf.values.add(ins, value);
            size++;
            if (leaf.keys.size() <= order) return null;

            int mid = leaf.keys.size() / 2;
            LeafNode<K, V> right = new LeafNode<>();
            right.keys.addAll(leaf.keys.subList(mid, leaf.keys.size()));
            right.values.addAll(leaf.values.subList(mid, leaf.values.size()));
            leaf.keys.subList(mid, leaf.keys.size()).clear();
            leaf.values.subList(mid, leaf.values.size()).clear();
            right.next = leaf.next;
            leaf.next = right;
            return new SplitResult<>(right.keys.get(0), right);
        }

        InternalNode<K, V> internal = (InternalNode<K, V>) node;
        int childIdx = findChildIndex(internal, key);
        SplitResult<K, V> childSplit = insert(internal.children.get(childIdx), key, value);
        if (childSplit == null) return null;

        internal.keys.add(childIdx, childSplit.promotedKey());
        internal.children.add(childIdx + 1, childSplit.rightNode());
        if (internal.keys.size() <= order) return null;

        int mid = internal.keys.size() / 2;
        K promoted = internal.keys.get(mid);
        InternalNode<K, V> right = new InternalNode<>();
        right.keys.addAll(internal.keys.subList(mid + 1, internal.keys.size()));
        right.children.addAll(internal.children.subList(mid + 1, internal.children.size()));
        internal.keys.subList(mid, internal.keys.size()).clear();
        internal.children.subList(mid + 1, internal.children.size()).clear();
        return new SplitResult<>(promoted, right);
    }

    public Optional<V> get(K key) {
        Objects.requireNonNull(key, "key");
        LeafNode<K, V> leaf = findLeaf(key);
        int idx = Collections.binarySearch(leaf.keys, key);
        return idx >= 0 ? Optional.of(leaf.values.get(idx)) : Optional.empty();
    }

    public List<Map.Entry<K, V>> rangeQuery(K fromInclusive, K toInclusive) {
        Objects.requireNonNull(fromInclusive, "fromInclusive");
        Objects.requireNonNull(toInclusive, "toInclusive");
        List<Map.Entry<K, V>> out = new ArrayList<>();
        LeafNode<K, V> leaf = findLeaf(fromInclusive);
        while (leaf != null) {
            for (int i = 0; i < leaf.keys.size(); i++) {
                K k = leaf.keys.get(i);
                if (k.compareTo(fromInclusive) < 0) continue;
                if (k.compareTo(toInclusive) > 0) return out;
                out.add(Map.entry(k, leaf.values.get(i)));
            }
            leaf = leaf.next;
        }
        return out;
    }

    private LeafNode<K, V> findLeaf(K key) {
        Node<K, V> cur = root;
        while (!cur.isLeaf()) {
            InternalNode<K, V> in = (InternalNode<K, V>) cur;
            cur = in.children.get(findChildIndex(in, key));
        }
        return (LeafNode<K, V>) cur;
    }

    private int findChildIndex(InternalNode<K, V> node, K key) {
        int i = 0;
        while (i < node.keys.size() && key.compareTo(node.keys.get(i)) >= 0) i++;
        return i;
    }

    public int size() { return size; }
}
