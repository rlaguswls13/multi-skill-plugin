package com.msp.fin.blackscholes;

/**
 * Pure Java 21 Black-Scholes European option pricing calculator using Abramowitz &amp; Stegun 7.1.26 erf approximation.
 */
public final class BlackScholesOptionCalculator {

    private BlackScholesOptionCalculator() {
    }

    public static double callPrice(double spot, double strike, double yearsToExpiry, double riskFreeRate, double sigma) {
        validate(spot, strike, yearsToExpiry, sigma);
        double d1 = d1(spot, strike, yearsToExpiry, riskFreeRate, sigma);
        double d2 = d1 - sigma * Math.sqrt(yearsToExpiry);
        return spot * normalCdf(d1) - strike * Math.exp(-riskFreeRate * yearsToExpiry) * normalCdf(d2);
    }

    public static double putPrice(double spot, double strike, double yearsToExpiry, double riskFreeRate, double sigma) {
        validate(spot, strike, yearsToExpiry, sigma);
        double d1 = d1(spot, strike, yearsToExpiry, riskFreeRate, sigma);
        double d2 = d1 - sigma * Math.sqrt(yearsToExpiry);
        return strike * Math.exp(-riskFreeRate * yearsToExpiry) * normalCdf(-d2) - spot * normalCdf(-d1);
    }

    public static double callDelta(double spot, double strike, double yearsToExpiry, double riskFreeRate, double sigma) {
        validate(spot, strike, yearsToExpiry, sigma);
        return normalCdf(d1(spot, strike, yearsToExpiry, riskFreeRate, sigma));
    }

    /**
     * Standard normal CDF via Abramowitz &amp; Stegun formula 7.1.26 (max error &lt; 1.5e-7).
     */
    public static double normalCdf(double x) {
        return 0.5 * (1.0 + erf(x / Math.sqrt(2.0)));
    }

    public static double erf(double x) {
        double sign = x < 0 ? -1.0 : 1.0;
        double ax = Math.abs(x);
        double t = 1.0 / (1.0 + 0.3275911 * ax);
        double poly = (((((1.061405429 * t) - 1.453152027) * t) + 1.421413741) * t - 0.284496736) * t + 0.254829592;
        double y = 1.0 - poly * t * Math.exp(-ax * ax);
        return sign * y;
    }

    private static double d1(double s, double k, double t, double r, double sigma) {
        return (Math.log(s / k) + (r + 0.5 * sigma * sigma) * t) / (sigma * Math.sqrt(t));
    }

    private static void validate(double s, double k, double t, double sigma) {
        if (s <= 0 || k <= 0 || t <= 0 || sigma <= 0) {
            throw new IllegalArgumentException("spot, strike, yearsToExpiry, and sigma must be > 0");
        }
    }
}
