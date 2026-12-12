package com.msp.prob.blockedbloom;

import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.*;

class BlockedBloomFilterTest {

    @Test
    void zeroFalseNegativesOnTenThousandInsertions() {
        BlockedBloomFilter filter = BlockedBloomFilter.create(10_000, 0.01);

        for (int i = 0; i < 10_000; i++) {
            filter.add("session-" + i);
        }

        for (int i = 0; i < 10_000; i++) {
            assertTrue(filter.mightContain("session-" + i), "False negative for session-" + i);
        }

        long approx = filter.approximateElementCount();
        assertTrue(approx > 8_500 && approx < 11_500, "Unexpected approximate count: " + approx);
    }

    @Test
    void empiricalFalsePositiveRateStaysNearTarget() {
        BlockedBloomFilter filter = BlockedBloomFilter.create(5_000, 0.01);
        for (int i = 0; i < 5_000; i++) {
            filter.add("in-set-" + i);
        }

        int probes = 50_000;
        int fp = 0;
        for (int i = 0; i < probes; i++) {
            if (filter.mightContain("not-in-set-" + i)) {
                fp++;
            }
        }

        double rate = (double) fp / probes;
        assertTrue(rate < 0.025, "Expected blocked Bloom FPR < 2.5% for 1% target, got " + rate);
    }

    @Test
    void enforces512BitCacheLineBlockAlignment() {
        BlockedBloomFilter filter = BlockedBloomFilter.create(1_000, 0.01);

        assertEquals(512, filter.blockBits());
        assertEquals(64, filter.blockBytes());
        assertEquals((long) filter.blockCount() * 512L, filter.bitSize());
        assertEquals((long) filter.blockCount() * 64L, filter.memoryBytes());
        assertTrue(filter.hashFunctionCount() >= 1);
    }

    @Test
    void mergesTwoCompatibleFiltersWithoutFalseNegatives() {
        BlockedBloomFilter shardA = BlockedBloomFilter.withBlocks(64, 5);
        BlockedBloomFilter shardB = BlockedBloomFilter.withBlocks(64, 5);

        for (int i = 0; i < 500; i++) {
            shardA.add("shardA-" + i);
            shardB.add("shardB-" + i);
        }

        BlockedBloomFilter merged = shardA.merge(shardB);
        for (int i = 0; i < 500; i++) {
            assertTrue(merged.mightContain("shardA-" + i));
            assertTrue(merged.mightContain("shardB-" + i));
        }

        BlockedBloomFilter incompatible = BlockedBloomFilter.withBlocks(32, 5);
        assertThrows(IllegalArgumentException.class, () -> shardA.merge(incompatible));
    }

    @Test
    void supportsByteArraysAndClear() {
        BlockedBloomFilter filter = BlockedBloomFilter.withBlocks(16, 4);
        byte[] payload = "binary-key-42".getBytes(StandardCharsets.UTF_8);

        assertTrue(filter.add(payload));
        assertFalse(filter.add(payload)); // already set all bits
        assertTrue(filter.mightContain(payload));

        filter.clear();
        assertFalse(filter.mightContain(payload));
        assertEquals(0L, filter.approximateElementCount());
    }

    @Test
    void rejectsInvalidParametersAndNullInputs() {
        assertThrows(IllegalArgumentException.class, () -> BlockedBloomFilter.create(0, 0.01));
        assertThrows(IllegalArgumentException.class, () -> BlockedBloomFilter.create(100, 0.0));
        assertThrows(IllegalArgumentException.class, () -> BlockedBloomFilter.create(100, 1.0));
        assertThrows(IllegalArgumentException.class, () -> BlockedBloomFilter.withBlocks(0, 4));
        assertThrows(IllegalArgumentException.class, () -> BlockedBloomFilter.withBlocks(4, 0));

        BlockedBloomFilter filter = BlockedBloomFilter.withBlocks(4, 3);
        assertThrows(NullPointerException.class, () -> filter.add((String) null));
        assertThrows(NullPointerException.class, () -> filter.add((byte[]) null));
        assertThrows(NullPointerException.class, () -> filter.mightContain((String) null));
        assertThrows(NullPointerException.class, () -> filter.merge(null));
    }
}
