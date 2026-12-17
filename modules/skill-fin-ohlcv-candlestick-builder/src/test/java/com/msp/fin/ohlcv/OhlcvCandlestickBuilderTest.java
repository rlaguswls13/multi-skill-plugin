package com.msp.fin.ohlcv;

import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;

import static org.junit.jupiter.api.Assertions.*;

class OhlcvCandlestickBuilderTest {

    @Test
    void aggregatesTicksIntoMinuteCandles() {
        var builder = new OhlcvCandlestickBuilder(Duration.ofMinutes(1));
        builder.addTick(new OhlcvCandlestickBuilder.Tick(Instant.parse("2026-01-01T00:00:05Z"), 100.0, 2.0));
        builder.addTick(new OhlcvCandlestickBuilder.Tick(Instant.parse("2026-01-01T00:00:25Z"), 110.0, 3.0));
        builder.addTick(new OhlcvCandlestickBuilder.Tick(Instant.parse("2026-01-01T00:00:45Z"), 95.0, 1.0));
        builder.addTick(new OhlcvCandlestickBuilder.Tick(Instant.parse("2026-01-01T00:00:55Z"), 105.0, 4.0));
        builder.addTick(new OhlcvCandlestickBuilder.Tick(Instant.parse("2026-01-01T00:01:10Z"), 106.0, 5.0));

        var candles = builder.buildCandles();
        assertEquals(2, candles.size());
        var c0 = candles.get(0);
        assertEquals(100.0, c0.open(), 1e-9);
        assertEquals(110.0, c0.high(), 1e-9);
        assertEquals(95.0, c0.low(), 1e-9);
        assertEquals(105.0, c0.close(), 1e-9);
        assertEquals(10.0, c0.volume(), 1e-9);
        assertEquals(4, c0.tradeCount());
    }

    @Test
    void returnsEmptyWhenNoTicks() {
        assertTrue(new OhlcvCandlestickBuilder(Duration.ofSeconds(10)).buildCandles().isEmpty());
    }

    @Test
    void rejectsNonPositiveInterval() {
        assertThrows(IllegalArgumentException.class, () -> new OhlcvCandlestickBuilder(Duration.ZERO));
    }
}
