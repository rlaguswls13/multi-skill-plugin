package com.msp.val.gdprconsent;

import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.*;

class GdprConsentAuditLedgerTest {

    @Test
    void tracksGrantUpgradeAndRevocationHistory() {
        var ledger = new GdprConsentAuditLedger();
        Instant t0 = Instant.parse("2026-01-01T00:00:00Z");
        ledger.grant("u1", "marketing", 1, t0);
        assertTrue(ledger.hasValidConsent("u1", "marketing", 1));
        assertFalse(ledger.hasValidConsent("u1", "marketing", 2));

        ledger.grant("u1", "marketing", 2, t0.plusSeconds(60));
        assertTrue(ledger.hasValidConsent("u1", "marketing", 2));

        ledger.revoke("u1", "marketing", 2, t0.plusSeconds(120));
        assertFalse(ledger.hasValidConsent("u1", "marketing", 1));
        assertEquals(3, ledger.historyFor("u1").size());
    }

    @Test
    void unknownSubjectHasNoConsent() {
        var ledger = new GdprConsentAuditLedger();
        assertFalse(ledger.hasValidConsent("ghost", "analytics", 1));
    }

    @Test
    void rejectsNonPositivePolicyVersion() {
        var ledger = new GdprConsentAuditLedger();
        assertThrows(IllegalArgumentException.class,
                () -> ledger.grant("u1", "ads", 0, Instant.now()));
    }
}
