package com.msp.ds.pairingheap;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * Pure Java Mergeable Pairing Heap (practical alternative to Fibonacci Heap).
 * Provides O(1) insert, findMin, and meld/merge, and amortized O(log n) extractMin.
 */
public final class PairingHeap<T extends Comparable<T>> {

    private static final class Node<T> {
        final T value;
        Node<T> child;
        Node<T> sibling;

        Node(T value) {
            this.value = value;
        }
    }

    private Node<T> root;
    private int size;

    public void insert(T value) {
        Objects.requireNonNull(value, "value");
        root = meld(root, new Node<>(value));
        size++;
    }

    public Optional<T> peekMin() {
        return root == null ? Optional.empty() : Optional.of(root.value);
    }

    public Optional<T> extractMin() {
        if (root == null) return Optional.empty();
        T min = root.value;
        root = mergePairs(root.child);
        size--;
        return Optional.of(min);
    }

    public void mergeWith(PairingHeap<T> other) {
        Objects.requireNonNull(other, "other");
        if (other == this || other.root == null) return;
        this.root = meld(this.root, other.root);
        this.size += other.size;
        other.root = null;
        other.size = 0;
    }

    public int size() { return size; }
    public boolean isEmpty() { return size == 0; }

    private Node<T> meld(Node<T> a, Node<T> b) {
        if (a == null) return b;
        if (b == null) return a;
        if (a.value.compareTo(b.value) <= 0) {
            b.sibling = a.child;
            a.child = b;
            return a;
        } else {
            a.sibling = b.child;
            b.child = a;
            return b;
        }
    }

    private Node<T> mergePairs(Node<T> firstSibling) {
        if (firstSibling == null || firstSibling.sibling == null) {
            return firstSibling;
        }
        List<Node<T>> pairs = new ArrayList<>();
        Node<T> cur = firstSibling;
        while (cur != null) {
            Node<T> a = cur;
            Node<T> b = cur.sibling;
            if (b == null) {
                a.sibling = null;
                pairs.add(a);
                break;
            }
            cur = b.sibling;
            a.sibling = null;
            b.sibling = null;
            pairs.add(meld(a, b));
        }
        Node<T> result = pairs.get(pairs.size() - 1);
        for (int i = pairs.size() - 2; i >= 0; i--) {
            result = meld(pairs.get(i), result);
        }
        return result;
    }
}
