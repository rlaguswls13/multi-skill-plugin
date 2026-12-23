package com.msp.fin.finratio;

import java.util.Objects;

/**
 * Pure Java 21 corporate financial ratio analyzer (liquidity, leverage, profitability).
 */
public final class FinancialRatioAnalyzer {

    public record Statements(double currentAssets, double currentLiabilities,
                             double totalDebt, double shareholdersEquity,
                             double revenue, double netIncome) {
    }

    public record Ratios(double currentRatio, double debtToEquity, double roe, double netProfitMargin) {
    }

    private FinancialRatioAnalyzer() {
    }

    public static Ratios analyze(Statements s) {
        Objects.requireNonNull(s, "statements must not be null");
        double currentRatio = safeDiv(s.currentAssets(), s.currentLiabilities());
        double debtToEquity = safeDiv(s.totalDebt(), s.shareholdersEquity());
        double roe = safeDiv(s.netIncome(), s.shareholdersEquity());
        double margin = safeDiv(s.netIncome(), s.revenue());
        return new Ratios(currentRatio, debtToEquity, roe, margin);
    }

    private static double safeDiv(double num, double den) {
        return den == 0.0 ? Double.NaN : num / den;
    }
}
