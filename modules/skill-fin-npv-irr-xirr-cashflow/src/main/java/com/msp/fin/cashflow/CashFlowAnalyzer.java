package com.msp.fin.cashflow;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.DoubleUnaryOperator;

/**
 * Pure Java 21 financial cash flow analyzer providing NPV, XNPV, periodic IRR, dated XIRR,
 * Modified IRR (MIRR), and Payback Period calculations.
 *
 * <p>IRR and XIRR use Newton-Raphson iteration with automatic bisection fallback to guarantee
 * robust convergence across edge cases (including negative returns and steep cash flows).
 */
public final class CashFlowAnalyzer {

    private static final MathContext MC = MathContext.DECIMAL128;
    private static final double TOLERANCE = 1e-12;
    private static final int MAX_NEWTON_ITERATIONS = 100;
    private static final int MAX_BISECTION_ITERATIONS = 200;
    private static final double MIN_RATE = -0.999999;

    private CashFlowAnalyzer() {
    }

    /**
     * Calculates Net Present Value (NPV) for periodic cash flows starting at period {@code t = 0}:
     * {@code sum_{t=0}^{n-1} CF_t / (1 + discountRate)^t}.
     */
    public static BigDecimal npv(
            BigDecimal discountRate,
            List<BigDecimal> cashFlows,
            int scale,
            RoundingMode roundingMode
    ) {
        Objects.requireNonNull(discountRate, "discountRate must not be null");
        Objects.requireNonNull(cashFlows, "cashFlows must not be null");
        Objects.requireNonNull(roundingMode, "roundingMode must not be null");
        if (cashFlows.isEmpty()) {
            throw new IllegalArgumentException("cashFlows must not be empty");
        }
        if (discountRate.compareTo(BigDecimal.valueOf(-1)) <= 0) {
            throw new IllegalArgumentException("discountRate must be > -1");
        }
        if (scale < 0) {
            throw new IllegalArgumentException("scale must be >= 0");
        }

        BigDecimal onePlusR = BigDecimal.ONE.add(discountRate, MC);
        BigDecimal factor = BigDecimal.ONE;
        BigDecimal total = BigDecimal.ZERO;

        for (int t = 0; t < cashFlows.size(); t++) {
            BigDecimal cf = Objects.requireNonNull(cashFlows.get(t), "cashFlow element must not be null");
            if (t == 0) {
                total = total.add(cf, MC);
            } else {
                factor = factor.multiply(onePlusR, MC);
                total = total.add(cf.divide(factor, MC), MC);
            }
        }
        return total.setScale(scale, roundingMode);
    }

    /**
     * Calculates periodic Internal Rate of Return (IRR) where {@code NPV(r) == 0}.
     */
    public static BigDecimal irr(List<BigDecimal> cashFlows, int scale, RoundingMode roundingMode) {
        Objects.requireNonNull(cashFlows, "cashFlows must not be null");
        Objects.requireNonNull(roundingMode, "roundingMode must not be null");
        if (cashFlows.size() < 2) {
            throw new IllegalArgumentException("IRR requires at least 2 cash flows");
        }
        if (scale < 0) {
            throw new IllegalArgumentException("scale must be >= 0");
        }

        double[] cfs = new double[cashFlows.size()];
        boolean hasPositive = false;
        boolean hasNegative = false;
        for (int i = 0; i < cashFlows.size(); i++) {
            BigDecimal v = Objects.requireNonNull(cashFlows.get(i), "cashFlow element must not be null");
            cfs[i] = v.doubleValue();
            if (cfs[i] > 0) hasPositive = true;
            if (cfs[i] < 0) hasNegative = true;
        }
        if (!hasPositive || !hasNegative) {
            throw new IllegalArgumentException("IRR requires at least one positive and one negative cash flow");
        }

        DoubleUnaryOperator f = r -> {
            double sum = 0.0;
            double base = 1.0 + r;
            double denom = 1.0;
            for (int t = 0; t < cfs.length; t++) {
                if (t > 0) denom *= base;
                sum += cfs[t] / denom;
            }
            return sum;
        };

        DoubleUnaryOperator df = r -> {
            double sum = 0.0;
            double base = 1.0 + r;
            double denom = base;
            for (int t = 1; t < cfs.length; t++) {
                denom *= base;
                sum += -t * cfs[t] / denom;
            }
            return sum;
        };

        double solved = solveRate(f, df, 0.1);
        return BigDecimal.valueOf(solved).setScale(scale, roundingMode);
    }

