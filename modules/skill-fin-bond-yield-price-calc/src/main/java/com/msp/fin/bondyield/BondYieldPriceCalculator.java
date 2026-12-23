package com.msp.fin.bondyield;

/**
 * Pure Java 21 fixed-rate bond pricing, Macaulay duration, and yield-to-maturity (YTM) solver.
 */
public final class BondYieldPriceCalculator {

    private BondYieldPriceCalculator() {
    }

    public static double price(double faceValue, double annualCouponRate, double annualYtm, int years, int freq) {
        if (faceValue <= 0 || years <= 0 || freq <= 0) {
            throw new IllegalArgumentException("faceValue, years, and freq must be > 0");
        }
        int n = years * freq;
        double c = (faceValue * annualCouponRate) / freq;
        double r = annualYtm / freq;
        double pv = 0.0;
        for (int t = 1; t <= n; t++) {
            pv += c / Math.pow(1.0 + r, t);
        }
        pv += faceValue / Math.pow(1.0 + r, n);
        return pv;
    }

    public static double yieldToMaturity(double faceValue, double annualCouponRate, double marketPrice, int years, int freq) {
        if (marketPrice <= 0) {
            throw new IllegalArgumentException("marketPrice must be > 0");
        }
        double low = -0.5;
        double high = 5.0;
        for (int i = 0; i < 120; i++) {
            double mid = 0.5 * (low + high);
            double p = price(faceValue, annualCouponRate, mid, years, freq);
            if (Math.abs(p - marketPrice) < 1e-10) {
                return mid;
            }
            if (p > marketPrice) {
                low = mid;
            } else {
                high = mid;
            }
        }
        return 0.5 * (low + high);
    }

    public static double macaulayDuration(double faceValue, double annualCouponRate, double annualYtm, int years, int freq) {
        double p = price(faceValue, annualCouponRate, annualYtm, years, freq);
        int n = years * freq;
        double c = (faceValue * annualCouponRate) / freq;
        double r = annualYtm / freq;
        double weighted = 0.0;
        for (int t = 1; t <= n; t++) {
            double cf = (t == n) ? (c + faceValue) : c;
            weighted += (t / (double) freq) * (cf / Math.pow(1.0 + r, t));
        }
        return weighted / p;
    }
}
