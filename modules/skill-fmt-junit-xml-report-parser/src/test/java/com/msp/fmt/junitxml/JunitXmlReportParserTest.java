package com.msp.fmt.junitxml;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class JunitXmlReportParserTest {

    @Test
    void parsesSuiteCountsAndFailures() {
        String xml = """
                <testsuite name="AuthTest" tests="3" failures="1" errors="0" skipped="1" time="1.25">
                  <testcase classname="AuthTest" name="ok"/>
                  <testcase classname="AuthTest" name="bad">
                    <failure type="AssertionError" message="expected 200"/>
                  </testcase>
                </testsuite>
                """;
        var r = JunitXmlReportParser.parse(xml);
        assertEquals("AuthTest", r.name());
        assertEquals(3, r.tests());
        assertEquals(1, r.failures());
        assertEquals(1, r.skipped());
        assertEquals(1.25, r.timeSeconds(), 1e-6);
        assertFalse(r.passed());
        assertEquals("expected 200", r.failedCases().get(0).message());
    }

    @Test
    void reportsPassedWhenNoFailuresOrErrors() {
        var r = JunitXmlReportParser.parse("<testsuite name=\"Clean\" tests=\"5\" failures=\"0\" errors=\"0\"/>");
        assertTrue(r.passed());
        assertTrue(r.failedCases().isEmpty());
    }

    @Test
    void blocksXxeDoctype() {
        String xxe = "<!DOCTYPE foo [<!ENTITY xxe \"secret\">]><testsuite name=\"x\"/>";
        assertThrows(IllegalArgumentException.class, () -> JunitXmlReportParser.parse(xxe));
    }
}
