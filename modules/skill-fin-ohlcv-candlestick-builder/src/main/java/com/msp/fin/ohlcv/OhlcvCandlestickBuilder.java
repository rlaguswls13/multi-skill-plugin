package com.msp.fin.ohlcv;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;

/**
 * Pure Java Tick-to-OHLCV Candlestick bar aggregator.
 */
public final class OhlcvCandlestickBuilder {

    public record Tick(Instant timestamp, double price, double volume) {}

    public record Candle(Instant bucketStart, double open, double high, double low, double close, double volume, int tradeCount) {}

    private static final class MutableBar {
        final Instant bucketStart;
        final double open;
        double high;
        double low;
        double close;
        double volume;
        int count;

        MutableBar(Instant bucketStart, double price, double volume) {
            this.bucketStart = bucketStart;
            this.open = price;
            this.high = price;
            this.low = price;
            this.close = price;
            this.volume = volume;
            this.count = 1;
        }

        void add(double price, double vol) {
            if (price > high) high = price;
            if (price < low) low = price;
            close = price;
            volume += vol;
            count++;
        }

        Candle toCandle() {
            return new Candle(bucketStart, open, high, low, close, volume, count);
        }
    }

    private final long intervalMillis;
    private final Map<Long, MutableBar> bars = new TreeMap<>();

    public OhlcvCandlestickBuilder(Duration interval) {
        Objects.requireNonNull(interval, "interval");
        if (interval.isZero() || interval.isNegative()) throw new IllegalArgumentException("interval must be > 0");
        this.intervalMillis = interval.toMillis();
    }

    public void addTick(Tick tick) {
        Objects.requireNonNull(tick, "tick");
        if (tick.volume() < 0) throw new IllegalArgumentException("volume must be >= 0");
        long epochMs = tick.timestamp().toEpochMilli();
        long bucketMs = Math.floorDiv(epochMs, intervalMillis) * intervalMillis;
        MutableBar bar = bars.get(bucketMs);
        if (bar == null) {
            bars.put(bucketMs, new MutableBar(Instant.ofEpochMilli(bucketMs), tick.price(), tick.volume()));
        } else {
            bar.add(tick.price(), tick.volume());
        }
    }

    public List<Candle> buildCandles() {
        return bars.values().stream().map(MutableBar::toCandle).toList();
    }
}
