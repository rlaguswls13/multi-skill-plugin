package com.msp.obs.slaledger;

import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class SlaUptimeDowntimeLedgerTest {

    @Test
    void computesUptimeDowntimeAndErrorBudgetCorrectly() {
        Instant t0 = Instant.parse("2026-01-01T00:00:00Z");
        var events = List.of(
                new SlaUptimeDowntimeLedger.ProbeEvent(t0, true),
                new SlaUptimeDowntimeLedger.ProbeEvent(t0.plus(Duration.ofMinutes(50)), false),
                new SlaUptimeDowntimeLedger.ProbeEvent(t0.plus(Duration.ofMinutes(55)), true));
        var summary = SlaUptimeDowntimeLedger.evaluate(events, t0.plus(Duration.ofMinutes(100)), 99.0);

        assertEquals(Duration.ofMinutes(95), summary.uptime());
        assertEquals(Duration.ofMinutes(5), summary.downtime());
        assertEquals(95.0, summary.availabilityPercent(), 1e-6);
        assertEquals(1, summary.outageIncidents());
        assertFalse(summary.slaMet());
        assertTrue(summary.remainingErrorBudget().isNegative());
    }

    @Test
    void meetsSlaWhenAlwaysUp() {
        Instant t0 = Instant.parse("2026-01-01T00:00:00Z");
        var summary = SlaUptimeDowntimeLedger.evaluate(
                List.of(new SlaUptimeDowntimeLedger.ProbeEvent(t0, true)),
                t0.plus(Duration.ofHours(24)), 99.9);
        assertEquals(100.0, summary.availabilityPercent(), 1e-6);
        assertTrue(summary.slaMet());
        assertEquals(0, summary.outageIncidents());
    }

    @Test
    void rejectsEmptyEventsOrInvalidTarget() {
        Instant now = Instant.now();
        assertThrows(IllegalArgumentException.class, () -> SlaUptimeDowntimeLedger.evaluate(List.of(), now, 99.9));
        assertThrows(IllegalArgumentException.class, () -> SlaUptimeDowntimeLedger.evaluate(
                List.of(new SlaUptimeDowntimeLedger.ProbeEvent(now, true)), now, 105.0));
    }
}
