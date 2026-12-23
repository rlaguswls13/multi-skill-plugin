package com.msp.fin.dunning;

import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class DunningRetrySchedulerTest {

    @Test
    void schedulesRetriesAndCancelsAfterExhaustion() {
        var sched = new DunningRetryScheduler(List.of(Duration.ofDays(1), Duration.ofDays(3)));
        Instant t0 = Instant.parse("2026-01-01T00:00:00Z");

        var d1 = sched.onPaymentFailed(0, t0);
        assertEquals(DunningRetryScheduler.NextAction.RETRY_SCHEDULED, d1.action());
        assertEquals(t0.plus(Duration.ofDays(1)), d1.nextRetryAt().orElseThrow());
        assertFalse(d1.sendReminderNotice());

        var d2 = sched.onPaymentFailed(1, t0);
        assertEquals(DunningRetryScheduler.NextAction.RETRY_SCHEDULED, d2.action());
        assertTrue(d2.sendReminderNotice());

        var d3 = sched.onPaymentFailed(2, t0);
        assertEquals(DunningRetryScheduler.NextAction.CANCEL_SUBSCRIPTION, d3.action());
        assertTrue(d3.nextRetryAt().isEmpty());
    }

    @Test
    void standardSaasHasFourRetries() {
        Instant t0 = Instant.parse("2026-01-01T00:00:00Z");
        var d = DunningRetryScheduler.standardSaas().onPaymentFailed(3, t0);
        assertEquals(DunningRetryScheduler.NextAction.RETRY_SCHEDULED, d.action());
        assertEquals(DunningRetryScheduler.NextAction.CANCEL_SUBSCRIPTION,
                DunningRetryScheduler.standardSaas().onPaymentFailed(4, t0).action());
    }

    @Test
    void rejectsEmptySchedule() {
        assertThrows(IllegalArgumentException.class, () -> new DunningRetryScheduler(List.of()));
    }
}
