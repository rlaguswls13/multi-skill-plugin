package com.msp.ds.treap;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Random;

/**
 * Randomized Treap (BST by key, Max-Heap by random priority) supporting O(log N)
 * insert, delete, contains, in-order traversal, and k-th smallest element selection.
 */
public final class RandomizedTreap<K extends Comparable<K>> {

    private static final class Node<K> {
        final K key;
        final int priority;
        Node<K> left, right;
        int subtreeSize = 1;

        Node(K key, int priority) {
            this.key = key;
            this.priority = priority;
        }
    }

    private final Random random;
    private Node<K> root;

    public RandomizedTreap(Random random) {
        this.random = Objects.requireNonNull(random, "random");
    }

    public boolean insert(K key) {
        Objects.requireNonNull(key, "key");
        if (contains(key)) return false;
        root = insert(root, new Node<>(key, random.nextInt()));
        return true;
    }

    public boolean delete(K key) {
        Objects.requireNonNull(key, "key");
        if (!contains(key)) return false;
        root = delete(root, key);
        return true;
    }

    public boolean contains(K key) {
        Node<K> cur = root;
        while (cur != null) {
            int cmp = key.compareTo(cur.key);
            if (cmp == 0) return true;
            cur = cmp < 0 ? cur.left : cur.right;
        }
        return false;
    }

    public K kthSmallest(int zeroBasedIndex) {
        if (zeroBasedIndex < 0 || zeroBasedIndex >= size()) {
            throw new IndexOutOfBoundsException("Index " + zeroBasedIndex + " out of bounds for size " + size());
        }
        Node<K> cur = root;
        int k = zeroBasedIndex;
        while (cur != null) {
            int leftSize = sz(cur.left);
            if (k < leftSize) cur = cur.left;
            else if (k == leftSize) return cur.key;
            else { k -= leftSize + 1; cur = cur.right; }
        }
        throw new IllegalStateException("Unreachable");
    }

    public List<K> inOrder() {
        List<K> out = new ArrayList<>(size());
        collect(root, out);
        return out;
    }

    public int size() { return sz(root); }

    private void collect(Node<K> n, List<K> out) {
        if (n == null) return;
        collect(n.left, out);
        out.add(n.key);
        collect(n.right, out);
    }

    private Node<K> insert(Node<K> cur, Node<K> item) {
        if (cur == null) return item;
        if (item.key.compareTo(cur.key) < 0) {
            cur.left = insert(cur.left, item);
            if (cur.left.priority > cur.priority) cur = rotateRight(cur);
        } else {
            cur.right = insert(cur.right, item);
            if (cur.right.priority > cur.priority) cur = rotateLeft(cur);
        }
        updateSize(cur);
        return cur;
    }

    private Node<K> delete(Node<K> cur, K key) {
        if (cur == null) return null;
        int cmp = key.compareTo(cur.key);
        if (cmp < 0) cur.left = delete(cur.left, key);
        else if (cmp > 0) cur.right = delete(cur.right, key);
        else return merge(cur.left, cur.right);
        updateSize(cur);
        return cur;
    }

    private Node<K> merge(Node<K> a, Node<K> b) {
        if (a == null) return b;
        if (b == null) return a;
        if (a.priority > b.priority) {
            a.right = merge(a.right, b);
            updateSize(a);
            return a;
        } else {
            b.left = merge(a, b.left);
            updateSize(b);
            return b;
        }
    }

    private Node<K> rotateRight(Node<K> y) {
        Node<K> x = y.left;
        y.left = x.right;
        x.right = y;
        updateSize(y);
        updateSize(x);
        return x;
    }

    private Node<K> rotateLeft(Node<K> x) {
        Node<K> y = x.right;
        x.right = y.left;
        y.left = x;
        updateSize(x);
        updateSize(y);
        return y;
    }

    private int sz(Node<K> n) { return n == null ? 0 : n.subtreeSize; }
    private void updateSize(Node<K> n) { if (n != null) n.subtreeSize = 1 + sz(n.left) + sz(n.right); }
}
