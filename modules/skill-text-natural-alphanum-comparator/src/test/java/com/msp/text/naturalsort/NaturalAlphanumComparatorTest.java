package com.msp.text.naturalsort;

import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class NaturalAlphanumComparatorTest {

    @Test
    void sortsNumericChunksNaturally() {
        List<String> input = List.of("item10", "item2", "item1", "item20", "item3");
        assertEquals(
                List.of("item1", "item2", "item3", "item10", "item20"),
                NaturalAlphanumComparator.sort(input)
        );
    }

    @Test
    void sortsSemanticVersionsNaturally() {
        List<String> versions = List.of("v1.10.0", "v1.2.0", "v1.2.10", "v1.2.3", "v2.0.0", "v1.0.0");
        assertEquals(
                List.of("v1.0.0", "v1.2.0", "v1.2.3", "v1.2.10", "v1.10.0", "v2.0.0"),
                NaturalAlphanumComparator.sort(versions)
        );
    }

    @Test
    void handlesLeadingZerosAndHugeNumbersWithoutOverflow() {
        List<String> padded = List.of("img001.png", "img1.png", "img01.png", "img2.png");
        assertEquals(
                List.of("img1.png", "img01.png", "img001.png", "img2.png"),
                NaturalAlphanumComparator.sort(padded)
        );

        String huge1 = "id_99999999999999999999999999999";
        String huge2 = "id_100000000000000000000000000000";
        assertTrue(NaturalAlphanumComparator.caseSensitive().compare(huge1, huge2) < 0);
    }

    @Test
    void supportsCaseSensitiveAndCaseInsensitiveModes() {
        List<String> mixed = List.of("file10", "File2", "file1", "FILE3");

        List<String> insensitive = NaturalAlphanumComparator.sort(mixed, false);
        assertEquals(List.of("file1", "File2", "FILE3", "file10"), insensitive);

        List<String> sensitive = NaturalAlphanumComparator.sort(mixed, true);
        assertEquals(List.of("FILE3", "File2", "file1", "file10"), sensitive);
    }

    @Test
    void handlesNullsEmptyStringsAndRejectsNullCollection() {
        List<String> withNulls = Arrays.asList("b2", null, "", "a1");
        withNulls.sort(NaturalAlphanumComparator.caseSensitive());
        assertEquals(Arrays.asList(null, "", "a1", "b2"), withNulls);

        assertEquals(0, NaturalAlphanumComparator.caseSensitive().compare(null, null));
        assertThrows(IllegalArgumentException.class, () -> NaturalAlphanumComparator.sort(null));
    }
}
