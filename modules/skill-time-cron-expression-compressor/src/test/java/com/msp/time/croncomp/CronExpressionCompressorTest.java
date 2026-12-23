package com.msp.time.croncomp;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class CronExpressionCompressorTest {

    @Test
    void compressesStepAndRangeFields() {
        assertEquals("*/15", CronExpressionCompressor.compressField(List.of(0, 15, 30, 45), 0, 59));
        assertEquals("1-5", CronExpressionCompressor.compressField(List.of(1, 2, 3, 4, 5), 0, 6));
        assertEquals("*", CronExpressionCompressor.compressField(List.of(0, 1, 2, 3, 4, 5, 6), 0, 6));
    }

    @Test
    void compressesFullFiveFieldCronExpression() {
        String compressed = CronExpressionCompressor.compressCron5("0,15,30,45 9,10,11,12 * * 1,2,3,4,5");
        assertEquals("*/15 9-12 * * 1-5", compressed);
    }

    @Test
    void rejectsOutOfBoundsValues() {
        assertThrows(IllegalArgumentException.class, () -> CronExpressionCompressor.compressField(List.of(60), 0, 59));
    }
}
