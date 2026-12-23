package com.msp.fmt.sarif;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SarifReportBuilderTest {

    @Test
    void buildsSarif210JsonWithFindings() {
        var b = new SarifReportBuilder()
                .addFinding("SEC-001", "error", "Hardcoded secret", "src/App.java", 42);
        String json = b.toJson("msp-audit", "1.0.0");
        assertEquals(1, b.findingCount());
        assertTrue(json.contains("\"version\":\"2.1.0\""));
        assertTrue(json.contains("\"ruleId\":\"SEC-001\""));
        assertTrue(json.contains("\"startLine\":42"));
    }

    @Test
    void rejectsInvalidLineNumber() {
        var b = new SarifReportBuilder();
        assertThrows(IllegalArgumentException.class,
                () -> b.addFinding("R1", "warning", "msg", "a.java", 0));
    }

    @Test
    void handlesEmptyFindingsAndEscapesQuotes() {
        String empty = new SarifReportBuilder().toJson("tool\"1", "2.0");
        assertTrue(empty.contains("\"results\":[]"));
        assertTrue(empty.contains("tool\\\"1"));
    }
}
