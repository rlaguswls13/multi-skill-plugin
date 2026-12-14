package com.msp.msg.sagachoreo;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class SagaChoreographyTrackerTest {

    @Test
    void completesSagaWhenAllRequiredEventsObservedInAnyOrder() {
        var tracker = new SagaChoreographyTracker();
        Instant deadline = Instant.parse("2026-12-15T01:00:00Z");
        tracker.start("order-1", List.of("PaymentCaptured", "InventoryReserved"), deadline);

        var mid = tracker.recordEvent("order-1", "InventoryReserved");
        assertEquals(SagaChoreographyTracker.Status.IN_PROGRESS, mid.status());
        var done = tracker.recordEvent("order-1", "PaymentCaptured");
        assertEquals(SagaChoreographyTracker.Status.COMPLETED, done.status());
    }

    @Test
    void sweepsExpiredInProgressSagas() {
        var tracker = new SagaChoreographyTracker();
        Instant deadline = Instant.parse("2026-12-15T01:00:00Z");
        tracker.start("order-2", List.of("StepA"), deadline);
        var timedOut = tracker.sweepTimeouts(deadline.plusSeconds(1));
        assertEquals(1, timedOut.size());
        assertEquals(SagaChoreographyTracker.Status.TIMED_OUT, timedOut.get(0).status());
    }

    @Test
    void supportsCompensationAndFailureTransitions() {
        var tracker = new SagaChoreographyTracker();
        tracker.start("order-3", List.of("A"), Instant.now().plusSeconds(60));
        assertEquals(SagaChoreographyTracker.Status.COMPENSATING, tracker.markCompensating("order-3").status());
        assertEquals(SagaChoreographyTracker.Status.FAILED, tracker.markFailed("order-3").status());
    }
}