    /**
     * Calculates dated Net Present Value (XNPV) using actual/365 day-count convention:
     * {@code sum CF_i / (1 + annualRate)^((date_i - date_0) / 365.0)}.
     */
    public static BigDecimal xnpv(
            BigDecimal annualRate,
            List<DatedCashFlow> cashFlows,
            int scale,
            RoundingMode roundingMode
    ) {
        Objects.requireNonNull(annualRate, "annualRate must not be null");
        Objects.requireNonNull(cashFlows, "cashFlows must not be null");
        Objects.requireNonNull(roundingMode, "roundingMode must not be null");
        if (cashFlows.isEmpty()) {
            throw new IllegalArgumentException("cashFlows must not be empty");
        }
        if (annualRate.compareTo(BigDecimal.valueOf(-1)) <= 0) {
            throw new IllegalArgumentException("annualRate must be > -1");
        }
        if (scale < 0) {
            throw new IllegalArgumentException("scale must be >= 0");
        }

        List<DatedCashFlow> sorted = cashFlows.stream()
                .sorted(Comparator.comparing(DatedCashFlow::date))
                .toList();
        LocalDate baseDate = sorted.get(0).date();
        double base = 1.0 + annualRate.doubleValue();

        double total = 0.0;
        for (DatedCashFlow cf : sorted) {
            double years = ChronoUnit.DAYS.between(baseDate, cf.date()) / 365.0;
            total += cf.amount().doubleValue() / Math.pow(base, years);
        }
        return BigDecimal.valueOf(total).setScale(scale, roundingMode);
    }

    /**
     * Calculates dated Internal Rate of Return (XIRR) where {@code XNPV(r) == 0}.
     */
    public static BigDecimal xirr(List<DatedCashFlow> cashFlows, int scale, RoundingMode roundingMode) {
        Objects.requireNonNull(cashFlows, "cashFlows must not be null");
        Objects.requireNonNull(roundingMode, "roundingMode must not be null");
        if (cashFlows.size() < 2) {
            throw new IllegalArgumentException("XIRR requires at least 2 dated cash flows");
        }
        if (scale < 0) {
            throw new IllegalArgumentException("scale must be >= 0");
        }

        List<DatedCashFlow> sorted = cashFlows.stream()
                .sorted(Comparator.comparing(DatedCashFlow::date))
                .toList();
        LocalDate baseDate = sorted.get(0).date();

        double[] amounts = new double[sorted.size()];
        double[] yearFractions = new double[sorted.size()];
        boolean hasPositive = false;
        boolean hasNegative = false;
        boolean hasDistinctDates = false;
        for (int i = 0; i < sorted.size(); i++) {
            amounts[i] = sorted.get(i).amount().doubleValue();
            yearFractions[i] = ChronoUnit.DAYS.between(baseDate, sorted.get(i).date()) / 365.0;
            if (amounts[i] > 0) hasPositive = true;
            if (amounts[i] < 0) hasNegative = true;
            if (yearFractions[i] > 0.0) hasDistinctDates = true;
        }
        if (!hasPositive || !hasNegative) {
            throw new IllegalArgumentException("XIRR requires at least one positive and one negative cash flow");
        }
        if (!hasDistinctDates) {
            throw new IllegalArgumentException("XIRR requires cash flows on at least two distinct dates");
        }

        DoubleUnaryOperator f = r -> {
            double sum = 0.0;
            double base = 1.0 + r;
            for (int i = 0; i < amounts.length; i++) {
                sum += amounts[i] / Math.pow(base, yearFractions[i]);
            }
            return sum;
        };

        DoubleUnaryOperator df = r -> {
            double sum = 0.0;
            double base = 1.0 + r;
            for (int i = 0; i < amounts.length; i++) {
                double t = yearFractions[i];
                if (t != 0.0) {
                    sum += -t * amounts[i] / Math.pow(base, t + 1.0);
                }
            }
            return sum;
        };

        double solved = solveRate(f, df, 0.1);
        return BigDecimal.valueOf(solved).setScale(scale, roundingMode);
    }

    /**
     * Calculates Modified Internal Rate of Return (MIRR):
     * {@code ((FV(positive CFs, reinvestRate)) / (-PV(negative CFs, financeRate)))^(1 / (n - 1)) - 1}.
     */
    public static BigDecimal mirr(
            List<BigDecimal> cashFlows,
            BigDecimal financeRate,
            BigDecimal reinvestRate,
            int scale,
            RoundingMode roundingMode
    ) {
        Objects.requireNonNull(cashFlows, "cashFlows must not be null");
        Objects.requireNonNull(financeRate, "financeRate must not be null");
        Objects.requireNonNull(reinvestRate, "reinvestRate must not be null");
        Objects.requireNonNull(roundingMode, "roundingMode must not be null");
        if (cashFlows.size() < 2) {
            throw new IllegalArgumentException("MIRR requires at least 2 cash flows");
        }
        if (scale < 0) {
            throw new IllegalArgumentException("scale must be >= 0");
        }

        int n = cashFlows.size();
        double fRate = financeRate.doubleValue();
        double rRate = reinvestRate.doubleValue();
        double pvNeg = 0.0;
        double fvPos = 0.0;

        for (int t = 0; t < n; t++) {
            double cf = Objects.requireNonNull(cashFlows.get(t)).doubleValue();
            if (cf < 0) {
                pvNeg += cf / Math.pow(1.0 + fRate, t);
            } else if (cf > 0) {
                fvPos += cf * Math.pow(1.0 + rRate, (n - 1) - t);
            }
        }
        if (pvNeg == 0.0 || fvPos == 0.0) {
            throw new IllegalArgumentException("MIRR requires at least one positive and one negative cash flow");
        }

        double mirr = Math.pow(fvPos / (-pvNeg), 1.0 / (n - 1)) - 1.0;
        return BigDecimal.valueOf(mirr).setScale(scale, roundingMode);
    }

