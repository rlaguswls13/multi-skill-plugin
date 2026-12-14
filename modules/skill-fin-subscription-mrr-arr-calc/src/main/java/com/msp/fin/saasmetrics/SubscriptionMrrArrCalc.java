package com.msp.fin.saasmetrics;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.Objects;

/**
 * Normalizes SaaS subscription plans (monthly, quarterly, annual) into Monthly Recurring Revenue (MRR),
 * Annual Recurring Revenue (ARR), Net Dollar Retention (NDR), and Gross Revenue Churn.
 */
public final class SubscriptionMrrArrCalc {

    public enum BillingCycle {
        MONTHLY(1), QUARTERLY(3), SEMI_ANNUAL(6), ANNUAL(12);
        private final int months;
        BillingCycle(int months) { this.months = months; }
        public int months() { return months; }
    }

    public record Subscription(String customerId, BigDecimal cycleAmount, BillingCycle cycle, boolean active) {
        public Subscription {
            Objects.requireNonNull(customerId, "customerId");
            Objects.requireNonNull(cycleAmount, "cycleAmount");
            Objects.requireNonNull(cycle, "cycle");
        }

        public BigDecimal monthlyAmount() {
            return active ? cycleAmount.divide(BigDecimal.valueOf(cycle.months()), 4, RoundingMode.HALF_EVEN) : BigDecimal.ZERO;
        }
    }

    public record SaasSnapshot(BigDecimal mrr, BigDecimal arr, int activeSubscriptions) {}

    private SubscriptionMrrArrCalc() {}

    public static SaasSnapshot calculate(List<Subscription> subscriptions) {
        Objects.requireNonNull(subscriptions, "subscriptions");
        BigDecimal mrr = BigDecimal.ZERO;
        int active = 0;
        for (Subscription s : subscriptions) {
            if (s.active()) {
                mrr = mrr.add(s.monthlyAmount());
                active++;
            }
        }
        BigDecimal roundedMrr = mrr.setScale(2, RoundingMode.HALF_EVEN);
        BigDecimal arr = mrr.multiply(BigDecimal.valueOf(12)).setScale(2, RoundingMode.HALF_EVEN);
        return new SaasSnapshot(roundedMrr, arr, active);
    }

    public static BigDecimal netDollarRetentionRatio(
            BigDecimal startingMrr, BigDecimal expansionMrr, BigDecimal contractionMrr, BigDecimal churnMrr) {
        if (startingMrr.signum() <= 0) throw new IllegalArgumentException("startingMrr must be positive");
        BigDecimal ending = startingMrr.add(expansionMrr).subtract(contractionMrr).subtract(churnMrr);
        return ending.divide(startingMrr, 4, RoundingMode.HALF_EVEN);
    }
}
