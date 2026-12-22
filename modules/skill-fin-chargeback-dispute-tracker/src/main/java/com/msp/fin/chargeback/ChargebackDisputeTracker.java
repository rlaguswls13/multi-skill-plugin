package com.msp.fin.chargeback;

import java.time.Clock;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Chargeback & payment dispute lifecycle tracker enforcing evidence submission deadlines
 * and valid state transitions ({@code OPENED -> EVIDENCE_SUBMITTED -> WON/LOST/EXPIRED}).
 */
public final class ChargebackDisputeTracker {

    public enum State { OPENED, EVIDENCE_SUBMITTED, WON, LOST, EXPIRED }

    public record Dispute(
            String disputeId,
            String orderId,
            long amountMinor,
            String reasonCode,
            Instant evidenceDueAt,
            State state,
            List<String> evidenceRefs) {}

    private final Clock clock;
    private final Map<String, Dispute> store = new HashMap<>();

    public ChargebackDisputeTracker(Clock clock) {
        this.clock = Objects.requireNonNull(clock, "clock cannot be null");
    }

    public synchronized Dispute open(String disputeId, String orderId, long amountMinor, String reasonCode, Instant evidenceDueAt) {
        Objects.requireNonNull(disputeId, "disputeId cannot be null");
        if (store.containsKey(disputeId)) {
            throw new IllegalStateException("Dispute already exists: " + disputeId);
        }
        Dispute d = new Dispute(disputeId, orderId, amountMinor, reasonCode, evidenceDueAt, State.OPENED, List.of());
        store.put(disputeId, d);
        return d;
    }

    public synchronized Dispute submitEvidence(String disputeId, List<String> evidenceRefs) {
        Dispute cur = require(disputeId);
        if (cur.state() != State.OPENED) {
            throw new IllegalStateException("Cannot submit evidence in state: " + cur.state());
        }
        if (clock.instant().isAfter(cur.evidenceDueAt())) {
            Dispute expired = new Dispute(cur.disputeId(), cur.orderId(), cur.amountMinor(),
                    cur.reasonCode(), cur.evidenceDueAt(), State.EXPIRED, cur.evidenceRefs());
            store.put(disputeId, expired);
            throw new IllegalStateException("Evidence deadline passed for dispute: " + disputeId);
        }
        Dispute updated = new Dispute(cur.disputeId(), cur.orderId(), cur.amountMinor(),
                cur.reasonCode(), cur.evidenceDueAt(), State.EVIDENCE_SUBMITTED, List.copyOf(evidenceRefs));
        store.put(disputeId, updated);
        return updated;
    }

    public synchronized Dispute resolve(String disputeId, boolean won) {
        Dispute cur = require(disputeId);
        if (cur.state() != State.OPENED && cur.state() != State.EVIDENCE_SUBMITTED) {
            throw new IllegalStateException("Dispute already finalized: " + cur.state());
        }
        Dispute finalized = new Dispute(cur.disputeId(), cur.orderId(), cur.amountMinor(),
                cur.reasonCode(), cur.evidenceDueAt(), won ? State.WON : State.LOST, cur.evidenceRefs());
        store.put(disputeId, finalized);
        return finalized;
    }

    public synchronized Dispute get(String disputeId) {
        return require(disputeId);
    }

    private Dispute require(String id) {
        Dispute d = store.get(id);
        if (d == null) throw new IllegalArgumentException("Unknown dispute: " + id);
        return d;
    }
}
