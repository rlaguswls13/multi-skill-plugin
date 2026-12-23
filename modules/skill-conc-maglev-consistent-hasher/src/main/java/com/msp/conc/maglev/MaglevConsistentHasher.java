package com.msp.conc.maglev;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;

/**
 * Pure Java implementation of Google Maglev consistent hashing with O(1) lookup table
 * and minimal key remapping upon backend membership changes.
 */
public final class MaglevConsistentHasher {

    private final List<String> backends;
    private final int tableSize;
    private final int[] lookupTable;

    public MaglevConsistentHasher(List<String> backends, int primeTableSize) {
        Objects.requireNonNull(backends, "backends must not be null");
        if (backends.isEmpty()) {
            throw new IllegalArgumentException("backends must not be empty");
        }
        if (!isPrime(primeTableSize) || primeTableSize < backends.size()) {
            throw new IllegalArgumentException("primeTableSize must be prime and >= backends.size()");
        }
        this.backends = List.copyOf(backends);
        this.tableSize = primeTableSize;
        this.lookupTable = populate();
    }

    public String lookup(String key) {
        Objects.requireNonNull(key, "key must not be null");
        int idx = Math.floorMod(hash32(key, 0), tableSize);
        return backends.get(lookupTable[idx]);
    }

    public int tableSize() {
        return tableSize;
    }

    private int[] populate() {
        int n = backends.size();
        int m = tableSize;
        int[][] perm = new int[n][2]; // [offset, skip]
        for (int i = 0; i < n; i++) {
            String b = backends.get(i);
            perm[i][0] = Math.floorMod(hash32(b, 1), m);
            perm[i][1] = Math.floorMod(hash32(b, 2), m - 1) + 1;
        }
        int[] next = new int[n];
        int[] entry = new int[m];
        Arrays.fill(entry, -1);
        int filled = 0;
        while (filled < m) {
            for (int i = 0; i < n; i++) {
                int c = (int) (((long) perm[i][0] + (long) next[i] * perm[i][1]) % m);
                while (entry[c] >= 0) {
                    next[i]++;
                    c = (int) (((long) perm[i][0] + (long) next[i] * perm[i][1]) % m);
                }
                entry[c] = i;
                next[i]++;
                filled++;
                if (filled == m) break;
            }
        }
        return entry;
    }

    private static int hash32(String s, int seed) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            md.update((byte) seed);
            byte[] d = md.digest(s.getBytes(StandardCharsets.UTF_8));
            return ((d[0] & 0xFF) << 24) | ((d[1] & 0xFF) << 16) | ((d[2] & 0xFF) << 8) | (d[3] & 0xFF);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    private static boolean isPrime(int n) {
        if (n < 2) return false;
        for (int i = 2; (long) i * i <= n; i++) {
            if (n % i == 0) return false;
        }
        return true;
    }
}
