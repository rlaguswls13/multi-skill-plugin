package com.msp.fin.ta;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class TechnicalIndicatorsTaTest {

    @Test
    void computesSmaAndEma() {
        double[] prices = {10, 20, 30, 40, 50};
        assertArrayEquals(new double[]{20.0, 30.0, 40.0}, TechnicalIndicatorsTa.sma(prices, 3), 1e-9);
        double[] ema = TechnicalIndicatorsTa.ema(prices, 3);
        assertEquals(3, ema.length);
        assertEquals(20.0, ema[0], 1e-9);
        assertTrue(ema[2] > ema[1]);
    }

    @Test
    void computesRsiAndBollingerBands() {
        double[] rising = {10, 11, 12, 13, 14, 15};
        assertEquals(100.0, TechnicalIndicatorsTa.rsi(rising, 4), 1e-9);

        var bb = TechnicalIndicatorsTa.latestBollingerBand(new double[]{10, 12, 14, 16}, 4, 2.0);
        assertEquals(13.0, bb.middle(), 1e-9);
        assertTrue(bb.upper() > bb.middle() && bb.lower() < bb.middle());
    }

    @Test
    void rejectsInsufficientLength() {
        assertThrows(IllegalArgumentException.class, () -> TechnicalIndicatorsTa.sma(new double[]{1, 2}, 3));
    }
}
