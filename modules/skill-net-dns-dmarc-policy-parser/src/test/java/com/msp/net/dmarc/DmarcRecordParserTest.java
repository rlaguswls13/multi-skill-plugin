package com.msp.net.dmarc;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class DmarcRecordParserTest {

    @Test
    void parsesMinimalValidDmarcRecordWithRfc7489Defaults() {
        DmarcRecord record = DmarcRecordParser.parse("v=DMARC1; p=reject");

        assertTrue(record.isValid());
        assertEquals("DMARC1", record.version());
        assertEquals(DmarcPolicy.REJECT, record.policy());
        assertEquals(DmarcPolicy.REJECT, record.effectiveSubdomainPolicy());
        assertFalse(record.subdomainPolicyExplicit());
        assertEquals(100, record.percentage());
        assertEquals(DmarcAlignmentMode.RELAXED, record.dkimAlignment());
        assertEquals(DmarcAlignmentMode.RELAXED, record.spfAlignment());
        assertEquals(List.of("0"), record.failureReportingOptions());
        assertEquals("afrf", record.reportFormat());
        assertEquals(86_400L, record.reportIntervalSeconds());
        assertTrue(record.isEnforcing());
        assertFalse(record.hasAggregateReporting());
    }

    @Test
    void parsesFullEnterpriseDmarcRecordWithSizeLimitedUris() {
        String txt = "v=DMARC1; p=quarantine; sp=reject; pct=50; adkim=s; aspf=s; "
                + "rua=mailto:dmarc@example.com!10m,mailto:soc@partner.org!512k; "
                + "ruf=mailto:forensic@example.com; fo=1:d; rf=afrf; ri=3600;";

        DmarcRecord record = DmarcRecordParser.parse(txt);

        assertTrue(record.isValid());
        assertEquals(DmarcPolicy.QUARANTINE, record.policy());
        assertEquals(DmarcPolicy.REJECT, record.subdomainPolicy());
        assertTrue(record.subdomainPolicyExplicit());
        assertEquals(50, record.percentage());
        assertEquals(DmarcAlignmentMode.STRICT, record.dkimAlignment());
        assertEquals(DmarcAlignmentMode.STRICT, record.spfAlignment());
        assertEquals(2, record.aggregateReportUris().size());
        assertEquals("dmarc@example.com", record.aggregateReportUris().get(0).address());
        assertEquals(10L * 1024 * 1024, record.aggregateReportUris().get(0).maxSizeBytes());
        assertEquals(512L * 1024, record.aggregateReportUris().get(1).maxSizeBytes());
        assertEquals(1, record.forensicReportUris().size());
        assertEquals(List.of("1", "d"), record.failureReportingOptions());
        assertEquals(3600L, record.reportIntervalSeconds());
        assertTrue(record.hasAggregateReporting());
        assertTrue(record.validation().warnings().stream().anyMatch(w -> w.contains("Partial DMARC enforcement")));
    }

    @Test
    void warnsWhenPolicyIsNoneWithoutAggregateReporting() {
        DmarcRecord record = DmarcRecordParser.parse("v=DMARC1; p=none;");

        assertTrue(record.isValid());
        assertFalse(record.isEnforcing());
        assertTrue(record.validation().warnings().stream().anyMatch(w -> w.contains("without 'rua'")));
    }

    @Test
    void rejectsInvalidTagValuesAndDuplicateTags() {
        DmarcRecord badPct = DmarcRecordParser.parse("v=DMARC1; p=reject; pct=150");
        assertFalse(badPct.isValid());

        DmarcRecord badPolicy = DmarcRecordParser.parse("v=DMARC1; p=drop");
        assertFalse(badPolicy.isValid());

        DmarcRecord badAlign = DmarcRecordParser.parse("v=DMARC1; p=reject; adkim=x; aspf=y; fo=z");
        assertFalse(badAlign.isValid());
        assertEquals(3, badAlign.validation().errors().size());

        DmarcRecord dupTag = DmarcRecordParser.parse("v=DMARC1; p=none; p=reject");
        assertFalse(dupTag.isValid());
        assertTrue(dupTag.validation().errors().stream().anyMatch(e -> e.contains("Duplicate DMARC tag")));

        DmarcRecord badRua = DmarcRecordParser.parse("v=DMARC1; p=reject; rua=mailto:not-an-email");
        assertFalse(badRua.isValid());
    }

    @Test
    void rejectsMissingOrMisorderedVersionAndMissingPolicy() {
        DmarcRecord wrongOrder = DmarcRecordParser.parse("p=reject; v=DMARC1");
        assertFalse(wrongOrder.isValid());
        assertTrue(wrongOrder.validation().errors().stream().anyMatch(e -> e.contains("must be the first tag")));

        DmarcRecord missingPolicy = DmarcRecordParser.parse("v=DMARC1; rua=mailto:dmarc@example.com");
        assertFalse(missingPolicy.isValid());
        assertTrue(missingPolicy.validation().errors().stream().anyMatch(e -> e.contains("policy tag 'p' is missing")));

        DmarcRecord blank = DmarcRecordParser.parse("   ");
        assertFalse(blank.isValid());
    }
}
