package com.msp.bin.xxhash;

import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.*;

class XxHashTest {

    private static final int PRIME32_1 = 0x9E3779B1;

    @Test
    void matchesOfficialReferenceVectorsForEmptyInput() {
        byte[] empty = new byte[0];

        assertEquals(0x02CC5D05, XxHash.hash32(empty, 0));
        assertEquals("02cc5d05", XxHash.hash32Hex(empty, 0));
        assertEquals(0x36B78AE7, XxHash.hash32(empty, PRIME32_1));

        assertEquals(0xEF46DB3751D8E999L, XxHash.hash64(empty, 0L));
        assertEquals("ef46db3751d8e999", XxHash.hash64Hex(empty, 0L));
        assertEquals(0xAC75FDA2929B17EFL, XxHash.hash64(empty, PRIME32_1 & 0xFFFFFFFFL));
    }

    @Test
    void matchesOfficialReferenceVectorsForShortAndMultiStripeInputs() {
        // 1-byte zero buffer (seed 0 & PRIME32_1)
        byte[] oneZero = new byte[]{0x00};
        assertEquals(0xCF65B03E, XxHash.hash32(oneZero, 0));
        assertEquals(0xB4545AA4, XxHash.hash32(oneZero, PRIME32_1));
        assertEquals(0xE934A84ADB052768L, XxHash.hash64(oneZero, 0L));
        assertEquals(0x5014607643A9B4C3L, XxHash.hash64(oneZero, PRIME32_1 & 0xFFFFFFFFL));

        // Short ASCII inputs (< 16 bytes)
        assertEquals(0x32D153FF, XxHash.hash32("abc", 0));
        assertEquals(0x44BC2CF5AD770999L, XxHash.hash64("abc", 0L));

        assertEquals(0xCEBB6622, XxHash.hash32("hello world", 0));
        assertEquals(0x45AB6734B21E6968L, XxHash.hash64("hello world", 0L));

        // Multi-stripe inputs (>= 32 bytes, exercising 16B/32B stripe loops + 8B/4B/1B tails)
        assertEquals(0xE2293B2F, XxHash.hash32("Nobody inspects the spammish repetition", 0));

        String fox = "The quick brown fox jumps over the lazy dog";
        assertEquals(0xE85EA4DE, XxHash.hash32(fox, 0));
        assertEquals("e85ea4de", XxHash.hash32Hex(fox.getBytes(StandardCharsets.UTF_8), 0));
        assertEquals(0x0B242D361FDA71BCL, XxHash.hash64(fox, 0L));
        assertEquals("0b242d361fda71bc", XxHash.hash64Hex(fox.getBytes(StandardCharsets.UTF_8), 0L));
    }

    @Test
    void computesConsistentHashesForStringsAndSlices() {
        String sample = "multi-skill-plugin-xxhash-consistent-hashing-key-0123456789";
        byte[] bytes = sample.getBytes(StandardCharsets.UTF_8);

        assertEquals(XxHash.hash32(bytes, 42), XxHash.hash32(sample, 42));
        assertEquals(XxHash.hash64(bytes, 42L), XxHash.hash64(sample, 42L));

        // Slice hashing must match hashing the extracted subarray
        byte[] padded = ("PREFIX_" + sample + "_SUFFIX").getBytes(StandardCharsets.UTF_8);
        assertEquals(XxHash.hash32(bytes, 7), XxHash.hash32(padded, 7, bytes.length, 7));
        assertEquals(XxHash.hash64(bytes, 7L), XxHash.hash64(padded, 7, bytes.length, 7L));
    }

    @Test
    void differentSeedsAndSingleBitChangesProduceDistinctHashes() {
        byte[] a = "partition-key-alpha-0001".getBytes(StandardCharsets.UTF_8);
        byte[] b = "partition-key-alpha-0002".getBytes(StandardCharsets.UTF_8);

        assertNotEquals(XxHash.hash32(a, 0), XxHash.hash32(a, 1));
        assertNotEquals(XxHash.hash64(a, 0L), XxHash.hash64(a, 1L));
        assertNotEquals(XxHash.hash32(a, 0), XxHash.hash32(b, 0));
        assertNotEquals(XxHash.hash64(a, 0L), XxHash.hash64(b, 0L));
    }

    @Test
    void rejectsNullAndOutOfBoundsSlices() {
        assertThrows(NullPointerException.class, () -> XxHash.hash32((byte[]) null));
        assertThrows(NullPointerException.class, () -> XxHash.hash64((byte[]) null));
        assertThrows(IllegalArgumentException.class, () -> XxHash.hash32(new byte[4], -1, 2, 0));
        assertThrows(IllegalArgumentException.class, () -> XxHash.hash64(new byte[4], 2, 5, 0L));
    }
}
