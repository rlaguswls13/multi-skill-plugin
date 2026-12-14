package com.msp.ds.skiplist;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Random;

/**
 * Thread-safe (synchronized) probabilistic SkipList maintaining keys in sorted order
 * with O(log N) search, insert, delete, and range iteration.
 */
public final class OrderedSkipList<K extends Comparable<K>, V> {

    private static final int MAX_LEVEL = 16;

    private static final class Node<K, V> {
        final K key;
        V value;
        final Node<K, V>[] forward;

        @SuppressWarnings("unchecked")
        Node(K key, V value, int level) {
            this.key = key;
            this.value = value;
            this.forward = (Node<K, V>[]) new Node[level + 1];
        }
    }

    private final Node<K, V> head = new Node<>(null, null, MAX_LEVEL);
    private final Random random;
    private int currentLevel;
    private int size;

    public OrderedSkipList(Random random) {
        this.random = Objects.requireNonNull(random, "random");
    }

    public synchronized void put(K key, V value) {
        Objects.requireNonNull(key, "key");
        Objects.requireNonNull(value, "value");
        @SuppressWarnings("unchecked")
        Node<K, V>[] update = (Node<K, V>[]) new Node[MAX_LEVEL + 1];
        Node<K, V> cur = head;
        for (int i = currentLevel; i >= 0; i--) {
            while (cur.forward[i] != null && cur.forward[i].key.compareTo(key) < 0) {
                cur = cur.forward[i];
            }
            update[i] = cur;
        }
        cur = cur.forward[0];
        if (cur != null && cur.key.compareTo(key) == 0) {
            cur.value = value;
            return;
        }
        int lvl = randomLevel();
        if (lvl > currentLevel) {
            for (int i = currentLevel + 1; i <= lvl; i++) update[i] = head;
            currentLevel = lvl;
        }
        Node<K, V> node = new Node<>(key, value, lvl);
        for (int i = 0; i <= lvl; i++) {
            node.forward[i] = update[i].forward[i];
            update[i].forward[i] = node;
        }
        size++;
    }

    public synchronized Optional<V> get(K key) {
        Objects.requireNonNull(key, "key");
        Node<K, V> cur = head;
        for (int i = currentLevel; i >= 0; i--) {
            while (cur.forward[i] != null && cur.forward[i].key.compareTo(key) < 0) {
                cur = cur.forward[i];
            }
        }
        cur = cur.forward[0];
        return (cur != null && cur.key.compareTo(key) == 0) ? Optional.of(cur.value) : Optional.empty();
    }

    public synchronized boolean remove(K key) {
        Objects.requireNonNull(key, "key");
        @SuppressWarnings("unchecked")
        Node<K, V>[] update = (Node<K, V>[]) new Node[MAX_LEVEL + 1];
        Node<K, V> cur = head;
        for (int i = currentLevel; i >= 0; i--) {
            while (cur.forward[i] != null && cur.forward[i].key.compareTo(key) < 0) {
                cur = cur.forward[i];
            }
            update[i] = cur;
        }
        cur = cur.forward[0];
        if (cur == null || cur.key.compareTo(key) != 0) return false;
        for (int i = 0; i <= currentLevel; i++) {
            if (update[i].forward[i] != cur) break;
            update[i].forward[i] = cur.forward[i];
        }
        while (currentLevel > 0 && head.forward[currentLevel] == null) currentLevel--;
        size--;
        return true;
    }

    public synchronized List<Map.Entry<K, V>> range(K fromInclusive, K toInclusive) {
        List<Map.Entry<K, V>> out = new ArrayList<>();
        Node<K, V> cur = head;
        for (int i = currentLevel; i >= 0; i--) {
            while (cur.forward[i] != null && cur.forward[i].key.compareTo(fromInclusive) < 0) {
                cur = cur.forward[i];
            }
        }
        cur = cur.forward[0];
        while (cur != null && cur.key.compareTo(toInclusive) <= 0) {
            out.add(Map.entry(cur.key, cur.value));
            cur = cur.forward[0];
        }
        return out;
    }

    public synchronized int size() { return size; }

    private int randomLevel() {
        int lvl = 0;
        while (lvl < MAX_LEVEL && random.nextBoolean()) lvl++;
        return lvl;
    }
}
