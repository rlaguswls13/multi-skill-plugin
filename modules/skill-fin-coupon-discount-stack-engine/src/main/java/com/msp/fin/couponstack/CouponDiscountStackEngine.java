package com.msp.fin.couponstack;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

/**
 * Stackable &amp; exclusive coupon discount engine with min-order thresholds, max caps, and priority ordering (Pure Java 21).
 */
public final class CouponDiscountStackEngine {

    public enum DiscountType {
        FIXED_AMOUNT, PERCENTAGE_BPS
    }

    public record Coupon(String code, DiscountType type, long value, long minOrderAmount,
                         long maxDiscountCap, boolean stackable, int priority) {
        public Coupon {
            Objects.requireNonNull(code, "code");
            Objects.requireNonNull(type, "type");
            if (value < 0 || minOrderAmount < 0 || maxDiscountCap < 0) {
                throw new IllegalArgumentException("Coupon values must be non-negative");
            }
        }
    }

    public record AppliedCoupon(String code, long discountAmount) {
    }

    public record DiscountResult(long originalAmount, long totalDiscount, long finalAmount, List<AppliedCoupon> applied) {
    }

    private CouponDiscountStackEngine() {
    }

    public static DiscountResult apply(long orderAmount, List<Coupon> coupons) {
        if (orderAmount < 0) throw new IllegalArgumentException("orderAmount must be >= 0");
        Objects.requireNonNull(coupons, "coupons");
        List<Coupon> sorted = new ArrayList<>(coupons);
        sorted.sort(Comparator.comparingInt(Coupon::priority));

        // Filter eligible coupons based on original orderAmount
        List<Coupon> eligible = sorted.stream()
                .filter(c -> orderAmount >= c.minOrderAmount())
                .toList();

        // Find best single exclusive coupon vs stackable combination
        DiscountResult bestExclusive = null;
        for (Coupon c : eligible) {
            if (!c.stackable()) {
                long d = computeDiscount(orderAmount, c);
                DiscountResult candidate = new DiscountResult(orderAmount, d, orderAmount - d,
                        d > 0 ? List.of(new AppliedCoupon(c.code(), d)) : List.of());
                if (bestExclusive == null || candidate.totalDiscount() > bestExclusive.totalDiscount()) {
                    bestExclusive = candidate;
                }
            }
        }

        // Apply all stackable coupons in priority order
        long remaining = orderAmount;
        long stackedTotal = 0;
        List<AppliedCoupon> stackedApplied = new ArrayList<>();
        for (Coupon c : eligible) {
            if (!c.stackable()) continue;
            long d = computeDiscount(remaining, c);
            if (d > 0) {
                remaining -= d;
                stackedTotal += d;
                stackedApplied.add(new AppliedCoupon(c.code(), d));
            }
        }
        DiscountResult stacked = new DiscountResult(orderAmount, stackedTotal, remaining, List.copyOf(stackedApplied));

        if (bestExclusive != null && bestExclusive.totalDiscount() > stacked.totalDiscount()) {
            return bestExclusive;
        }
        return stacked;
    }

    private static long computeDiscount(long base, Coupon c) {
        if (base <= 0) return 0;
        long raw = switch (c.type()) {
            case FIXED_AMOUNT -> c.value();
            case PERCENTAGE_BPS -> (base * c.value()) / 10_000L;
        };
        if (c.maxDiscountCap() > 0 && raw > c.maxDiscountCap()) {
            raw = c.maxDiscountCap();
        }
        return Math.min(raw, base);
    }
}
