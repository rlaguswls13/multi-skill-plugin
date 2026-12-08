package com.msp.math.rational;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.math.RoundingMode;
import java.util.Objects;

/**
 * Immutable arbitrary-precision exact rational number ({@code numerator / denominator})
 * backed by {@link BigInteger}, automatically reduced to lowest terms by GCD with normalized sign
 * (denominator is always strictly positive, and {@code 0} is normalized to {@code 0/1}).
 */
public final class Rational implements Comparable<Rational> {

    public static final Rational ZERO = new Rational(BigInteger.ZERO, BigInteger.ONE);
    public static final Rational ONE = new Rational(BigInteger.ONE, BigInteger.ONE);
    public static final Rational NEG_ONE = new Rational(BigInteger.ONE.negate(), BigInteger.ONE);

    private final BigInteger numerator;
    private final BigInteger denominator;

    private Rational(BigInteger numerator, BigInteger denominator) {
        this.numerator = numerator;
        this.denominator = denominator;
    }

    /**
     * Creates a normalized rational from {@code long} numerator and denominator.
     */
    public static Rational of(long numerator, long denominator) {
        return of(BigInteger.valueOf(numerator), BigInteger.valueOf(denominator));
    }

    /**
     * Creates a rational representing an exact integer value.
     */
    public static Rational of(long value) {
        return of(BigInteger.valueOf(value), BigInteger.ONE);
    }

    /**
     * Creates a rational representing an exact {@link BigInteger} value.
     */
    public static Rational of(BigInteger value) {
        return of(value, BigInteger.ONE);
    }

    /**
     * Creates a normalized rational from arbitrary-precision {@link BigInteger} numerator and denominator.
     *
     * @throws ArithmeticException if {@code denominator} is zero
     */
    public static Rational of(BigInteger numerator, BigInteger denominator) {
        Objects.requireNonNull(numerator, "Numerator must not be null");
        Objects.requireNonNull(denominator, "Denominator must not be null");
        if (denominator.signum() == 0) {
            throw new ArithmeticException("Denominator cannot be zero");
        }
        if (numerator.signum() == 0) {
            return ZERO;
        }
        if (denominator.signum() < 0) {
            numerator = numerator.negate();
            denominator = denominator.negate();
        }
        BigInteger gcd = numerator.abs().gcd(denominator);
        if (!gcd.equals(BigInteger.ONE)) {
            numerator = numerator.divide(gcd);
            denominator = denominator.divide(gcd);
        }
        if (denominator.equals(BigInteger.ONE)) {
            if (numerator.equals(BigInteger.ONE)) {
                return ONE;
            }
            if (numerator.equals(BigInteger.ONE.negate())) {
                return NEG_ONE;
            }
        }
        return new Rational(numerator, denominator);
    }

    /**
     * Parses a rational string such as {@code "3/4"}, {@code "-6/8"}, {@code "3 / -4"}, or {@code "42"}.
     *
     * @param text string representation
     * @return normalized {@link Rational}
     * @throws IllegalArgumentException if the string is null, blank, or syntactically invalid
     * @throws ArithmeticException      if the parsed denominator is zero
     */
    public static Rational parse(String text) {
        if (text == null || text.isBlank()) {
            throw new IllegalArgumentException("Rational string must not be null or blank");
        }
        String trimmed = text.trim();
        int slashIdx = trimmed.indexOf('/');
        try {
            if (slashIdx < 0) {
                return of(new BigInteger(trimmed), BigInteger.ONE);
            }
            if (trimmed.indexOf('/', slashIdx + 1) >= 0) {
                throw new IllegalArgumentException("Invalid rational format (multiple '/'): " + text);
            }
            String numPart = trimmed.substring(0, slashIdx).trim();
            String denPart = trimmed.substring(slashIdx + 1).trim();
            if (numPart.isEmpty() || denPart.isEmpty()) {
                throw new IllegalArgumentException("Invalid rational format: " + text);
            }
            return of(new BigInteger(numPart), new BigInteger(denPart));
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Invalid rational number: " + text, e);
        }
    }

