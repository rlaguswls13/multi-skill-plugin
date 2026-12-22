package com.msp.msg.auditdiff;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class EventSourcingAuditDiffTest {

    @Test
    void replaysAndDiffsBetweenHistoricalVersions() {
        var events = List.of(
                new EventSourcingAuditDiff.DomainEvent(1, "CREATED", Map.of("status", "NEW", "amount", 100)),
                new EventSourcingAuditDiff.DomainEvent(2, "UPDATED", Map.of("status", "PAID")),
                new EventSourcingAuditDiff.DomainEvent(3, "SHIPPED", Map.of("status", "SHIPPED", "carrier", "CJ")));

        var diff = EventSourcingAuditDiff.diffBetweenVersions(events, 1, 3, (s, ev) -> s.putAll(ev.payload()));
        assertEquals("NEW", diff.fromState().get("status"));
        assertEquals("SHIPPED", diff.toState().get("status"));
        assertEquals(2, diff.changes().size());
    }

    @Test
    void returnsEmptyDiffWhenVersionsMatch() {
        var events = List.of(new EventSourcingAuditDiff.DomainEvent(1, "INIT", Map.of("x", 1)));
        var diff = EventSourcingAuditDiff.diffBetweenVersions(events, 1, 1, (s, ev) -> s.putAll(ev.payload()));
        assertTrue(diff.changes().isEmpty());
    }

    @Test
    void replaysEmptyStateForVersionZero() {
        var events = List.of(new EventSourcingAuditDiff.DomainEvent(1, "INIT", Map.of("x", 1)));
        assertTrue(EventSourcingAuditDiff.replayUpTo(events, 0, (s, ev) -> s.putAll(ev.payload())).isEmpty());
    }
}
