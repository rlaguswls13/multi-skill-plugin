package com.msp.fin.escrow;

import java.util.Objects;

/**
 * Payment escrow hold / partial-capture / release / refund finite state machine enforcing strict monetary invariants (Pure Java 21).
 */
public final class EscrowHoldCaptureFsm {

    public enum State {
        CREATED, HELD, PARTIALLY_CAPTURED, CAPTURED, RELEASED, REFUNDED
    }

    public record Snapshot(String escrowId, State state, long heldAmount,
                           long capturedAmount, long releasedAmount, long refundedAmount) {
        public long remainingHold() {
            return heldAmount - capturedAmount - releasedAmount;
        }
    }

    private final String escrowId;
    private State state = State.CREATED;
    private long heldAmount = 0;
    private long capturedAmount = 0;
    private long releasedAmount = 0;
    private long refundedAmount = 0;

    public EscrowHoldCaptureFsm(String escrowId) {
        this.escrowId = Objects.requireNonNull(escrowId, "escrowId");
    }

    public synchronized Snapshot hold(long amount) {
        if (state != State.CREATED) throw new IllegalStateException("Can only hold from CREATED, was " + state);
        if (amount <= 0) throw new IllegalArgumentException("hold amount must be > 0");
        this.heldAmount = amount;
        this.state = State.HELD;
        return snapshot();
    }

    public synchronized Snapshot capture(long amount) {
        if (state != State.HELD && state != State.PARTIALLY_CAPTURED) {
            throw new IllegalStateException("Cannot capture in state " + state);
        }
        long remaining = heldAmount - capturedAmount - releasedAmount;
        if (amount <= 0 || amount > remaining) {
            throw new IllegalArgumentException("Capture amount " + amount + " exceeds remaining hold " + remaining);
        }
        capturedAmount += amount;
        state = (heldAmount - capturedAmount - releasedAmount == 0) ? State.CAPTURED : State.PARTIALLY_CAPTURED;
        return snapshot();
    }

    public synchronized Snapshot releaseRemaining() {
        if (state != State.HELD && state != State.PARTIALLY_CAPTURED) {
            throw new IllegalStateException("Cannot release in state " + state);
        }
        long remaining = heldAmount - capturedAmount - releasedAmount;
        releasedAmount += remaining;
        state = (capturedAmount > 0) ? State.CAPTURED : State.RELEASED;
        return snapshot();
    }

    public synchronized Snapshot refund(long amount) {
        if (state != State.CAPTURED && state != State.PARTIALLY_CAPTURED && state != State.REFUNDED) {
            throw new IllegalStateException("Cannot refund in state " + state);
        }
        long refundable = capturedAmount - refundedAmount;
        if (amount <= 0 || amount > refundable) {
            throw new IllegalArgumentException("Refund amount " + amount + " exceeds refundable " + refundable);
        }
        refundedAmount += amount;
        if (refundedAmount == capturedAmount && (heldAmount - capturedAmount - releasedAmount == 0)) {
            state = State.REFUNDED;
        }
        return snapshot();
    }

    public synchronized Snapshot snapshot() {
        return new Snapshot(escrowId, state, heldAmount, capturedAmount, releasedAmount, refundedAmount);
    }
}
