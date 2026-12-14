package com.msp.test.flakylog;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class FlakyTestQuarantineTrackerTest {

    @Test
    void quarantinesIntermittentlyFlippingTests() {
        var tracker = new FlakyTestQuarantineTracker(0.4, 4);
        tracker.recordOutcome("flaky", true);
        tracker.recordOutcome("flaky", false);
        tracker.recordOutcome("flaky", true);
        tracker.recordOutcome("flaky", false);

        var h = tracker.evaluate("flaky");
        assertTrue(h.quarantined());
        assertEquals(3, h.flips());
        assertEquals(1, tracker.quarantinedTests().size());
    }

    @Test
    void doesNotQuarantineConsistentlyPassingOrFailingTests() {
        var tracker = new FlakyTestQuarantineTracker(0.3, 3);
        for (int i = 0; i < 5; i++) {
            tracker.recordOutcome("stable-pass", true);
            tracker.recordOutcome("broken-fail", false);
        }
        assertFalse(tracker.evaluate("stable-pass").quarantined());
        assertFalse(tracker.evaluate("broken-fail").quarantined());
    }

    @Test
    void rejectsInvalidThresholds() {
        assertThrows(IllegalArgumentException.class, () -> new FlakyTestQuarantineTracker(0.0, 3));
        assertThrows(IllegalArgumentException.class, () -> new FlakyTestQuarantineTracker(0.5, 1));
    }
}
