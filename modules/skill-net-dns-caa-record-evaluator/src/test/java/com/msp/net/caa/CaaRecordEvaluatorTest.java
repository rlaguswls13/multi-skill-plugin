package com.msp.net.caa;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class CaaRecordEvaluatorTest {

    @Test
    void authorizesListedCaAndDeniesOthers() {
        List<CaaRecordEvaluator.CaaRecord> recs = List.of(
                CaaRecordEvaluator.parse("0 issue \"letsencrypt.org\""),
                CaaRecordEvaluator.parse("0 iodef \"mailto:sec@example.com\"")
        );
        assertTrue(CaaRecordEvaluator.isAuthorized(recs, "letsencrypt.org", false));
        assertFalse(CaaRecordEvaluator.isAuthorized(recs, "digicert.com", false));
        assertEquals(List.of("mailto:sec@example.com"), CaaRecordEvaluator.iodefTargets(recs));
    }

    @Test
    void issueWildOverridesIssueForWildcardCertificates() {
        List<CaaRecordEvaluator.CaaRecord> recs = List.of(
                CaaRecordEvaluator.parse("0 issue \"letsencrypt.org\""),
                CaaRecordEvaluator.parse("0 issuewild \";\"")
        );
        assertTrue(CaaRecordEvaluator.isAuthorized(recs, "letsencrypt.org", false));
        assertFalse(CaaRecordEvaluator.isAuthorized(recs, "letsencrypt.org", true));
    }

    @Test
    void stripsParametersAfterSemicolonInIssuerDomain() {
        var rec = CaaRecordEvaluator.parse("0 issue \"letsencrypt.org; validationmethods=dns-01\"");
        assertTrue(CaaRecordEvaluator.isAuthorized(List.of(rec), "letsencrypt.org", false));
    }

    @Test
    void deniesIssuanceOnUnknownCriticalTag() {
        List<CaaRecordEvaluator.CaaRecord> recs = List.of(
                CaaRecordEvaluator.parse("0 issue \"letsencrypt.org\""),
                CaaRecordEvaluator.parse("128 unknowncrit \"strict\"")
        );
        assertFalse(CaaRecordEvaluator.isAuthorized(recs, "letsencrypt.org", false));
    }

    @Test
    void allowsAnyCaWhenNoIssueRecordsPresent() {
        assertTrue(CaaRecordEvaluator.isAuthorized(List.of(), "anyca.org", true));
        assertThrows(IllegalArgumentException.class, () -> CaaRecordEvaluator.parse("malformed"));
    }
}
