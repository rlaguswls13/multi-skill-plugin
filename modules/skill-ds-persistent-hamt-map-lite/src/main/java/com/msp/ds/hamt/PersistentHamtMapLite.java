package com.msp.ds.hamt;

import java.util.Arrays;
import java.util.Objects;
import java.util.Optional;

/**
 * Structural-sharing immutable Persistent Hash Array Mapped Trie (HAMT-Lite) map.
 */
public final class PersistentHamtMapLite<K, V> {

    private interface Node<K, V> {
        V get(int shift, int hash, K key);
        Node<K, V> put(int shift, int hash, K key, V val, boolean[] added);
        Node<K, V> remove(int shift, int hash, K key, boolean[] removed);
    }

    private record LeafNode<K, V>(int hash, K key, V value) implements Node<K, V> {
        @Override
        public V get(int shift, int h, K k) {
            return (h == hash && Objects.equals(k, key)) ? value : null;
        }

        @Override
        public Node<K, V> put(int shift, int h, K k, V v, boolean[] added) {
            if (h == hash && Objects.equals(k, key)) {
                return new LeafNode<>(h, k, v);
            }
            if (h == hash) {
                added[0] = true;
                return new CollisionNode<>(hash, new Object[]{key, k}, new Object[]{value, v});
            }
            BitmapNode<K, V> branch = new BitmapNode<>(1 << mask(hash, shift), new Node[]{this});
            return branch.put(shift, h, k, v, added);
        }

        @Override
        public Node<K, V> remove(int shift, int h, K k, boolean[] removed) {
            if (h == hash && Objects.equals(k, key)) {
                removed[0] = true;
                return null;
            }
            return this;
        }
    }

    private record CollisionNode<K, V>(int hash, Object[] keys, Object[] vals) implements Node<K, V> {
        @Override
        @SuppressWarnings("unchecked")
        public V get(int shift, int h, K k) {
            if (h != hash) return null;
            for (int i = 0; i < keys.length; i++) {
                if (Objects.equals(keys[i], k)) return (V) vals[i];
            }
            return null;
        }

        @Override
        public Node<K, V> put(int shift, int h, K k, V v, boolean[] added) {
            if (h == hash) {
                for (int i = 0; i < keys.length; i++) {
                    if (Objects.equals(keys[i], k)) {
                        Object[] nv = vals.clone();
                        nv[i] = v;
                        return new CollisionNode<>(hash, keys, nv);
                    }
                }
                added[0] = true;
                Object[] nk = Arrays.copyOf(keys, keys.length + 1);
                Object[] nv = Arrays.copyOf(vals, vals.length + 1);
                nk[keys.length] = k;
                nv[vals.length] = v;
                return new CollisionNode<>(hash, nk, nv);
            }
            BitmapNode<K, V> branch = new BitmapNode<>(1 << mask(hash, shift), new Node[]{this});
            return branch.put(shift, h, k, v, added);
        }

        @Override
        @SuppressWarnings("unchecked")
        public Node<K, V> remove(int shift, int h, K k, boolean[] removed) {
            if (h != hash) return this;
            int idx = -1;
            for (int i = 0; i < keys.length; i++) {
                if (Objects.equals(keys[i], k)) { idx = i; break; }
            }
            if (idx < 0) return this;
            removed[0] = true;
            if (keys.length == 2) {
                int other = idx == 0 ? 1 : 0;
                return new LeafNode<>(hash, (K) keys[other], (V) vals[other]);
            }
            Object[] nk = new Object[keys.length - 1];
            Object[] nv = new Object[vals.length - 1];
            System.arraycopy(keys, 0, nk, 0, idx);
            System.arraycopy(keys, idx + 1, nk, idx, keys.length - idx - 1);
            System.arraycopy(vals, 0, nv, 0, idx);
            System.arraycopy(vals, idx + 1, nv, idx, vals.length - idx - 1);
            return new CollisionNode<>(hash, nk, nv);
        }
    }

    private record BitmapNode<K, V>(int bitmap, Node<K, V>[] children) implements Node<K, V> {
        @Override
        public V get(int shift, int h, K k) {
            int bit = 1 << mask(h, shift);
            if ((bitmap & bit) == 0) return null;
            return children[index(bitmap, bit)].get(shift + 5, h, k);
        }

        @Override
        @SuppressWarnings("unchecked")
        public Node<K, V> put(int shift, int h, K k, V v, boolean[] added) {
            int bit = 1 << mask(h, shift);
            int idx = index(bitmap, bit);
            if ((bitmap & bit) != 0) {
                Node<K, V> updated = children[idx].put(shift + 5, h, k, v, added);
                Node<K, V>[] next = children.clone();
                next[idx] = updated;
                return new BitmapNode<>(bitmap, next);
            }
            added[0] = true;
            Node<K, V>[] next = new Node[children.length + 1];
            System.arraycopy(children, 0, next, 0, idx);
            next[idx] = new LeafNode<>(h, k, v);
            System.arraycopy(children, idx, next, idx + 1, children.length - idx);
            return new BitmapNode<>(bitmap | bit, next);
        }

        @Override
        @SuppressWarnings("unchecked")
        public Node<K, V> remove(int shift, int h, K k, boolean[] removed) {
            int bit = 1 << mask(h, shift);
            if ((bitmap & bit) == 0) return this;
            int idx = index(bitmap, bit);
            Node<K, V> updated = children[idx].remove(shift + 5, h, k, removed);
            if (!removed[0]) return this;
            if (updated == null) {
                if (children.length == 1) return null;
                Node<K, V>[] next = new Node[children.length - 1];
                System.arraycopy(children, 0, next, 0, idx);
                System.arraycopy(children, idx + 1, next, idx, children.length - idx - 1);
                return new BitmapNode<>(bitmap ^ bit, next);
            }
            Node<K, V>[] next = children.clone();
            next[idx] = updated;
            return new BitmapNode<>(bitmap, next);
        }
    }

    private final Node<K, V> root;
    private final int size;

    private PersistentHamtMapLite(Node<K, V> root, int size) {
        this.root = root;
        this.size = size;
    }

    public static <K, V> PersistentHamtMapLite<K, V> empty() {
        return new PersistentHamtMapLite<>(null, 0);
    }

    public int size() {
        return size;
    }

    public Optional<V> get(K key) {
        Objects.requireNonNull(key, "key must not be null");
        if (root == null) return Optional.empty();
        return Optional.ofNullable(root.get(0, key.hashCode(), key));
    }

    public PersistentHamtMapLite<K, V> put(K key, V value) {
        Objects.requireNonNull(key, "key must not be null");
        Objects.requireNonNull(value, "value must not be null");
        int h = key.hashCode();
        if (root == null) {
            return new PersistentHamtMapLite<>(new LeafNode<>(h, key, value), 1);
        }
        boolean[] added = {false};
        Node<K, V> nextRoot = root.put(0, h, key, value, added);
        return new PersistentHamtMapLite<>(nextRoot, added[0] ? size + 1 : size);
    }

    public PersistentHamtMapLite<K, V> remove(K key) {
        Objects.requireNonNull(key, "key must not be null");
        if (root == null) return this;
        boolean[] removed = {false};
        Node<K, V> nextRoot = root.remove(0, key.hashCode(), key, removed);
        return removed[0] ? new PersistentHamtMapLite<>(nextRoot, size - 1) : this;
    }

    private static int mask(int hash, int shift) {
        return (hash >>> shift) & 0x1F;
    }

    private static int index(int bitmap, int bit) {
        return Integer.bitCount(bitmap & (bit - 1));
    }
}