    /**
     * Calculates undiscounted payback period (fractional period at which cumulative cash flow reaches zero).
     * Returns {@link Optional#empty()} if cumulative cash flow never becomes non-negative.
     */
    public static Optional<BigDecimal> paybackPeriod(
            List<BigDecimal> cashFlows,
            int scale,
            RoundingMode roundingMode
    ) {
        Objects.requireNonNull(cashFlows, "cashFlows must not be null");
        Objects.requireNonNull(roundingMode, "roundingMode must not be null");
        if (cashFlows.isEmpty()) {
            throw new IllegalArgumentException("cashFlows must not be empty");
        }
        if (scale < 0) {
            throw new IllegalArgumentException("scale must be >= 0");
        }

        BigDecimal cumulative = BigDecimal.ZERO;
        for (int t = 0; t < cashFlows.size(); t++) {
            BigDecimal cf = Objects.requireNonNull(cashFlows.get(t));
            BigDecimal prev = cumulative;
            cumulative = cumulative.add(cf, MC);
            if (cumulative.compareTo(BigDecimal.ZERO) >= 0) {
                if (t == 0) {
                    return Optional.of(BigDecimal.ZERO.setScale(scale, roundingMode));
                }
                if (cf.compareTo(BigDecimal.ZERO) == 0) {
                    return Optional.of(BigDecimal.valueOf(t).setScale(scale, roundingMode));
                }
                BigDecimal fraction = prev.negate().divide(cf, MC);
                BigDecimal period = BigDecimal.valueOf(t - 1).add(fraction, MC);
                return Optional.of(period.setScale(scale, roundingMode));
            }
        }
        return Optional.empty();
    }

    private static double solveRate(DoubleUnaryOperator f, DoubleUnaryOperator df, double initialGuess) {
        // 1. Try Newton-Raphson first
        double r = initialGuess;
        for (int i = 0; i < MAX_NEWTON_ITERATIONS; i++) {
            double val = f.applyAsDouble(r);
            if (!Double.isFinite(val)) {
                break;
            }
            if (Math.abs(val) < TOLERANCE) {
                return r;
            }
            double deriv = df.applyAsDouble(r);
            if (!Double.isFinite(deriv) || Math.abs(deriv) < 1e-15) {
                break;
            }
            double next = r - val / deriv;
            if (!Double.isFinite(next) || next <= MIN_RATE) {
                break;
            }
            if (Math.abs(next - r) < TOLERANCE && Math.abs(f.applyAsDouble(next)) < 1e-8) {
                return next;
            }
            r = next;
        }

        // 2. Bisection fallback across progressive brackets
        double[] grid = {-0.9999, -0.9, -0.5, -0.2, 0.0, 0.1, 0.5, 1.0, 5.0, 20.0, 100.0, 1000.0};
        for (int i = 0; i < grid.length - 1; i++) {
            double lo = grid[i];
            double hi = grid[i + 1];
            double fLo = f.applyAsDouble(lo);
            double fHi = f.applyAsDouble(hi);
            if (!Double.isFinite(fLo) || !Double.isFinite(fHi)) {
                continue;
            }
            if (Math.abs(fLo) < TOLERANCE) return lo;
            if (Math.abs(fHi) < TOLERANCE) return hi;
            if (Math.signum(fLo) != Math.signum(fHi)) {
                return bisect(f, lo, hi, fLo);
            }
        }
        throw new ArithmeticException("Unable to converge to an IRR/XIRR root for the given cash flows");
    }

    private static double bisect(DoubleUnaryOperator f, double lo, double hi, double fLo) {
        double a = lo;
        double b = hi;
        double fa = fLo;
        for (int i = 0; i < MAX_BISECTION_ITERATIONS; i++) {
            double mid = 0.5 * (a + b);
            double fMid = f.applyAsDouble(mid);
            if (Math.abs(fMid) < TOLERANCE || Math.abs(b - a) < TOLERANCE) {
                return mid;
            }
            if (Math.signum(fa) == Math.signum(fMid)) {
                a = mid;
                fa = fMid;
            } else {
                b = mid;
            }
        }
        return 0.5 * (a + b);
    }
}
