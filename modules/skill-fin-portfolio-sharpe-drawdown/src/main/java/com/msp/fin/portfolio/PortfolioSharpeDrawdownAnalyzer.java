package com.msp.fin.portfolio;

import java.util.Objects;

/**
 * Portfolio performance analyzer computing cumulative return, annualized volatility,
 * Sharpe ratio, and maximum drawdown (MDD) from periodic return or NAV equity curves.
 */
public final class PortfolioSharpeDrawdownAnalyzer {

    public record PerformanceReport(
            double cumulativeReturn,
            double meanPeriodicReturn,
            double periodicVolatility,
            double annualizedSharpe,
            double maxDrawdown,
            int mddPeakIndex,
            int mddTroughIndex) {}

    private PortfolioSharpeDrawdownAnalyzer() {}

    public static PerformanceReport analyzeReturns(double[] periodicReturns, double annualRiskFreeRate, int periodsPerYear) {
        Objects.requireNonNull(periodicReturns, "periodicReturns cannot be null");
        if (periodicReturns.length < 2 || periodsPerYear <= 0) {
            throw new IllegalArgumentException("Need >= 2 returns and positive periodsPerYear");
        }
        double equity = 1.0;
        double peak = 1.0;
        int peakIdx = 0;
        double maxDd = 0.0;
        int mddPeak = 0;
        int mddTrough = 0;
        double sum = 0.0;

        for (int i = 0; i < periodicReturns.length; i++) {
            double r = periodicReturns[i];
            sum += r;
            equity *= (1.0 + r);
            if (equity > peak) {
                peak = equity;
                peakIdx = i;
            }
            double dd = (peak - equity) / peak;
            if (dd > maxDd) {
                maxDd = dd;
                mddPeak = peakIdx;
                mddTrough = i;
            }
        }
        double mean = sum / periodicReturns.length;
        double ss = 0.0;
        for (double r : periodicReturns) {
            double d = r - mean;
            ss += d * d;
        }
        double std = Math.sqrt(ss / (periodicReturns.length - 1));
        double rfPerPeriod = annualRiskFreeRate / periodsPerYear;
        double sharpe = std == 0.0 ? 0.0 : ((mean - rfPerPeriod) / std) * Math.sqrt(periodsPerYear);
        return new PerformanceReport(equity - 1.0, mean, std, sharpe, maxDd, mddPeak, mddTrough);
    }

    public static double maxDrawdownFromNav(double[] navCurve) {
        Objects.requireNonNull(navCurve, "navCurve cannot be null");
        if (navCurve.length < 2) {
            throw new IllegalArgumentException("navCurve requires at least 2 points");
        }
        double peak = navCurve[0];
        double maxDd = 0.0;
        for (double v : navCurve) {
            if (v > peak) peak = v;
            if (peak > 0.0) {
                maxDd = Math.max(maxDd, (peak - v) / peak);
            }
        }
        return maxDd;
    }
}
