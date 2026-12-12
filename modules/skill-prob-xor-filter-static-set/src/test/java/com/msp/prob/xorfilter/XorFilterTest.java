package com.msp.prob.xorfilter;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class XorFilterTest {

    @Test
    void zeroFalseNegativesFor8BitAnd16BitFilters() {
        List<String> keys = new ArrayList<>(10_000);
        for (int i = 0; i < 10_000; i++) {
            keys.add("user-id-" + i);
        }

        XorFilter filter8 = XorFilter.build8(keys);
        XorFilter filter16 = XorFilter.build16(keys);

        assertEquals(10_000, filter8.itemCount());
        assertEquals(10_000, filter16.itemCount());
        assertEquals(XorFilter.FingerprintBits.BITS_8, filter8.fingerprintBits());
        assertEquals(XorFilter.FingerprintBits.BITS_16, filter16.fingerprintBits());

        for (String key : keys) {
            assertTrue(filter8.mightContain(key), "8-bit XorFilter false negative for " + key);
            assertTrue(filter16.mightContain(key), "16-bit XorFilter false negative for " + key);
        }
    }

    @Test
    void falsePositiveRateMatchesTheoreticalBounds() {
        List<String> inserted = new ArrayList<>(5_000);
        for (int i = 0; i < 5_000; i++) {
            inserted.add("present:" + i);
        }

        XorFilter filter8 = XorFilter.build(inserted);
        XorFilter filter16 = XorFilter.build16(inserted);

        int probes = 50_000;
        int fp8 = 0;
        int fp16 = 0;
        for (int i = 0; i < probes; i++) {
            String absent = "absent-probe:" + i;
            if (filter8.mightContain(absent)) {
                fp8++;
            }
            if (filter16.mightContain(absent)) {
                fp16++;
            }
        }

        double rate8 = (double) fp8 / probes;
        double rate16 = (double) fp16 / probes;
        assertTrue(rate8 > 0.001 && rate8 < 0.008, "Expected 8-bit FPR near 0.39%, got " + rate8);
        assertTrue(rate16 < 0.001, "Expected 16-bit FPR < 0.1%, got " + rate16);
    }

    @Test
    void handlesEmptySingleAndDuplicateKeys() {
        XorFilter empty = XorFilter.build(List.of());
        assertEquals(0, empty.itemCount());
        assertEquals(0, empty.slotCount());
        assertEquals(0L, empty.memoryBytes());
        assertEquals(0.0, empty.estimatedFpr(), 1e-12);
        assertFalse(empty.mightContain("anything"));

        XorFilter dedup = XorFilter.build(List.of("alpha", "alpha", "beta", "alpha"));
        assertEquals(2, dedup.itemCount());
        assertTrue(dedup.mightContain("alpha"));
        assertTrue(dedup.mightContain("beta"));
    }

    @Test
    void handlesEmptyStringAndUnicodeKeys() {
        List<String> keys = List.of("", "한글키-테스트", "🚀-rocket-key", "line1\nline2", "   ");
        XorFilter filter = XorFilter.build16(keys);
        for (String k : keys) {
            assertTrue(filter.mightContain(k));
        }
        assertFalse(filter.mightContain("없는키-테스트"));
    }

    @Test
    void reportsCompactMemoryAndTheoreticalFpr() {
        List<String> keys = new ArrayList<>(2_000);
        for (int i = 0; i < 2_000; i++) {
            keys.add("item-" + i);
        }

        XorFilter filter8 = XorFilter.build8(keys);
        XorFilter filter16 = XorFilter.build16(keys);

        assertEquals(1.0 / 256.0, filter8.estimatedFpr(), 1e-12);
        assertEquals(1.0 / 65536.0, filter16.estimatedFpr(), 1e-12);
        assertTrue(filter8.memoryBytes() < 2_600, "Expected ~2.46KB for 2000 8-bit keys, got " + filter8.memoryBytes());
        assertEquals(filter8.slotCount() * 2L, filter16.memoryBytes());
    }

    @Test
    void rejectsNullArguments() {
        assertThrows(NullPointerException.class, () -> XorFilter.build(null));
        assertThrows(NullPointerException.class, () -> XorFilter.build(Arrays.asList("a", null, "b")));
        assertThrows(NullPointerException.class, () -> XorFilter.build(List.of("a"), null));

        XorFilter filter = XorFilter.build(List.of("a"));
        assertThrows(NullPointerException.class, () -> filter.mightContain(null));
    }
}
