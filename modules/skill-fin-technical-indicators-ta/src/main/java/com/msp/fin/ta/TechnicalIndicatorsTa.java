package com.msp.fin.ta;

/**
 * Pure Java Financial Technical Analysis Indicators: SMA, EMA, RSI, and Bollinger Bands.
 */
public final class TechnicalIndicatorsTa {

    public record BollingerBand(double middle, double upper, double lower) {}

    private TechnicalIndicatorsTa() {
    }

    public static double[] sma(double[] prices, int period) {
        validateSeries(prices, period);
        double[] out = new double[prices.length - period + 1];
        double windowSum = 0.0;
        for (int i = 0; i < prices.length; i++) {
            windowSum += prices[i];
            if (i >= period) windowSum -= prices[i - period];
            if (i >= period - 1) out[i - period + 1] = windowSum / period;
        }
        return out;
    }

    public static double[] ema(double[] prices, int period) {
        validateSeries(prices, period);
        double[] out = new double[prices.length - period + 1];
        double k = 2.0 / (period + 1.0);
        double seed = 0.0;
        for (int i = 0; i < period; i++) seed += prices[i];
        double prev = seed / period;
        out[0] = prev;
        for (int i = period; i < prices.length; i++) {
            prev = (prices[i] - prev) * k + prev;
            out[i - period + 1] = prev;
        }
        return out;
    }

    public static double rsi(double[] prices, int period) {
        if (prices == null || prices.length <= period || period <= 0) {
            throw new IllegalArgumentException("prices.length must be > period > 0");
        }
        double avgGain = 0.0, avgLoss = 0.0;
        for (int i = 1; i <= period; i++) {
            double diff = prices[i] - prices[i - 1];
            if (diff > 0) avgGain += diff;
            else avgLoss -= diff;
        }
        avgGain /= period;
        avgLoss /= period;
        for (int i = period + 1; i < prices.length; i++) {
            double diff = prices[i] - prices[i - 1];
            double gain = Math.max(0.0, diff);
            double loss = Math.max(0.0, -diff);
            avgGain = (avgGain * (period - 1) + gain) / period;
            avgLoss = (avgLoss * (period - 1) + loss) / period;
        }
        if (avgLoss == 0.0) return avgGain == 0.0 ? 50.0 : 100.0;
        double rs = avgGain / avgLoss;
        return 100.0 - (100.0 / (1.0 + rs));
    }

    public static BollingerBand latestBollingerBand(double[] prices, int period, double stdDevMultiplier) {
        validateSeries(prices, period);
        int start = prices.length - period;
        double mean = 0.0;
        for (int i = start; i < prices.length; i++) mean += prices[i];
        mean /= period;
        double var = 0.0;
        for (int i = start; i < prices.length; i++) {
            double d = prices[i] - mean;
            var += d * d;
        }
        double sd = Math.sqrt(var / period);
        return new BollingerBand(mean, mean + stdDevMultiplier * sd, mean - stdDevMultiplier * sd);
    }

    private static void validateSeries(double[] prices, int period) {
        if (prices == null || period <= 0 || prices.length < period) {
            throw new IllegalArgumentException("Invalid series or period");
        }
    }
}
