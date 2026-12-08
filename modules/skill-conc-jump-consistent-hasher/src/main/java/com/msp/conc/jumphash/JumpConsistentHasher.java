package com.msp.conc.jumphash;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.List;
import java.util.Objects;

/**
 * Pure Java 21 implementation of Google's Jump Consistent Hash (Lamping &amp; Veach, 2014).
 *
 * <p>Provides O(ln(numBuckets)) time, O(1) memory, uniform bucket distribution, and minimal
 * key movement (~1/(N+1) when scaling from N to N+1 buckets).
 */
public final class JumpConsistentHasher {

    private static final long FNV1A_64_OFFSET_BASIS = 0xcbf29ce484222325L;
    private static final long FNV1A_64_PRIME = 0x100000001b3L;

    private JumpConsistentHasher() {
    }

    /**
     * Maps a 64-bit {@code key} uniformly to a bucket index in {@code [0, numBuckets)}.
     *
     * @param key        64-bit hash key
     * @param numBuckets number of buckets (must be &gt;= 1)
     * @return bucket index in {@code [0, numBuckets)}
     */
    public static int jumpConsistentHash(long key, int numBuckets) {
        if (numBuckets <= 0) {
            throw new IllegalArgumentException("numBuckets must be positive, got: " + numBuckets);
        }
        long b = -1L;
        long j = 0L;
        long k = key;
        while (j < numBuckets) {
            b = j;
            k = k * 2862933555777941757L + 1L;
            j = (long) ((b + 1L) * (0x1.0p31 / ((k >>> 33) + 1L)));
        }
        return (int) b;
    }

    /**
     * Hashes a UTF-8 string key using {@link KeyHashFunction#SHA256_64} and maps it to {@code [0, numBuckets)}.
     */
    public static int hash(String key, int numBuckets) {
        return hash(key, numBuckets, KeyHashFunction.SHA256_64);
    }

    /**
     * Hashes a UTF-8 string key using the specified {@link KeyHashFunction} and maps it to {@code [0, numBuckets)}.
     */
    public static int hash(String key, int numBuckets, KeyHashFunction hashFunction) {
        long key64 = hashToLong(key, hashFunction);
        return jumpConsistentHash(key64, numBuckets);
    }

    /**
     * Converts a string key to a 64-bit {@code long} using the selected hash function.
     */
    public static long hashToLong(String key, KeyHashFunction hashFunction) {
        Objects.requireNonNull(key, "key must not be null");
        Objects.requireNonNull(hashFunction, "hashFunction must not be null");
        byte[] bytes = key.getBytes(StandardCharsets.UTF_8);
        return switch (hashFunction) {
            case FNV1A_64 -> fnv1a64(bytes);
            case SHA256_64 -> sha256ToLong(bytes);
        };
    }

    /**
     * Selects an element from {@code buckets} for a 64-bit key.
     */
    public static <T> T selectBucket(long key, List<T> buckets) {
        Objects.requireNonNull(buckets, "buckets must not be null");
        if (buckets.isEmpty()) {
            throw new IllegalArgumentException("buckets must not be empty");
        }
        return buckets.get(jumpConsistentHash(key, buckets.size()));
    }

    /**
     * Selects an element from {@code buckets} for a string key using {@link KeyHashFunction#SHA256_64}.
     */
    public static <T> T selectBucket(String key, List<T> buckets) {
        Objects.requireNonNull(buckets, "buckets must not be null");
        if (buckets.isEmpty()) {
            throw new IllegalArgumentException("buckets must not be empty");
        }
        return buckets.get(hash(key, buckets.size(), KeyHashFunction.SHA256_64));
    }

    /**
     * Computes the 64-bit FNV-1a hash of {@code data}.
     */
    public static long fnv1a64(byte[] data) {
        Objects.requireNonNull(data, "data must not be null");
        long hash = FNV1A_64_OFFSET_BASIS;
        for (byte b : data) {
            hash ^= (b & 0xffL);
            hash *= FNV1A_64_PRIME;
        }
        return hash;
    }

    /**
     * Computes SHA-256 of {@code data} and returns its first 8 bytes as a big-endian 64-bit {@code long}.
     */
    public static long sha256ToLong(byte[] data) {
        Objects.requireNonNull(data, "data must not be null");
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] digest = md.digest(data);
            long result = 0L;
            for (int i = 0; i < 8; i++) {
                result = (result << 8) | (digest[i] & 0xffL);
            }
            return result;
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 algorithm unavailable", e);
        }
    }
}
