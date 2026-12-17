package com.msp.val.kanon;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class KAnonymityGeneralizerTest {

    @Test
    void generalizesNumericBucketsAndZipPrefixes() {
        assertEquals("30-39", KAnonymityGeneralizer.bucketNumeric(34, 10));
        assertEquals("062**", KAnonymityGeneralizer.maskSuffix("06236", 3));
    }

    @Test
    void verifiesAndSuppressesSubKClasses() {
        var rows = List.of(
                Map.of("age", "30-39", "zip", "062**"),
                Map.of("age", "30-39", "zip", "062**"),
                Map.of("age", "50-59", "zip", "480**")
        );
        var qis = List.of("age", "zip");
        assertFalse(KAnonymityGeneralizer.satisfiesKAnonymity(rows, qis, 2));

        var sanitized = KAnonymityGeneralizer.suppressUnderK(rows, qis, 2);
        assertEquals(2, sanitized.size());
        assertTrue(KAnonymityGeneralizer.satisfiesKAnonymity(sanitized, qis, 2));
    }

    @Test
    void rejectsNonPositiveBucketOrK() {
        assertThrows(IllegalArgumentException.class, () -> KAnonymityGeneralizer.bucketNumeric(10, 0));
        assertThrows(IllegalArgumentException.class, () -> KAnonymityGeneralizer.satisfiesKAnonymity(List.of(), List.of("a"), 0));
    }
}