    public BigInteger numerator() {
        return numerator;
    }

    public BigInteger denominator() {
        return denominator;
    }

    public Rational add(Rational other) {
        Objects.requireNonNull(other, "Operand must not be null");
        if (this.isZero()) {
            return other;
        }
        if (other.isZero()) {
            return this;
        }
        BigInteger num = this.numerator.multiply(other.denominator)
                .add(other.numerator.multiply(this.denominator));
        BigInteger den = this.denominator.multiply(other.denominator);
        return of(num, den);
    }

    public Rational subtract(Rational other) {
        Objects.requireNonNull(other, "Operand must not be null");
        if (other.isZero()) {
            return this;
        }
        BigInteger num = this.numerator.multiply(other.denominator)
                .subtract(other.numerator.multiply(this.denominator));
        BigInteger den = this.denominator.multiply(other.denominator);
        return of(num, den);
    }

    public Rational multiply(Rational other) {
        Objects.requireNonNull(other, "Operand must not be null");
        if (this.isZero() || other.isZero()) {
            return ZERO;
        }
        return of(
                this.numerator.multiply(other.numerator),
                this.denominator.multiply(other.denominator));
    }

    public Rational divide(Rational other) {
        Objects.requireNonNull(other, "Divisor must not be null");
        if (other.isZero()) {
            throw new ArithmeticException("Division by zero");
        }
        return of(
                this.numerator.multiply(other.denominator),
                this.denominator.multiply(other.numerator));
    }

    public Rational negate() {
        return isZero() ? ZERO : new Rational(numerator.negate(), denominator);
    }

    public Rational abs() {
        return numerator.signum() < 0 ? negate() : this;
    }

    public Rational reciprocal() {
        if (isZero()) {
            throw new ArithmeticException("Zero has no reciprocal");
        }
        return of(denominator, numerator);
    }

    public Rational pow(int exponent) {
        if (exponent == 0) {
            return ONE;
        }
        if (exponent < 0) {
            if (isZero()) {
                throw new ArithmeticException("Zero cannot be raised to a negative power");
            }
            int absExp = Math.abs(exponent);
            return of(denominator.pow(absExp), numerator.pow(absExp));
        }
        return of(numerator.pow(exponent), denominator.pow(exponent));
    }

    public int signum() {
        return numerator.signum();
    }

    public boolean isZero() {
        return numerator.signum() == 0;
    }

    public boolean isPositive() {
        return numerator.signum() > 0;
    }

    public boolean isNegative() {
        return numerator.signum() < 0;
    }

    public boolean isInteger() {
        return denominator.equals(BigInteger.ONE);
    }

    /**
     * Converts this exact fraction to a {@link BigDecimal} with the requested scale and rounding mode.
     */
    public BigDecimal toBigDecimal(int scale, RoundingMode roundingMode) {
        Objects.requireNonNull(roundingMode, "RoundingMode must not be null");
        return new BigDecimal(numerator).divide(new BigDecimal(denominator), scale, roundingMode);
    }

    /**
     * Returns a {@code double} approximation of this rational number.
     */
    public double doubleValue() {
        return toBigDecimal(18, RoundingMode.HALF_EVEN).doubleValue();
    }

    @Override
    public int compareTo(Rational other) {
        Objects.requireNonNull(other, "Comparison target must not be null");
        BigInteger lhs = this.numerator.multiply(other.denominator);
        BigInteger rhs = other.numerator.multiply(this.denominator);
        return lhs.compareTo(rhs);
    }

    @Override
    public boolean equals(Object obj) {
        if (this == obj) {
            return true;
        }
        if (!(obj instanceof Rational other)) {
            return false;
        }
        return numerator.equals(other.numerator) && denominator.equals(other.denominator);
    }

    @Override
    public int hashCode() {
        return Objects.hash(numerator, denominator);
    }

    @Override
    public String toString() {
        return isInteger() ? numerator.toString() : numerator + "/" + denominator;
    }
}
