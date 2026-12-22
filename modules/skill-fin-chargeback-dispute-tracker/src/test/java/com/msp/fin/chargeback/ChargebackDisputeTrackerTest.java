package com.msp.fin.chargeback;

import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class ChargebackDisputeTrackerTest {

    @Test
    void transitionsOpenedToEvidenceSubmittedToWon() {
        Instant now = Instant.parse("2026-01-01T00:00:00Z");
        var tracker = new ChargebackDisputeTracker(Clock.fixed(now, ZoneOffset.UTC));
        tracker.open("dp-1", "ord-1", 50_000, "10.4", now.plusSeconds(3600));

        var sub = tracker.submitEvidence("dp-1", List.of("receipt.pdf", "tracking.png"));
        assertEquals(ChargebackDisputeTracker.State.EVIDENCE_SUBMITTED, sub.state());
        assertEquals(2, sub.evidenceRefs().size());

        var won = tracker.resolve("dp-1", true);
        assertEquals(ChargebackDisputeTracker.State.WON, won.state());
    }

    @Test
    void marksExpiredWhenEvidenceSubmittedAfterDeadline() {
        Instant now = Instant.parse("2026-01-10T00:00:00Z");
        var tracker = new ChargebackDisputeTracker(Clock.fixed(now, ZoneOffset.UTC));
        tracker.open("dp-2", "ord-2", 10_000, "13.1", now.minusSeconds(60));

        assertThrows(IllegalStateException.class, () -> tracker.submitEvidence("dp-2", List.of("doc.pdf")));
        assertEquals(ChargebackDisputeTracker.State.EXPIRED, tracker.get("dp-2").state());
    }

    @Test
    void preventsDoubleResolveOrDuplicateId() {
        Instant now = Instant.parse("2026-01-01T00:00:00Z");
        var tracker = new ChargebackDisputeTracker(Clock.fixed(now, ZoneOffset.UTC));
        tracker.open("dp-3", "ord-3", 1000, "10.1", now.plusSeconds(100));
        assertThrows(IllegalStateException.class, () -> tracker.open("dp-3", "ord-3", 1000, "10.1", now.plusSeconds(100)));
        tracker.resolve("dp-3", false);
        assertThrows(IllegalStateException.class, () -> tracker.resolve("dp-3", true));
    }
}
