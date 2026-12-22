package com.msp.text.piiredactor;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class PiiRegexScannerRedactorTest {

    @Test
    void scansAllSupportedPiiTypesInSinglePass() {
        String text = "Contact alice@example.com or 010-1234-5678, RRN 900101-1234567, card 4111-2222-3333-4444 from 10.0.0.5";
        var findings = PiiRegexScannerRedactor.scan(text);
        assertEquals(5, findings.size());
        assertTrue(findings.stream().anyMatch(f -> f.type() == PiiRegexScannerRedactor.PiiType.EMAIL));
        assertTrue(findings.stream().anyMatch(f -> f.type() == PiiRegexScannerRedactor.PiiType.RRN_KR));
        assertTrue(findings.stream().anyMatch(f -> f.type() == PiiRegexScannerRedactor.PiiType.CREDIT_CARD));
    }

    @Test
    void redactsAllPiiTokensWithTypedPlaceholders() {
        String text = "user=bob@test.org ip=192.168.1.10";
        String redacted = PiiRegexScannerRedactor.redact(text);
        assertEquals("user=[REDACTED:EMAIL] ip=[REDACTED:IPV4]", redacted);
    }

    @Test
    void leavesCleanTextUntouched() {
        String clean = "Order #1024 shipped successfully.";
        assertTrue(PiiRegexScannerRedactor.scan(clean).isEmpty());
        assertEquals(clean, PiiRegexScannerRedactor.redact(clean));
    }
}
