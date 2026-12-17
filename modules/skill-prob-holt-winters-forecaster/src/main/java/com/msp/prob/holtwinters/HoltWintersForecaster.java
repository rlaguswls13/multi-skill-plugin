package com.msp.prob.holtwinters;

/**
 * Pure Java Holt-Winters additive triple exponential smoothing forecaster.
 * Models level, trend, and periodic seasonality to forecast {@code h} steps ahead.
 */
public final class HoltWintersForecaster {

    private final double alpha;
    private final double beta;
    private final double gamma;
    private final int seasonLength;

    public HoltWintersForecaster(double alpha, double beta, double gamma, int seasonLength) {
        if (alpha <= 0 || alpha >= 1 || beta <= 0 || beta >= 1 || gamma <= 0 || gamma >= 1) {
            throw new IllegalArgumentException("alpha, beta, gamma must be in (0, 1)");
        }
        if (seasonLength < 2) {
            throw new IllegalArgumentException("seasonLength must be >= 2");
        }
        this.alpha = alpha;
        this.beta = beta;
        this.gamma = gamma;
        this.seasonLength = seasonLength;
    }

    public double[] forecast(double[] series, int horizon) {
        if (series == null || series.length < seasonLength * 2) {
            throw new IllegalArgumentException("series requires at least 2 full seasons");
        }
        if (horizon <= 0) {
            throw new IllegalArgumentException("horizon must be > 0");
        }
        int m = seasonLength;
        double level = 0.0;
        for (int i = 0; i < m; i++) level += series[i];
        level /= m;

        double trend = 0.0;
        for (int i = 0; i < m; i++) {
            trend += (series[m + i] - series[i]) / m;
        }
        trend /= m;

        double[] seasonal = new double[m];
        for (int i = 0; i < m; i++) {
            seasonal[i] = series[i] - level;
        }

        for (int t = 0; t < series.length; t++) {
            double y = series[t];
            int sIdx = t % m;
            double lastLevel = level;
            double lastSeason = seasonal[sIdx];
            level = alpha * (y - lastSeason) + (1.0 - alpha) * (lastLevel + trend);
            trend = beta * (level - lastLevel) + (1.0 - beta) * trend;
            seasonal[sIdx] = gamma * (y - level) + (1.0 - gamma) * lastSeason;
        }

        double[] forecasts = new double[horizon];
        for (int h = 1; h <= horizon; h++) {
            int sIdx = (series.length + h - 1) % m;
            forecasts[h - 1] = level + h * trend + seasonal[sIdx];
        }
        return forecasts;
    }
}
