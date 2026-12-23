package com.msp.math.bigtrans;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.util.Objects;

/**
 * Arbitrary-precision {@link BigDecimal} transcendental math utilities: {@code sqrt}, {@code exp},
 * {@code ln}, and {@code pow} using pure Java standard library arithmetic.
 */
public final class BigDecimalTranscendental {

    private static final BigDecimal TWO = BigDecimal.valueOf(2);

    private BigDecimalTranscendental() {
    }

    public static BigDecimal sqrt(BigDecimal x, MathContext mc) {
        Objects.requireNonNull(x, "x must not be null");
        Objects.requireNonNull(mc, "mc must not be null");
        if (x.signum() < 0) {
            throw new IllegalArgumentException("sqrt requires non-negative value");
        }
        return x.sqrt(mc);
    }

    public static BigDecimal exp(BigDecimal x, MathContext mc) {
        Objects.requireNonNull(x, "x must not be null");
        Objects.requireNonNull(mc, "mc must not be null");
        if (x.signum() == 0) {
            return BigDecimal.ONE.round(mc);
        }
        MathContext work = new MathContext(mc.getPrecision() + 10, RoundingMode.HALF_EVEN);
        // Argument reduction: exp(x) = exp(x / 2^k)^(2^k) until |x / 2^k| <= 0.5
        int k = 0;
        BigDecimal reduced = x;
        BigDecimal half = new BigDecimal("0.5");
        while (reduced.abs().compareTo(half) > 0) {
            reduced = reduced.divide(TWO, work);
            k++;
        }
        BigDecimal sum = BigDecimal.ONE;
        BigDecimal term = BigDecimal.ONE;
        BigDecimal eps = BigDecimal.ONE.scaleByPowerOfTen(-(work.getPrecision()));
        for (int n = 1; n <= 10_000; n++) {
            term = term.multiply(reduced, work).divide(BigDecimal.valueOf(n), work);
            sum = sum.add(term, work);
            if (term.abs().compareTo(eps) <= 0) {
                break;
            }
        }
        for (int i = 0; i < k; i++) {
            sum = sum.multiply(sum, work);
        }
        return sum.round(mc);
    }

    public static BigDecimal ln(BigDecimal x, MathContext mc) {
        Objects.requireNonNull(x, "x must not be null");
        Objects.requireNonNull(mc, "mc must not be null");
        if (x.signum() <= 0) {
            throw new IllegalArgumentException("ln requires strictly positive value");
        }
        if (x.compareTo(BigDecimal.ONE) == 0) {
            return BigDecimal.ZERO;
        }
        MathContext work = new MathContext(mc.getPrecision() + 10, RoundingMode.HALF_EVEN);
        // Range reduction using repeated sqrt until x is close to 1
        int k = 0;
        BigDecimal r = x;
        BigDecimal upper = new BigDecimal("1.1");
        BigDecimal lower = new BigDecimal("0.9");
        while (r.compareTo(upper) > 0 || r.compareTo(lower) < 0) {
            r = r.sqrt(work);
            k++;
        }
        // ln(r) = 2 * (y + y^3/3 + y^5/5 + ...), y = (r - 1) / (r + 1)
        BigDecimal y = r.subtract(BigDecimal.ONE, work).divide(r.add(BigDecimal.ONE, work), work);
        BigDecimal y2 = y.multiply(y, work);
        BigDecimal sum = y;
        BigDecimal term = y;
        BigDecimal eps = BigDecimal.ONE.scaleByPowerOfTen(-(work.getPrecision()));
        for (int n = 3; n <= 10_000; n += 2) {
            term = term.multiply(y2, work);
            BigDecimal addend = term.divide(BigDecimal.valueOf(n), work);
            sum = sum.add(addend, work);
            if (addend.abs().compareTo(eps) <= 0) {
                break;
            }
        }
        BigDecimal result = sum.multiply(TWO, work).multiply(TWO.pow(k), work);
        return result.round(mc);
    }

    public static BigDecimal pow(BigDecimal base, BigDecimal exponent, MathContext mc) {
        Objects.requireNonNull(base, "base must not be null");
        Objects.requireNonNull(exponent, "exponent must not be null");
        Objects.requireNonNull(mc, "mc must not be null");
        if (base.signum() <= 0) {
            throw new IllegalArgumentException("pow requires strictly positive base");
        }
        MathContext work = new MathContext(mc.getPrecision() + 8, RoundingMode.HALF_EVEN);
        return exp(exponent.multiply(ln(base, work), work), work).round(mc);
    }
}
