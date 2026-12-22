package com.msp.text.mdlinks;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class MarkdownLinkAuditorTest {

    @Test
    void detectsValidAndBrokenAnchorsAndEmptyTargets() {
        String md = """
                # Getting Started
                See [Intro](#getting-started), [Missing](#nowhere), [Empty](), and ![Pic](img.png).
                """;
        var report = MarkdownLinkAuditor.audit(md);
        assertEquals(4, report.links().size());
        assertFalse(report.isHealthy());
        assertEquals(1, report.brokenAnchors().size());
        assertEquals("#nowhere", report.brokenAnchors().get(0).target());
        assertEquals(1, report.emptyTargets().size());
    }

    @Test
    void reportsHealthyWhenAllLinksAndAnchorsAreValid() {
        String md = "## API Guide\nCheck [Guide](#api-guide) and [Site](https://example.com).";
        var report = MarkdownLinkAuditor.audit(md);
        assertTrue(report.isHealthy());
        assertTrue(report.headingSlugs().contains("api-guide"));
    }

    @Test
    void rejectsNullMarkdown() {
        assertThrows(NullPointerException.class, () -> MarkdownLinkAuditor.audit(null));
    }
}
