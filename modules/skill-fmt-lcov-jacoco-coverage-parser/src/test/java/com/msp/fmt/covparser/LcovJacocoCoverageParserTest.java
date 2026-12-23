package com.msp.fmt.covparser;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class LcovJacocoCoverageParserTest {

    @Test
    void parsesLcovSummary() {
        String lcov = "SF:src/A.java\nLF:10\nLH:8\nBRF:4\nBRH:2\nend_of_record\nSF:src/B.java\nLF:10\nLH:10\nend_of_record\n";
        var s = LcovJacocoCoverageParser.parseLcov(lcov);
        assertEquals(2, s.files());
        assertEquals(90.0, s.lineCoveragePercent(), 1e-6);
        assertEquals(50.0, s.branchCoveragePercent(), 1e-6);
    }

    @Test
    void parsesJacocoXmlRootCounters() {
        String xml = """
                <report name="demo">
                  <package name="p"><sourcefile name="A.java"/></package>
                  <counter type="LINE" missed="2" covered="8"/>
                  <counter type="BRANCH" missed="1" covered="3"/>
                </report>
                """;
        var s = LcovJacocoCoverageParser.parseJacocoXml(xml);
        assertEquals(1, s.files());
        assertEquals(80.0, s.lineCoveragePercent(), 1e-6);
        assertEquals(75.0, s.branchCoveragePercent(), 1e-6);
    }

    @Test
    void rejectsXxeInJacocoXml() {
        assertThrows(IllegalArgumentException.class,
                () -> LcovJacocoCoverageParser.parseJacocoXml("<!DOCTYPE r><report/>"));
    }
}
