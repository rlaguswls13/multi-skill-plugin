package com.msp.fin.interest;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.util.Objects;

/**
 * Pure Java 21 {@link BigDecimal} calculator for simple interest, discrete &amp; continuous
 * compound interest, Effective Annual Rate (EAR), and future value with periodic contributions.
 */
public final class CompoundInterestCalculator {

    private static final MathContext MC = MathContext.DECIMAL128;
    private static final int EAR_DEFAULT_SCALE = 8;

    private CompoundInterestCalculator() {
    }

    /**
     * Calculates simple interest: {@code FV = P * (1 + r * t)}.
     */
    public static InterestResult simpleInterest(
            BigDecimal principal,
            BigDecimal annualRate,
            BigDecimal years,
            int scale,
            RoundingMode roundingMode
    ) {
        validateCommon(principal, annualRate, years, scale, roundingMode);

        BigDecimal interest = principal
                .multiply(annualRate, MC)
                .multiply(years, MC)
                .setScale(scale, roundingMode);
        BigDecimal scaledPrincipal = principal.setScale(scale, roundingMode);
        BigDecimal futureValue = scaledPrincipal.add(interest);
        BigDecimal ear = annualRate.setScale(EAR_DEFAULT_SCALE, roundingMode);

        return new InterestResult(
                scaledPrincipal,
                BigDecimal.ZERO.setScale(scale, roundingMode),
                interest,
                futureValue,
                annualRate,
                ear,
                years,
                null
        );
    }

    /**
     * Calculates compound interest for discrete frequencies ({@code P * (1 + r/n)^(n*t)})
     * or continuous compounding ({@code P * e^(r*t)}).
     */
    public static InterestResult compoundInterest(
            BigDecimal principal,
            BigDecimal annualRate,
            BigDecimal years,
            CompoundingFrequency frequency,
            int scale,
            RoundingMode roundingMode
    ) {
        validateCommon(principal, annualRate, years, scale, roundingMode);
        Objects.requireNonNull(frequency, "frequency must not be null");

        BigDecimal growthFactor;
        if (annualRate.compareTo(BigDecimal.ZERO) == 0 || years.compareTo(BigDecimal.ZERO) == 0) {
            growthFactor = BigDecimal.ONE;
        } else if (frequency == CompoundingFrequency.CONTINUOUS) {
            growthFactor = exp(annualRate.multiply(years, MC));
        } else {
            BigDecimal n = BigDecimal.valueOf(frequency.periodsPerYear());
            BigDecimal ratePerPeriod = annualRate.divide(n, MC);
            BigDecimal base = BigDecimal.ONE.add(ratePerPeriod, MC);
            BigDecimal totalPeriods = n.multiply(years, MC);
            growthFactor = pow(base, totalPeriods);
        }

        BigDecimal scaledPrincipal = principal.setScale(scale, roundingMode);
        BigDecimal futureValue = principal.multiply(growthFactor, MC).setScale(scale, roundingMode);
        BigDecimal totalInterest = futureValue.subtract(scaledPrincipal);
        BigDecimal ear = effectiveAnnualRate(annualRate, frequency, EAR_DEFAULT_SCALE, roundingMode);

        return new InterestResult(
                scaledPrincipal,
                BigDecimal.ZERO.setScale(scale, roundingMode),
                totalInterest,
                futureValue,
                annualRate,
                ear,
                years,
                frequency
        );
    }

    /**
     * Calculates Effective Annual Rate (EAR):
     * <ul>
     *     <li>Discrete: {@code (1 + r/n)^n - 1}</li>
     *     <li>Continuous: {@code e^r - 1}</li>
     * </ul>
     */
    public static BigDecimal effectiveAnnualRate(
            BigDecimal nominalAnnualRate,
            CompoundingFrequency frequency,
            int scale,
            RoundingMode roundingMode
    ) {
        Objects.requireNonNull(nominalAnnualRate, "nominalAnnualRate must not be null");
        Objects.requireNonNull(frequency, "frequency must not be null");
        Objects.requireNonNull(roundingMode, "roundingMode must not be null");
        if (scale < 0) {
            throw new IllegalArgumentException("scale must be >= 0");
        }
        if (nominalAnnualRate.compareTo(BigDecimal.ZERO) == 0) {
            return BigDecimal.ZERO.setScale(scale, roundingMode);
        }

        BigDecimal ear;
        if (frequency == CompoundingFrequency.CONTINUOUS) {
            ear = exp(nominalAnnualRate).subtract(BigDecimal.ONE, MC);
        } else {
            int n = frequency.periodsPerYear();
            BigDecimal base = BigDecimal.ONE.add(nominalAnnualRate.divide(BigDecimal.valueOf(n), MC), MC);
            ear = base.pow(n, MC).subtract(BigDecimal.ONE, MC);
        }
        return ear.setScale(scale, roundingMode);
    }

