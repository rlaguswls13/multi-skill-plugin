package com.msp.prob.infotheory;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class EntropyGiniCalculatorTest {

    @Test
    void computesZeroImpurityForPureNode() {
        assertEquals(0.0, EntropyGiniCalculator.shannonEntropyBits(new long[]{10, 0}), 1e-12);
        assertEquals(0.0, EntropyGiniCalculator.giniImpurity(new long[]{10, 0}), 1e-12);
    }

    @Test
    void computesMaxEntropyAndGiniForBalancedBinarySplit() {
        assertEquals(1.0, EntropyGiniCalculator.shannonEntropyBits(new long[]{50, 50}), 1e-12);
        assertEquals(0.5, EntropyGiniCalculator.giniImpurity(new long[]{50, 50}), 1e-12);
    }

    @Test
    void computesInformationGainForPerfectSplit() {
        double ig = EntropyGiniCalculator.informationGainBits(
                new long[]{5, 5},
                List.of(new long[]{5, 0}, new long[]{0, 5}));
        assertEquals(1.0, ig, 1e-12);
    }
}
