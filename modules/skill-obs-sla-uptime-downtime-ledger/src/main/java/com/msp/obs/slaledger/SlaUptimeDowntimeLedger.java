package com.msp.obs.slaledger;

import java.time.Duration;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

/**
 * Computes SLA availability percentage, cumulative uptime/downtime durations, outage incident count,
 * and remaining SLA error budget from timestamped health probe records.
 */
public final class SlaUptimeDowntimeLedger {

    public record ProbeEvent(Instant timestamp, boolean up) {
        public ProbeEvent {
            Objects.requireNonNull(timestamp, "timestamp cannot be null");
        }
    }

    public record SlaSummary(
            Duration totalObserved,
            Duration uptime,
            Duration downtime,
            double availabilityPercent,
            int outageIncidents,
            Duration remainingErrorBudget,
            boolean slaMet) {}

    private SlaUptimeDowntimeLedger() {}

    public static SlaSummary evaluate(List<ProbeEvent> events, Instant windowEnd, double targetSlaPercent) {
        Objects.requireNonNull(events, "events cannot be null");
        Objects.requireNonNull(windowEnd, "windowEnd cannot be null");
        if (events.isEmpty()) {
            throw new IllegalArgumentException("events cannot be empty");
        }
        if (targetSlaPercent <= 0.0 || targetSlaPercent > 100.0) {
            throw new IllegalArgumentException("targetSlaPercent must be in (0, 100]");
        }
        List<ProbeEvent> sorted = events.stream()
                .sorted(Comparator.comparing(ProbeEvent::timestamp))
                .toList();

        long upMillis = 0L;
        long downMillis = 0L;
        int incidents = 0;
        boolean prevUp = true;

        for (int i = 0; i < sorted.size(); i++) {
            ProbeEvent cur = sorted.get(i);
            Instant nextTs = (i + 1 < sorted.size()) ? sorted.get(i + 1).timestamp() : windowEnd;
            long delta = Math.max(0L, Duration.between(cur.timestamp(), nextTs).toMillis());
            if (cur.up()) {
                upMillis += delta;
            } else {
                downMillis += delta;
                if (prevUp) {
                    incidents++;
                }
            }
            prevUp = cur.up();
        }
        long totalMillis = upMillis + downMillis;
        double availability = totalMillis == 0 ? 100.0 : (upMillis * 100.0) / totalMillis;
        long allowedDownMillis = Math.round(totalMillis * (100.0 - targetSlaPercent) / 100.0);
        Duration remainingBudget = Duration.ofMillis(allowedDownMillis - downMillis);
        return new SlaSummary(
                Duration.ofMillis(totalMillis),
                Duration.ofMillis(upMillis),
                Duration.ofMillis(downMillis),
                availability,
                incidents,
                remainingBudget,
                availability >= targetSlaPercent);
    }
}
