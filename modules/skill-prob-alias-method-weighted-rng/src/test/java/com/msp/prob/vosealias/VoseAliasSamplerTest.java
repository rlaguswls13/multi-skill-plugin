package com.msp.prob.vosealias;

import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class VoseAliasSamplerTest {

    @Test
    void convergesToTargetWeightDistributionOverLargeSample() {
        List<String> variants = List.of("control", "canary-v1", "canary-v2", "holdout");
        double[] weights = {50.0, 25.0, 20.0, 5.0};
        VoseAliasSampler<String> sampler = VoseAliasSampler.of(variants, weights, 42L);

        int trials = 200_000;
        int[] counts = new int[variants.size()];
        for (int i = 0; i < trials; i++) {
            counts[sampler.sampleIndex()]++;
        }

        for (int i = 0; i < variants.size(); i++) {
            double observed = (double) counts[i] / trials;
            double expected = sampler.normalizedProbability(i);
            assertEquals(expected, observed, 0.005,
                    "Frequency for " + variants.get(i) + " diverged from target probability");
        }
    }

    @Test
    void sameSeedProducesIdenticalDeterministicSequence() {
        List<String> items = List.of("A", "B", "C", "D");
        double[] weights = {1.0, 2.0, 3.0, 4.0};

        VoseAliasSampler<String> s1 = VoseAliasSampler.of(items, weights, 12345L);
        VoseAliasSampler<String> s2 = VoseAliasSampler.of(items, weights, 12345L);

        assertEquals(s1.sampleMany(50), s2.sampleMany(50));
    }

    @Test
    void zeroWeightItemsAreNeverSampled() {
        Map<String, Double> map = new LinkedHashMap<>();
        map.put("active-a", 3.0);
        map.put("disabled-zero", 0.0);
        map.put("active-b", 1.0);

        VoseAliasSampler<String> sampler = VoseAliasSampler.fromMap(map, 99L);
        for (int i = 0; i < 10_000; i++) {
            assertNotEquals("disabled-zero", sampler.sample());
        }
        assertEquals(0.0, sampler.normalizedProbability(1), 1e-12);
    }

    @Test
    void supportsSingleElementAndEmptySampleMany() {
        VoseAliasSampler<String> single = VoseAliasSampler.of(List.of("only"), new double[]{7.5}, 1L);
        assertEquals(1, single.size());
        assertEquals("only", single.sample());
        assertEquals(1.0, single.normalizedProbability(0), 1e-12);
        assertEquals(List.of(), single.sampleMany(0));
    }

    @Test
    void rejectsInvalidArguments() {
        assertThrows(IllegalArgumentException.class, () -> VoseAliasSampler.of(List.of(), new double[0]));
        assertThrows(IllegalArgumentException.class, () -> VoseAliasSampler.of(List.of("A", "B"), new double[]{1.0}));
        assertThrows(IllegalArgumentException.class, () -> VoseAliasSampler.of(List.of("A", "B"), new double[]{1.0, -0.5}));
        assertThrows(IllegalArgumentException.class, () -> VoseAliasSampler.of(List.of("A", "B"), new double[]{0.0, 0.0}));
        assertThrows(IllegalArgumentException.class, () -> VoseAliasSampler.of(List.of("A"), new double[]{Double.NaN}));
        assertThrows(IllegalArgumentException.class, () -> VoseAliasSampler.of(List.of("A"), new double[]{1.0}).sampleMany(-1));
    }
}
