package com.msp.test.secpayload;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class SecurityPayloadCorpusTest {

    @Test
    void providesNonEmptyPayloadsForEveryCategory() {
        for (var cat : SecurityPayloadCorpus.Category.values()) {
            assertFalse(SecurityPayloadCorpus.payloads(cat).isEmpty());
        }
    }

    @Test
    void reportsAllBlockedWhenDefenseMatchesAll() {
        var report = SecurityPayloadCorpus.verifyAllBlocked(
                SecurityPayloadCorpus.Category.CRLF,
                s -> s.contains("\r") || s.contains("\n"));
        assertTrue(report.allBlocked());
        assertEquals(2, report.totalPayloads());
    }

    @Test
    void reportsBypassedPayloadsOnWeakDefense() {
        var report = SecurityPayloadCorpus.verifyAllBlocked(
                SecurityPayloadCorpus.Category.XSS,
                s -> s.contains("<script>"));
        assertFalse(report.allBlocked());
        assertEquals(2, report.bypassedPayloads().size());
    }
}
