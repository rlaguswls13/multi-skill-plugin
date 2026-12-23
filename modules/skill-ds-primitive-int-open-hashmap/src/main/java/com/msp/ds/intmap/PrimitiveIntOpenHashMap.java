package com.msp.ds.intmap;

import java.util.Arrays;

/**
 * Pure Java 21 zero-boxing open-addressing int -> int hash map.
 */
public final class PrimitiveIntOpenHashMap {

    private static final byte EMPTY = 0;
    private static final byte OCCUPIED = 1;
    private static final byte DELETED = 2;

    private int[] keys;
    private int[] values;
    private byte[] states;
    private int size;
    private int usedSlots;
    private int threshold;

    public PrimitiveIntOpenHashMap(int initialCapacity) {
        int cap = Integer.highestOneBit(Math.max(16, initialCapacity) - 1) << 1;
        this.keys = new int[cap];
        this.values = new int[cap];
        this.states = new byte[cap];
        this.threshold = (int) (cap * 0.7);
    }

    public PrimitiveIntOpenHashMap() {
        this(16);
    }

    public void put(int key, int value) {
        if (usedSlots >= threshold) {
            rehash(keys.length << 1);
        }
        int mask = keys.length - 1;
        int idx = mix(key) & mask;
        int firstDeleted = -1;
        while (states[idx] != EMPTY) {
            if (states[idx] == OCCUPIED && keys[idx] == key) {
                values[idx] = value;
                return;
            }
            if (states[idx] == DELETED && firstDeleted < 0) {
                firstDeleted = idx;
            }
            idx = (idx + 1) & mask;
        }
        int target = firstDeleted >= 0 ? firstDeleted : idx;
        if (states[target] == EMPTY) {
            usedSlots++;
        }
        keys[target] = key;
        values[target] = value;
        states[target] = OCCUPIED;
        size++;
    }

    public int getOrDefault(int key, int defaultValue) {
        int slot = findSlot(key);
        return slot >= 0 ? values[slot] : defaultValue;
    }

    public boolean containsKey(int key) {
        return findSlot(key) >= 0;
    }

    public boolean remove(int key) {
        int slot = findSlot(key);
        if (slot < 0) {
            return false;
        }
        states[slot] = DELETED;
        size--;
        return true;
    }

    public int size() {
        return size;
    }

    public void clear() {
        Arrays.fill(states, EMPTY);
        size = 0;
        usedSlots = 0;
    }

    private int findSlot(int key) {
        int mask = keys.length - 1;
        int idx = mix(key) & mask;
        while (states[idx] != EMPTY) {
            if (states[idx] == OCCUPIED && keys[idx] == key) {
                return idx;
            }
            idx = (idx + 1) & mask;
        }
        return -1;
    }

    private void rehash(int newCap) {
        int[] oldKeys = keys;
        int[] oldVals = values;
        byte[] oldStates = states;
        keys = new int[newCap];
        values = new int[newCap];
        states = new byte[newCap];
        threshold = (int) (newCap * 0.7);
        size = 0;
        usedSlots = 0;
        for (int i = 0; i < oldKeys.length; i++) {
            if (oldStates[i] == OCCUPIED) {
                put(oldKeys[i], oldVals[i]);
            }
        }
    }

    private static int mix(int x) {
        int h = x * 0x9E3779B9;
        return h ^ (h >>> 16);
    }
}
