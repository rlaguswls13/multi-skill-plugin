package com.msp.prob.stratified;

import org.junit.jupiter.api.Test;

import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

class StratifiedStreamSamplerTest {

    @Test
    void preservesMinorityStrataAlongsideHighVolumeStrata() {
        var sampler = new StratifiedStreamSampler<String, Integer>(3, new Random(7L));
        for (int i = 0; i < 100; i++) sampler.offer("US", i);
        sampler.offer("KR", 999);

        var result = sampler.samplesByStratum();
        assertEquals(3, result.get("US").size());
        assertEquals(1, result.get("KR").size());
        assertEquals(999, result.get("KR").get(0));
        assertEquals(100L, sampler.seenInStratum("US"));
    }

    @Test
    void returnsZeroForUnknownStratum() {
        var sampler = new StratifiedStreamSampler<String, String>(2, new Random(1L));
        assertEquals(0L, sampler.seenInStratum("NONE"));
    }

    @Test
    void rejectsInvalidCapacity() {
        assertThrows(IllegalArgumentException.class, () -> new StratifiedStreamSampler<>(0, new Random()));
    }
}
