package com.msp.prob.ribbonfilter;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class RibbonFilterTest {

    @Test
    void zeroFalseNegativesOnTenThousandKeys() {
        List<String> keys = new ArrayList<>(10_000);
        for (int i = 0; i < 10_000; i++) {
            keys.add("ribbon-key-" + i);
        }

        RibbonFilter filter = RibbonFilter.build(keys);
        assertEquals(10_000, filter.itemCount());

        for (String key : keys) {
            assertTrue(filter.mightContain(key), "RibbonFilter false negative for " + key);
        }
    }

    @Test
    void falsePositiveRateMatches8BitFingerprintBound() {
        List<String> inserted = new ArrayList<>(5_000);
        for (int i = 0; i < 5_000; i++) {
            inserted.add("member-" + i);
        }

        RibbonFilter filter = RibbonFilter.build(inserted);

        int probes = 50_000;
        int falsePositives = 0;
        for (int i = 0; i < probes; i++) {
            if (filter.mightContain("non-member-" + i)) {
                falsePositives++;
            }
        }

        double empiricalFpr = (double) falsePositives / probes;
        assertEquals(1.0 / 256.0, filter.estimatedFpr(), 1e-12);
        assertTrue(empiricalFpr > 0.001 && empiricalFpr < 0.008,
                "Expected Ribbon 8-bit FPR near 0.39%, got " + empiricalFpr);
    }

    @Test
    void achievesCompactSpaceBelow9Point5BitsPerKey() {
        List<String> keys = new ArrayList<>(10_000);
        for (int i = 0; i < 10_000; i++) {
            keys.add("compact-key-" + i);
        }

        RibbonFilter filter = RibbonFilter.build(keys);
        // Standard Bloom for 0.39% FPR requires ~11.54 bits/key; Xor8 requires ~9.84 bits/key
        assertTrue(filter.bitsPerKey() < 9.5,
                "Expected RibbonFilter < 9.5 bits/key, got " + filter.bitsPerKey());
        assertEquals(filter.slotCount(), filter.memoryBytes());
    }

    @Test
    void handlesEmptySingleDuplicatesAndUnicode() {
        RibbonFilter empty = RibbonFilter.build(List.of());
        assertEquals(0, empty.itemCount());
        assertEquals(0, empty.slotCount());
        assertEquals(0.0, empty.bitsPerKey(), 1e-12);
        assertFalse(empty.mightContain("x"));

        List<String> mixed = List.of("", "단일키", "단일키", "alpha", "🚀");
        RibbonFilter filter = RibbonFilter.build(mixed);
        assertEquals(4, filter.itemCount());
        assertTrue(filter.mightContain(""));
        assertTrue(filter.mightContain("단일키"));
        assertTrue(filter.mightContain("alpha"));
        assertTrue(filter.mightContain("🚀"));
    }

    @Test
    void supportsCustomOverheadFactor() {
        List<String> keys = new ArrayList<>(1_000);
        for (int i = 0; i < 1_000; i++) {
            keys.add("custom-" + i);
        }

        RibbonFilter tighter = RibbonFilter.build(keys, 1.05);
        RibbonFilter looser = RibbonFilter.build(keys, 1.25);

        assertTrue(tighter.memoryBytes() < looser.memoryBytes());
        for (String key : keys) {
            assertTrue(tighter.mightContain(key));
            assertTrue(looser.mightContain(key));
        }
    }

    @Test
    void rejectsInvalidArguments() {
        assertThrows(NullPointerException.class, () -> RibbonFilter.build(null));
        assertThrows(NullPointerException.class, () -> RibbonFilter.build(Arrays.asList("ok", null)));
        assertThrows(IllegalArgumentException.class, () -> RibbonFilter.build(List.of("a"), 1.0));
        assertThrows(IllegalArgumentException.class, () -> RibbonFilter.build(List.of("a"), Double.NaN));

        RibbonFilter filter = RibbonFilter.build(List.of("a"));
        assertThrows(NullPointerException.class, () -> filter.mightContain(null));
    }
}
