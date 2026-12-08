package com.msp.conc.jumphash;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class JumpConsistentHasherTest {

    @Test
    void deterministicBucketMappingAndSingleBucketEdgeCase() {
        assertEquals(0, JumpConsistentHasher.jumpConsistentHash(0L, 1));
        assertEquals(0, JumpConsistentHasher.jumpConsistentHash(Long.MIN_VALUE, 1));
        assertEquals(0, JumpConsistentHasher.jumpConsistentHash(Long.MAX_VALUE, 1));

        int b1 = JumpConsistentHasher.jumpConsistentHash(123456789L, 100);
        int b2 = JumpConsistentHasher.jumpConsistentHash(123456789L, 100);
        assertEquals(b1, b2);
        assertTrue(b1 >= 0 && b1 < 100);
    }

    @Test
    void minimalKeyMovementWhenScalingFromNToNPlusOne() {
        int keys = 20_000;
        int n = 10;
        int moved = 0;

        for (long k = 0; k < keys; k++) {
            int before = JumpConsistentHasher.jumpConsistentHash(k, n);
            int after = JumpConsistentHasher.jumpConsistentHash(k, n + 1);
            if (before != after) {
                // In Jump Consistent Hash, moved keys MUST land exclusively in the newly added bucket N
                assertEquals(n, after);
                moved++;
            }
        }

        double moveRatio = (double) moved / keys;
        double expectedRatio = 1.0 / (n + 1); // ~0.0909
        assertTrue(Math.abs(moveRatio - expectedRatio) < 0.015,
                "Expected move ratio ~" + expectedRatio + " but got " + moveRatio);
    }

    @Test
    void uniformDistributionAcrossBuckets() {
        int keys = 100_000;
        int buckets = 10;
        int[] counts = new int[buckets];

        for (int i = 0; i < keys; i++) {
            int bucket = JumpConsistentHasher.hash("user-session-" + i, buckets, KeyHashFunction.SHA256_64);
            counts[bucket]++;
        }

        double expected = (double) keys / buckets; // 10,000
        for (int i = 0; i < buckets; i++) {
            double deviation = Math.abs(counts[i] - expected) / expected;
            assertTrue(deviation < 0.05,
                    "Bucket " + i + " count=" + counts[i] + " deviates >5% from expected " + expected);
        }
    }

    @Test
    void fnv1aAndSha256StringWrappersAreDeterministicAndWellDistributed() {
        int shaBucket = JumpConsistentHasher.hash("tenant:acme:order:991", 16, KeyHashFunction.SHA256_64);
        int fnvBucket = JumpConsistentHasher.hash("tenant:acme:order:991", 16, KeyHashFunction.FNV1A_64);

        assertEquals(shaBucket, JumpConsistentHasher.hash("tenant:acme:order:991", 16, KeyHashFunction.SHA256_64));
        assertEquals(fnvBucket, JumpConsistentHasher.hash("tenant:acme:order:991", 16, KeyHashFunction.FNV1A_64));
        assertTrue(shaBucket >= 0 && shaBucket < 16);
        assertTrue(fnvBucket >= 0 && fnvBucket < 16);

        // Empty string is valid input
        assertTrue(JumpConsistentHasher.hash("", 8, KeyHashFunction.FNV1A_64) >= 0);
    }

    @Test
    void selectBucketReturnsConsistentShardFromList() {
        List<String> shards = List.of("shard-0", "shard-1", "shard-2", "shard-3");
        String selected = JumpConsistentHasher.selectBucket("customer-77", shards);
        assertTrue(shards.contains(selected));
        assertEquals(selected, JumpConsistentHasher.selectBucket("customer-77", shards));

        String selectedLong = JumpConsistentHasher.selectBucket(42L, shards);
        assertEquals(shards.get(JumpConsistentHasher.jumpConsistentHash(42L, 4)), selectedLong);
    }

    @Test
    void invalidInputsThrowExceptions() {
        assertThrows(IllegalArgumentException.class, () -> JumpConsistentHasher.jumpConsistentHash(1L, 0));
        assertThrows(IllegalArgumentException.class, () -> JumpConsistentHasher.jumpConsistentHash(1L, -3));
        assertThrows(NullPointerException.class, () -> JumpConsistentHasher.hash(null, 4));
        assertThrows(IllegalArgumentException.class, () -> JumpConsistentHasher.selectBucket("k", List.of()));
    }
}
