package com.msp.prob.zipf;

import org.junit.jupiter.api.Test;

import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

class ZipfianGeneratorTest {

    @Test
    void heavilySkewsSamplesTowardTopRanks() {
        var gen = new ZipfianGenerator(100, 1.1, new Random(42L));
        int top10 = 0;
        for (int i = 0; i < 2000; i++) {
            int idx = gen.nextIndex();
            assertTrue(idx >= 0 && idx < 100);
            if (idx < 10) top10++;
        }
        assertTrue(top10 > 1000, "Expected >50% samples in top 10%, got " + top10);
    }

    @Test
    void probabilitiesSumToOneAndDecreaseMonotonically() {
        var gen = new ZipfianGenerator(10, 1.0, new Random(1L));
        double sum = 0.0;
        for (int i = 0; i < 10; i++) {
            sum += gen.probabilityOf(i);
            if (i > 0) assertTrue(gen.probabilityOf(i) < gen.probabilityOf(i - 1));
        }
        assertEquals(1.0, sum, 1e-9);
    }

    @Test
    void rejectsInvalidParameters() {
        assertThrows(IllegalArgumentException.class, () -> new ZipfianGenerator(0, 1.0, new Random()));
        assertThrows(IllegalArgumentException.class, () -> new ZipfianGenerator(10, 0.0, new Random()));
    }
}
