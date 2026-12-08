package com.msp.prob.wilson;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class WilsonScoreRankerTest {

    @Test
    void computesExactWilsonBoundsAt95And99Confidence() {
        // 80 positives, 20 negatives (n=100, phat=0.8), z=1.959964 -> lower ~= 0.71117, upper ~= 0.86662
        WilsonInterval ci95 = WilsonScoreRanker.interval95(80, 20);
        assertEquals(0.8, ci95.observedRatio(), 1e-12);
        assertEquals(0.71117, ci95.lowerBound(), 1e-4);
        assertEquals(0.86662, ci95.upperBound(), 1e-4);
        assertEquals(100L, ci95.total());

        // 99% interval must be strictly wider than 95% interval
        WilsonInterval ci99 = WilsonScoreRanker.interval99(80, 20);
        assertTrue(ci99.lowerBound() < ci95.lowerBound());
        assertTrue(ci99.upperBound() > ci95.upperBound());
        assertTrue(ci99.width() > ci95.width());
    }

    @Test
    void ranksHighVolume95PercentAboveSmallSample100Percent() {
        List<VoteEntry<String>> items = List.of(
                new VoteEntry<>("new-perfect-2-of-2", 2, 0),
                new VoteEntry<>("proven-95-of-100", 95, 5),
                new VoteEntry<>("mid-40-of-50", 40, 10),
                new VoteEntry<>("no-votes", 0, 0)
        );

        List<RankedItem<String>> ranked = WilsonScoreRanker.rank(items, WilsonScoreRanker.Z_95);
        assertEquals("proven-95-of-100", ranked.get(0).item());
        assertEquals("mid-40-of-50", ranked.get(1).item());
        assertEquals("new-perfect-2-of-2", ranked.get(2).item());
        assertEquals("no-votes", ranked.get(3).item());
    }

    @Test
    void handlesZeroVotesAndBoundaryRatiosCleanly() {
        WilsonInterval zero = WilsonScoreRanker.interval95(0, 0);
        assertEquals(0.0, zero.lowerBound(), 1e-12);
        assertEquals(1.0, zero.upperBound(), 1e-12);
        assertEquals(0.0, zero.observedRatio(), 1e-12);

        WilsonInterval allNeg = WilsonScoreRanker.interval95(0, 50);
        assertEquals(0.0, allNeg.lowerBound(), 1e-12);
        assertTrue(allNeg.upperBound() > 0.0 && allNeg.upperBound() < 0.1);

        WilsonInterval allPos = WilsonScoreRanker.interval95(50, 0);
        assertTrue(allPos.lowerBound() > 0.9 && allPos.lowerBound() < 1.0);
        assertEquals(1.0, allPos.upperBound(), 1e-12);
    }

    @Test
    void comparatorOrdersIntervalsConsistently() {
        WilsonInterval strong = WilsonScoreRanker.interval95(90, 10);
        WilsonInterval weak = WilsonScoreRanker.interval95(9, 1);

        assertTrue(WilsonScoreRanker.intervalComparator().compare(strong, weak) < 0);
        assertTrue(WilsonScoreRanker.intervalComparator().compare(weak, strong) > 0);
        assertEquals(0, WilsonScoreRanker.intervalComparator().compare(strong, strong));
    }

    @Test
    void rejectsInvalidInputs() {
        assertThrows(IllegalArgumentException.class, () -> WilsonScoreRanker.interval95(-1, 10));
        assertThrows(IllegalArgumentException.class, () -> WilsonScoreRanker.interval95(10, -1));
        assertThrows(IllegalArgumentException.class, () -> WilsonScoreRanker.interval(10, 5, 0.0));
        assertThrows(IllegalArgumentException.class, () -> WilsonScoreRanker.interval(10, 5, Double.NaN));
        assertThrows(NullPointerException.class, () -> WilsonScoreRanker.rank(null, WilsonScoreRanker.Z_95));
    }
}
