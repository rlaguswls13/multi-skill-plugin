package com.msp.fin.escrow;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class EscrowHoldCaptureFsmTest {

    @Test
    void supportsHoldPartialCaptureReleaseAndRefund() {
        var fsm = new EscrowHoldCaptureFsm("esc-1");
        assertEquals(EscrowHoldCaptureFsm.State.HELD, fsm.hold(10_000).state());
        assertEquals(EscrowHoldCaptureFsm.State.PARTIALLY_CAPTURED, fsm.capture(6_000).state());
        assertEquals(4_000, fsm.snapshot().remainingHold());

        assertEquals(EscrowHoldCaptureFsm.State.CAPTURED, fsm.releaseRemaining().state());
        assertEquals(4_000, fsm.snapshot().releasedAmount());
        assertEquals(0, fsm.snapshot().remainingHold());

        assertEquals(EscrowHoldCaptureFsm.State.REFUNDED, fsm.refund(6_000).state());
        assertEquals(6_000, fsm.snapshot().refundedAmount());
    }

    @Test
    void releasesFullHoldWithoutCapture() {
        var fsm = new EscrowHoldCaptureFsm("esc-2");
        fsm.hold(5_000);
        var snap = fsm.releaseRemaining();
        assertEquals(EscrowHoldCaptureFsm.State.RELEASED, snap.state());
        assertEquals(5_000, snap.releasedAmount());
    }

    @Test
    void enforcesStateAndAmountInvariants() {
        var fsm = new EscrowHoldCaptureFsm("esc-3");
        assertThrows(IllegalStateException.class, () -> fsm.capture(100));
        fsm.hold(1_000);
        assertThrows(IllegalArgumentException.class, () -> fsm.capture(1_500));
        fsm.capture(1_000);
        assertThrows(IllegalArgumentException.class, () -> fsm.refund(1_001));
    }
}
