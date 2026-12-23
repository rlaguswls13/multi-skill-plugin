package com.msp.conc.maglev;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MaglevConsistentHasherTest {

    @Test
    void providesDeterministicLookupAndMinimalDisruptionOnNodeRemoval() {
        var before = new MaglevConsistentHasher(List.of("b1", "b2", "b3", "b4"), 65537);
        var after = new MaglevConsistentHasher(List.of("b1", "b2", "b3"), 65537);

        int preserved = 0;
        int total = 1000;
        for (int i = 0; i < total; i++) {
            String k = "req-" + i;
            assertEquals(before.lookup(k), before.lookup(k));
            if (before.lookup(k).equals(after.lookup(k))) {
                preserved++;
            }
        }
        // Removing 1 of 4 nodes should preserve ~75% of mappings
        assertTrue(preserved > 650, "Expected >65% preserved, got " + preserved);
    }

    @Test
    void distributesKeysEvenlyAcrossBackends() {
        var hasher = new MaglevConsistentHasher(List.of("n1", "n2", "n3"), 997);
        int c1 = 0, c2 = 0, c3 = 0;
        for (int i = 0; i < 900; i++) {
            switch (hasher.lookup("key-" + i)) {
                case "n1" -> c1++;
                case "n2" -> c2++;
                default -> c3++;
            }
        }
        assertTrue(c1 > 200 && c2 > 200 && c3 > 200);
    }

    @Test
    void rejectsNonPrimeTableSize() {
        assertThrows(IllegalArgumentException.class, () -> new MaglevConsistentHasher(List.of("a", "b"), 100));
    }
}