    /**
     * Calculates future value of an initial principal plus regular periodic contributions.
     * Supports both ordinary annuity (end of period) and annuity due (beginning of period).
     */
    public static InterestResult futureValueWithContributions(
            BigDecimal initialPrincipal,
            BigDecimal periodicContribution,
            BigDecimal annualRate,
            int totalYears,
            CompoundingFrequency frequency,
            boolean contributionAtBeginning,
            int scale,
            RoundingMode roundingMode
    ) {
        Objects.requireNonNull(initialPrincipal, "initialPrincipal must not be null");
        Objects.requireNonNull(periodicContribution, "periodicContribution must not be null");
        Objects.requireNonNull(annualRate, "annualRate must not be null");
        Objects.requireNonNull(frequency, "frequency must not be null");
        Objects.requireNonNull(roundingMode, "roundingMode must not be null");
        if (initialPrincipal.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("initialPrincipal must be >= 0");
        }
        if (periodicContribution.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("periodicContribution must be >= 0");
        }
        if (totalYears < 0) {
            throw new IllegalArgumentException("totalYears must be >= 0");
        }
        if (frequency == CompoundingFrequency.CONTINUOUS) {
            throw new IllegalArgumentException("Periodic contributions require a discrete CompoundingFrequency");
        }
        if (scale < 0) {
            throw new IllegalArgumentException("scale must be >= 0");
        }

        int n = frequency.periodsPerYear();
        int totalPeriods = n * totalYears;
        BigDecimal totalContributionsRaw = periodicContribution.multiply(BigDecimal.valueOf(totalPeriods), MC);

        BigDecimal futureValueRaw;
        if (totalPeriods == 0) {
            futureValueRaw = initialPrincipal;
        } else if (annualRate.compareTo(BigDecimal.ZERO) == 0) {
            futureValueRaw = initialPrincipal.add(totalContributionsRaw, MC);
        } else {
            BigDecimal ratePerPeriod = annualRate.divide(BigDecimal.valueOf(n), MC);
            BigDecimal onePlusR = BigDecimal.ONE.add(ratePerPeriod, MC);
            BigDecimal compoundFactor = onePlusR.pow(totalPeriods, MC);

            BigDecimal principalFv = initialPrincipal.multiply(compoundFactor, MC);
            BigDecimal annuityFactor = compoundFactor.subtract(BigDecimal.ONE, MC)
                    .divide(ratePerPeriod, MC);
            if (contributionAtBeginning) {
                annuityFactor = annuityFactor.multiply(onePlusR, MC);
            }
            BigDecimal contributionsFv = periodicContribution.multiply(annuityFactor, MC);
            futureValueRaw = principalFv.add(contributionsFv, MC);
        }

        BigDecimal scaledPrincipal = initialPrincipal.setScale(scale, roundingMode);
        BigDecimal scaledContributions = totalContributionsRaw.setScale(scale, roundingMode);
        BigDecimal futureValue = futureValueRaw.setScale(scale, roundingMode);
        BigDecimal totalInterest = futureValue.subtract(scaledPrincipal).subtract(scaledContributions);
        BigDecimal ear = effectiveAnnualRate(annualRate, frequency, EAR_DEFAULT_SCALE, roundingMode);

        return new InterestResult(
                scaledPrincipal,
                scaledContributions,
                totalInterest,
                futureValue,
                annualRate,
                ear,
                BigDecimal.valueOf(totalYears),
                frequency
        );
    }

