package com.msp.net.srv;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

class SrvWeightedSelectorTest {

    @Test
    void alwaysPrefersLowerPriorityNumberFirst() {
        List<SrvWeightedSelector.SrvRecord> recs = List.of(
                new SrvWeightedSelector.SrvRecord(20, 100, 8080, "backup.example.com"),
                new SrvWeightedSelector.SrvRecord(10, 10, 8080, "primary.example.com")
        );
        List<SrvWeightedSelector.SrvRecord> ordered = SrvWeightedSelector.orderCandidates(recs, new Random(42));
        assertEquals("primary.example.com", ordered.get(0).target());
        assertEquals("backup.example.com", ordered.get(1).target());
    }

    @Test
    void distributesTrafficProportionallyToWeightWithinSamePriority() {
        List<SrvWeightedSelector.SrvRecord> recs = List.of(
                new SrvWeightedSelector.SrvRecord(10, 90, 443, "heavy.example.com"),
                new SrvWeightedSelector.SrvRecord(10, 10, 443, "light.example.com")
        );
        Random rng = new Random(12345L);
        int heavyCount = 0;
        for (int i = 0; i < 1000; i++) {
            if (SrvWeightedSelector.selectOne(recs, rng).orElseThrow().target().equals("heavy.example.com")) {
                heavyCount++;
            }
        }
        assertTrue(heavyCount > 800, "Expected >800 heavy picks, got " + heavyCount);
    }

    @Test
    void filtersOutRfc2782DotUnavailableMarker() {
        List<SrvWeightedSelector.SrvRecord> recs = List.of(
                new SrvWeightedSelector.SrvRecord(0, 0, 0, ".")
        );
        assertTrue(SrvWeightedSelector.selectOne(recs, new Random(1)).isEmpty());
    }

    @Test
    void handlesAllZeroWeightsDeterministicallyWithSeed() {
        List<SrvWeightedSelector.SrvRecord> recs = List.of(
                new SrvWeightedSelector.SrvRecord(10, 0, 80, "a.local"),
                new SrvWeightedSelector.SrvRecord(10, 0, 80, "b.local")
        );
        assertEquals(
                SrvWeightedSelector.orderCandidates(recs, new Random(7)),
                SrvWeightedSelector.orderCandidates(recs, new Random(7))
        );
    }

    @Test
    void rejectsOutOfRangeSrvFields() {
        assertThrows(IllegalArgumentException.class, () -> new SrvWeightedSelector.SrvRecord(-1, 10, 80, "a"));
        assertThrows(IllegalArgumentException.class, () -> new SrvWeightedSelector.SrvRecord(10, 70000, 80, "a"));
    }
}
