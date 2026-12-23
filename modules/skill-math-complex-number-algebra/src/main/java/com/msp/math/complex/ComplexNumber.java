package com.msp.math.complex;

/**
 * Immutable complex number with Cartesian & polar arithmetic and Euler's formula support.
 */
public record ComplexNumber(double re, double im) {

    public static final ComplexNumber ZERO = new ComplexNumber(0.0, 0.0);
    public static final ComplexNumber ONE = new ComplexNumber(1.0, 0.0);
    public static final ComplexNumber I = new ComplexNumber(0.0, 1.0);

    public static ComplexNumber of(double re, double im) {
        return new ComplexNumber(re, im);
    }

    public static ComplexNumber fromPolar(double radius, double thetaRad) {
        if (radius < 0.0) {
            throw new IllegalArgumentException("radius must be >= 0");
        }
        return new ComplexNumber(radius * Math.cos(thetaRad), radius * Math.sin(thetaRad));
    }

    public static ComplexNumber euler(double thetaRad) {
        return new ComplexNumber(Math.cos(thetaRad), Math.sin(thetaRad));
    }

    public ComplexNumber add(ComplexNumber other) {
        return new ComplexNumber(re + other.re, im + other.im);
    }

    public ComplexNumber subtract(ComplexNumber other) {
        return new ComplexNumber(re - other.re, im - other.im);
    }

    public ComplexNumber multiply(ComplexNumber other) {
        return new ComplexNumber(re * other.re - im * other.im, re * other.im + im * other.re);
    }

    public ComplexNumber divide(ComplexNumber other) {
        double denom = other.re * other.re + other.im * other.im;
        if (denom == 0.0) {
            throw new ArithmeticException("Division by zero complex number");
        }
        return new ComplexNumber(
                (re * other.re + im * other.im) / denom,
                (im * other.re - re * other.im) / denom);
    }

    public ComplexNumber conjugate() {
        return new ComplexNumber(re, -im);
    }

    public double abs() {
        return Math.hypot(re, im);
    }

    public double arg() {
        return Math.atan2(im, re);
    }

    public ComplexNumber pow(double exponent) {
        double r = abs();
        double theta = arg();
        return fromPolar(Math.pow(r, exponent), theta * exponent);
    }

    public ComplexNumber sqrt() {
        return pow(0.5);
    }
}
