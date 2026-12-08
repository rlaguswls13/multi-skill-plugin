package com.msp.time.errorbudget;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.time.Duration;
import java.util.Objects;
import java.util.Optional;

/**
 * Calculates SLO availability error budgets, remaining budget, multi-window burn rates
 * (Google SRE Workbook), and time-to-exhaustion estimates.
 */
public final class SloErrorBudgetCalculator {

    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);
    private static final BigDecimal NANOS_PER_SECOND = BigDecimal.valueOf(1_000_000_000L);
    private static final MathContext MC = MathContext.DECIMAL128;

    /** Google SRE Workbook fast-burn threshold (2% of 30d budget in 1h). */
    public static final double FAST_BURN_THRESHOLD = 14.4;
    /** Google SRE Workbook slow-burn threshold (5% of 30d budget in 6h). */
    public static final double SLOW_BURN_THRESHOLD = 6.0;

    private SloErrorBudgetCalculator() {
    }

    /**
     * Computes exact allowed downtime for a given SLO percentage (e.g. {@code 99.9}) over {@code window}.
     */
    public static Duration allowedDowntime(double sloTargetPercent, Duration window) {
        validateSlo(sloTargetPercent);
        validatePositiveWindow(window);

        BigDecimal errorBudgetFraction = errorBudgetFraction(sloTargetPercent);
        BigDecimal windowNanos = BigDecimal.valueOf(window.getSeconds())
                .multiply(NANOS_PER_SECOND)
                .add(BigDecimal.valueOf(window.getNano()));

        BigDecimal allowedNanos = windowNanos.multiply(errorBudgetFraction).setScale(0, RoundingMode.HALF_UP);
        BigDecimal[] divRem = allowedNanos.divideAndRemainder(NANOS_PER_SECOND);
        return Duration.ofSeconds(divRem[0].longValueExact(), divRem[1].longValueExact());
    }

    /**
     * Evaluates time-based error budget consumption and remaining budget.
     */
    public static ErrorBudgetReport evaluateTimeBased(
            double sloTargetPercent,
            Duration window,
            Duration consumedDowntime
    ) {
        Objects.requireNonNull(consumedDowntime, "consumedDowntime must not be null");
        if (consumedDowntime.isNegative()) {
            throw new IllegalArgumentException("consumedDowntime must not be negative");
        }

        Duration allowed = allowedDowntime(sloTargetPercent, window);
        boolean exhausted = consumedDowntime.compareTo(allowed) >= 0;
        Duration remaining = exhausted ? Duration.ZERO : allowed.minus(consumedDowntime);

        BigDecimal allowedNanos = toNanos(allowed);
        BigDecimal consumedNanos = toNanos(consumedDowntime);

        double consumedPercent = consumedNanos
                .multiply(HUNDRED)
                .divide(allowedNanos, 6, RoundingMode.HALF_UP)
                .doubleValue();
        double remainingPercent = BigDecimal.valueOf(100.0)
                .subtract(BigDecimal.valueOf(consumedPercent))
                .setScale(6, RoundingMode.HALF_UP)
                .doubleValue();

        return new ErrorBudgetReport(
                sloTargetPercent,
                window,
                allowed,
                consumedDowntime,
                remaining,
                consumedPercent,
                remainingPercent,
                exhausted
        );
    }

    /**
     * Calculates burn rate: {@code observedErrorRate / errorBudgetFraction}.
     * For example, SLO 99.9% (error budget 0.001) with observed error rate 0.0144 returns {@code 14.4}.
     */
    public static double calculateBurnRate(double sloTargetPercent, double observedErrorRate) {
        validateSlo(sloTargetPercent);
        if (Double.isNaN(observedErrorRate) || observedErrorRate < 0.0 || observedErrorRate > 1.0) {
            throw new IllegalArgumentException("observedErrorRate must be in [0.0, 1.0]: " + observedErrorRate);
        }
        if (observedErrorRate == 0.0) {
            return 0.0;
        }
        BigDecimal budget = errorBudgetFraction(sloTargetPercent);
        return BigDecimal.valueOf(observedErrorRate).divide(budget, MC).doubleValue();
    }

    /**
     * Calculates burn rate directly from request counts.
     */
    public static double calculateBurnRateFromCounts(
            double sloTargetPercent,
            long totalRequests,
            long failedRequests
    ) {
        if (totalRequests <= 0) {
            throw new IllegalArgumentException("totalRequests must be positive: " + totalRequests);
        }
        if (failedRequests < 0 || failedRequests > totalRequests) {
            throw new IllegalArgumentException("failedRequests must be in [0, totalRequests]: " + failedRequests);
        }
        BigDecimal observed = BigDecimal.valueOf(failedRequests)
                .divide(BigDecimal.valueOf(totalRequests), MC);
        BigDecimal budget = errorBudgetFraction(sloTargetPercent);
        validateSlo(sloTargetPercent);
        return observed.divide(budget, MC).doubleValue();
    }

    /**
     * Estimates time to exhaust a full SLO error budget at {@code burnRate}.
     * Returns {@link Optional#empty()} when {@code burnRate == 0}.
     */
    public static Optional<Duration> estimateTimeToExhaustion(Duration sloWindow, double burnRate) {
        return estimateRemainingTimeToExhaustion(sloWindow, 100.0, burnRate);
    }

    /**
     * Estimates time to exhaust the remaining percentage of an SLO error budget at {@code burnRate}.
     */
    public static Optional<Duration> estimateRemainingTimeToExhaustion(
            Duration sloWindow,
            double remainingBudgetPercent,
            double burnRate
    ) {
        validatePositiveWindow(sloWindow);
        if (Double.isNaN(burnRate) || burnRate < 0.0) {
            throw new IllegalArgumentException("burnRate must not be negative: " + burnRate);
        }
        if (remainingBudgetPercent <= 0.0) {
            return Optional.of(Duration.ZERO);
        }
        if (burnRate == 0.0) {
            return Optional.empty();
        }

        BigDecimal windowNanos = toNanos(sloWindow);
        BigDecimal remainingFraction = BigDecimal.valueOf(remainingBudgetPercent).divide(HUNDRED, MC);
        BigDecimal tteNanos = windowNanos
                .multiply(remainingFraction, MC)
                .divide(BigDecimal.valueOf(burnRate), 0, RoundingMode.HALF_UP);
        BigDecimal[] divRem = tteNanos.divideAndRemainder(NANOS_PER_SECOND);
        return Optional.of(Duration.ofSeconds(divRem[0].longValueExact(), divRem[1].longValueExact()));
    }

    /**
     * Evaluates a multi-window burn-rate alert. Alert fires iff both short-window and long-window
     * burn rates are greater than or equal to {@code threshold}.
     */
    public static MultiWindowBurnRateAlert evaluateMultiWindow(
            double sloTargetPercent,
            Duration sloWindow,
            double shortWindowErrorRate,
            double longWindowErrorRate,
            double threshold,
            BurnRateSeverity severityWhenFiring
    ) {
        validateSlo(sloTargetPercent);
        validatePositiveWindow(sloWindow);
        Objects.requireNonNull(severityWhenFiring, "severityWhenFiring must not be null");
        if (threshold <= 0.0) {
            throw new IllegalArgumentException("threshold must be positive: " + threshold);
        }

        double shortBurn = calculateBurnRate(sloTargetPercent, shortWindowErrorRate);
        double longBurn = calculateBurnRate(sloTargetPercent, longWindowErrorRate);
        boolean firing = shortBurn >= threshold && longBurn >= threshold;
        BurnRateSeverity severity = firing ? severityWhenFiring : BurnRateSeverity.OK;
        Optional<Duration> tte = estimateTimeToExhaustion(sloWindow, longBurn);

        return new MultiWindowBurnRateAlert(shortBurn, longBurn, threshold, firing, severity, tte);
    }

    /**
     * Google SRE fast-burn preset: 5m short window + 1h long window at 14.4x burn rate (CRITICAL).
     */
    public static MultiWindowBurnRateAlert evaluateFastBurn(
            double sloTargetPercent,
            Duration sloWindow,
            double shortWindow5mErrorRate,
            double longWindow1hErrorRate
    ) {
        return evaluateMultiWindow(
                sloTargetPercent,
                sloWindow,
                shortWindow5mErrorRate,
                longWindow1hErrorRate,
                FAST_BURN_THRESHOLD,
                BurnRateSeverity.CRITICAL
        );
    }

    /**
     * Google SRE slow-burn preset: 30m short window + 6h long window at 6.0x burn rate (WARNING).
     */
    public static MultiWindowBurnRateAlert evaluateSlowBurn(
            double sloTargetPercent,
            Duration sloWindow,
            double shortWindow30mErrorRate,
            double longWindow6hErrorRate
    ) {
        return evaluateMultiWindow(
                sloTargetPercent,
                sloWindow,
                shortWindow30mErrorRate,
                longWindow6hErrorRate,
                SLOW_BURN_THRESHOLD,
                BurnRateSeverity.WARNING
        );
    }

    private static BigDecimal errorBudgetFraction(double sloTargetPercent) {
        return HUNDRED.subtract(BigDecimal.valueOf(sloTargetPercent)).divide(HUNDRED, MC);
    }

    private static BigDecimal toNanos(Duration d) {
        return BigDecimal.valueOf(d.getSeconds())
                .multiply(NANOS_PER_SECOND)
                .add(BigDecimal.valueOf(d.getNano()));
    }

    private static void validateSlo(double sloTargetPercent) {
        if (Double.isNaN(sloTargetPercent) || sloTargetPercent <= 0.0 || sloTargetPercent >= 100.0) {
            throw new IllegalArgumentException("sloTargetPercent must be strictly between 0 and 100: " + sloTargetPercent);
        }
    }

    private static void validatePositiveWindow(Duration window) {
        Objects.requireNonNull(window, "window must not be null");
        if (window.isZero() || window.isNegative()) {
            throw new IllegalArgumentException("window must be positive: " + window);
        }
    }
}
