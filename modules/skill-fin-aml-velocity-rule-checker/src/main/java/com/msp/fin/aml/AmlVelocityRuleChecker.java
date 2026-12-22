package com.msp.fin.aml;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Anti-Money Laundering (AML) transaction monitoring rule engine detecting CTR high-value
 * single transfers, structuring/smurfing (repeated transfers just under reporting threshold),
 * and cumulative rolling-window velocity breaches.
 */
public final class AmlVelocityRuleChecker {

    public enum AlertCode { CTR_SINGLE_HIGH_VALUE, STRUCTURING_SMURFING, CUMULATIVE_WINDOW_BREACH }

    public record Transfer(String accountId, long amountMinor, Instant timestamp) {
        public Transfer {
            Objects.requireNonNull(accountId, "accountId cannot be null");
            Objects.requireNonNull(timestamp, "timestamp cannot be null");
            if (amountMinor <= 0) throw new IllegalArgumentException("amountMinor must be positive");
        }
    }

    public record Policy(long ctrThreshold, long windowCumulativeLimit, Duration window, int minStructuringCount) {}

    public record AmlResult(boolean flagged, List<AlertCode> alerts, long windowTotal, int windowCount) {}

    private AmlVelocityRuleChecker() {}

    public static AmlResult evaluate(Transfer candidate, List<Transfer> history, Policy policy) {
        Objects.requireNonNull(candidate, "candidate cannot be null");
        Objects.requireNonNull(history, "history cannot be null");
        Objects.requireNonNull(policy, "policy cannot be null");

        Instant cutoff = candidate.timestamp().minus(policy.window());
        long sum = candidate.amountMinor();
        int count = 1;
        long smurfLow = (long) (policy.ctrThreshold() * 0.70);
        int smurfCount = (candidate.amountMinor() >= smurfLow && candidate.amountMinor() < policy.ctrThreshold()) ? 1 : 0;

        for (Transfer tx : history) {
            if (tx.accountId().equals(candidate.accountId())
                    && !tx.timestamp().isBefore(cutoff)
                    && !tx.timestamp().isAfter(candidate.timestamp())) {
                sum += tx.amountMinor();
                count++;
                if (tx.amountMinor() >= smurfLow && tx.amountMinor() < policy.ctrThreshold()) {
                    smurfCount++;
                }
            }
        }

        List<AlertCode> alerts = new ArrayList<>();
        if (candidate.amountMinor() >= policy.ctrThreshold()) {
            alerts.add(AlertCode.CTR_SINGLE_HIGH_VALUE);
        }
        if (smurfCount >= policy.minStructuringCount() && sum >= policy.ctrThreshold()) {
            alerts.add(AlertCode.STRUCTURING_SMURFING);
        }
        if (sum >= policy.windowCumulativeLimit()) {
            alerts.add(AlertCode.CUMULATIVE_WINDOW_BREACH);
        }
        return new AmlResult(!alerts.isEmpty(), List.copyOf(alerts), sum, count);
    }
}