    private static void validateCommon(
            BigDecimal principal,
            BigDecimal annualRate,
            BigDecimal years,
            int scale,
            RoundingMode roundingMode
    ) {
        Objects.requireNonNull(principal, "principal must not be null");
        Objects.requireNonNull(annualRate, "annualRate must not be null");
        Objects.requireNonNull(years, "years must not be null");
        Objects.requireNonNull(roundingMode, "roundingMode must not be null");
        if (principal.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("principal must be >= 0");
        }
        if (years.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("years must be >= 0");
        }
        if (scale < 0) {
            throw new IllegalArgumentException("scale must be >= 0");
        }
    }

    /**
     * Deterministic {@link BigDecimal} power {@code base^exponent} using exact integer exponentiation
     * when {@code exponent} is a non-negative integer, or {@code exp(exponent * ln(base))} otherwise.
     */
    static BigDecimal pow(BigDecimal base, BigDecimal exponent) {
        if (base.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Compounding base (1 + r/n) must be > 0");
        }
        BigDecimal stripped = exponent.stripTrailingZeros();
        if (stripped.scale() <= 0) {
            try {
                int intExp = stripped.intValueExact();
                if (intExp >= 0) {
                    return base.pow(intExp, MC);
                }
            } catch (ArithmeticException ignored) {
                // Fall through to general exp(y * ln(x))
            }
        }
        return exp(exponent.multiply(ln(base), MC));
    }

    /**
     * High-precision {@code e^x} via argument halving (|x| <= 0.25) and Taylor series.
     */
    static BigDecimal exp(BigDecimal x) {
        if (x.compareTo(BigDecimal.ZERO) == 0) {
            return BigDecimal.ONE;
        }
        boolean negative = x.signum() < 0;
        BigDecimal absX = negative ? x.negate() : x;

        int halvings = 0;
        BigDecimal threshold = new BigDecimal("0.25");
        BigDecimal reduced = absX;
        BigDecimal two = BigDecimal.valueOf(2);
        while (reduced.compareTo(threshold) > 0) {
            reduced = reduced.divide(two, MC);
            halvings++;
        }

        BigDecimal sum = BigDecimal.ONE;
        BigDecimal term = BigDecimal.ONE;
        BigDecimal tolerance = new BigDecimal("1E-33");
        for (int k = 1; k <= 100; k++) {
            term = term.multiply(reduced, MC).divide(BigDecimal.valueOf(k), MC);
            sum = sum.add(term, MC);
            if (term.abs().compareTo(tolerance) < 0) {
                break;
            }
        }

        for (int i = 0; i < halvings; i++) {
            sum = sum.multiply(sum, MC);
        }
        return negative ? BigDecimal.ONE.divide(sum, MC) : sum;
    }

    /**
     * High-precision natural logarithm {@code ln(x)} for {@code x > 0} using {@code atanh} series
     * with square-root range reduction so convergence is rapid and deterministic.
     */
    static BigDecimal ln(BigDecimal x) {
        if (x.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("ln(x) requires x > 0");
        }
        if (x.compareTo(BigDecimal.ONE) == 0) {
            return BigDecimal.ZERO;
        }

        int reductions = 0;
        BigDecimal reduced = x;
        BigDecimal upper = new BigDecimal("1.25");
        BigDecimal lower = new BigDecimal("0.8");
        while (reduced.compareTo(upper) > 0 || reduced.compareTo(lower) < 0) {
            reduced = reduced.sqrt(MC);
            reductions++;
        }

        // ln(reduced) = 2 * (y + y^3/3 + y^5/5 + ...) where y = (reduced - 1) / (reduced + 1)
        BigDecimal y = reduced.subtract(BigDecimal.ONE, MC)
                .divide(reduced.add(BigDecimal.ONE, MC), MC);
        BigDecimal y2 = y.multiply(y, MC);
        BigDecimal term = y;
        BigDecimal sum = y;
        BigDecimal tolerance = new BigDecimal("1E-33");
        for (int k = 3; k <= 201; k += 2) {
            term = term.multiply(y2, MC);
            BigDecimal delta = term.divide(BigDecimal.valueOf(k), MC);
            sum = sum.add(delta, MC);
            if (delta.abs().compareTo(tolerance) < 0) {
                break;
            }
        }

        BigDecimal result = sum.multiply(BigDecimal.valueOf(2), MC);
        BigDecimal scaleFactor = BigDecimal.valueOf(2).pow(reductions, MC);
        return result.multiply(scaleFactor, MC);
    }
}
