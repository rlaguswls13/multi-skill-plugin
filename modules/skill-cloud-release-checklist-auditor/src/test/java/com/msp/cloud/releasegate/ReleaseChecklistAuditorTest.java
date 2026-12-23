package com.msp.cloud.releasegate;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ReleaseChecklistAuditorTest {

    @Test
    void approvesReleaseWhenAllRequiredChecksPass() {
        var report = ReleaseChecklistAuditor.evaluate(List.of(
                new ReleaseChecklistAuditor.CheckItem("ci", true, true, ""),
                new ReleaseChecklistAuditor.CheckItem("docs", false, false, "minor typo")));
        assertTrue(report.goForRelease());
        assertTrue(report.blockingFailures().isEmpty());
        assertEquals(1, report.warnings().size());
    }

    @Test
    void blocksReleaseWhenRequiredCheckFails() {
        var report = ReleaseChecklistAuditor.evaluate(List.of(
                new ReleaseChecklistAuditor.CheckItem("audit", true, false, "dep found")));
        assertFalse(report.goForRelease());
        assertEquals(1, report.blockingFailures().size());
    }

    @Test
    void handlesEmptyChecklistAsGo() {
        assertTrue(ReleaseChecklistAuditor.evaluate(List.of()).goForRelease());
    }
}
