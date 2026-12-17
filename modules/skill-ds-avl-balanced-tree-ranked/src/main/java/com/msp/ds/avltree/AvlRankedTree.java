package com.msp.ds.avltree;

import java.util.Objects;

/**
 * Pure Java Order-Statistic AVL Tree supporting O(log n) insert, contains,
 * rank-of-key, and k-th smallest (0-indexed) selection.
 */
public final class AvlRankedTree<K extends Comparable<K>> {

    private static final class Node<K> {
        K key;
        Node<K> left, right;
        int height = 1;
        int size = 1;

        Node(K key) {
            this.key = key;
        }
    }

    private Node<K> root;

    public void insert(K key) {
        Objects.requireNonNull(key, "key");
        root = insert(root, key);
    }

    public boolean contains(K key) {
        Objects.requireNonNull(key, "key");
        Node<K> cur = root;
        while (cur != null) {
            int cmp = key.compareTo(cur.key);
            if (cmp == 0) return true;
            cur = cmp < 0 ? cur.left : cur.right;
        }
        return false;
    }

    public int size() {
        return size(root);
    }

    public int height() {
        return height(root);
    }

    /** Returns the 0-based rank (number of strictly smaller keys). */
    public int rank(K key) {
        Objects.requireNonNull(key, "key");
        int r = 0;
        Node<K> cur = root;
        while (cur != null) {
            int cmp = key.compareTo(cur.key);
            if (cmp <= 0) {
                cur = cur.left;
            } else {
                r += 1 + size(cur.left);
                cur = cur.right;
            }
        }
        return r;
    }

    /** Returns the k-th smallest element (0-indexed). */
    public K select(int k) {
        if (k < 0 || k >= size()) {
            throw new IndexOutOfBoundsException("k=" + k + ", size=" + size());
        }
        Node<K> cur = root;
        while (cur != null) {
            int leftSize = size(cur.left);
            if (k == leftSize) return cur.key;
            if (k < leftSize) {
                cur = cur.left;
            } else {
                k -= leftSize + 1;
                cur = cur.right;
            }
        }
        throw new IllegalStateException("Unreachable");
    }

    private Node<K> insert(Node<K> node, K key) {
        if (node == null) return new Node<>(key);
        int cmp = key.compareTo(node.key);
        if (cmp < 0) node.left = insert(node.left, key);
        else if (cmp > 0) node.right = insert(node.right, key);
        else return node;

        update(node);
        return rebalance(node);
    }

    private Node<K> rebalance(Node<K> n) {
        int bf = height(n.left) - height(n.right);
        if (bf > 1) {
            if (height(n.left.left) < height(n.left.right)) {
                n.left = rotateLeft(n.left);
            }
            return rotateRight(n);
        }
        if (bf < -1) {
            if (height(n.right.right) < height(n.right.left)) {
                n.right = rotateRight(n.right);
            }
            return rotateLeft(n);
        }
        return n;
    }

    private Node<K> rotateRight(Node<K> y) {
        Node<K> x = y.left;
        y.left = x.right;
        x.right = y;
        update(y);
        update(x);
        return x;
    }

    private Node<K> rotateLeft(Node<K> x) {
        Node<K> y = x.right;
        x.right = y.left;
        y.left = x;
        update(x);
        update(y);
        return y;
    }

    private static <K> void update(Node<K> n) {
        n.height = 1 + Math.max(height(n.left), height(n.right));
        n.size = 1 + size(n.left) + size(n.right);
    }

    private static <K> int height(Node<K> n) { return n == null ? 0 : n.height; }
    private static <K> int size(Node<K> n) { return n == null ? 0 : n.size; }
}
