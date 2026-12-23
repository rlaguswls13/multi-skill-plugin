package com.msp.dsl.gitdiffstat;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class GitDiffStatAnalyzerTest {

    private static final String SAMPLE_DIFF = """
            diff --git a/src/App.java b/src/App.java
            --- a/src/App.java
            +++ b/src/App.java
            @@ -1,3 +1,4 @@
             class App {
            -  int x = 1;
            +  int x = 2;
            +  int y = 3;
             }
            diff --git a/README.md b/README.md
            --- a/README.md
            +++ b/README.md
            @@ -1 +1 @@
            -old
            +new
            """;

    @Test
    void computesPerFileAndTotalStats() {
        var summary = GitDiffStatAnalyzer.analyze(SAMPLE_DIFF);
        assertEquals(2, summary.filesChanged());
        assertEquals(3, summary.totalAdditions());
        assertEquals(2, summary.totalDeletions());
        assertEquals("src/App.java", summary.files().get(0).path());
        assertEquals(3, summary.files().get(0).churn());
    }

    @Test
    void ignoresFileHeaderPlusAndMinusMarkers() {
        var summary = GitDiffStatAnalyzer.analyze("diff --git a/a.txt b/a.txt\n--- a/a.txt\n+++ b/a.txt\n");
        assertEquals(0, summary.totalAdditions());
        assertEquals(0, summary.totalDeletions());
    }

    @Test
    void handlesEmptyDiff() {
        var summary = GitDiffStatAnalyzer.analyze("");
        assertEquals(0, summary.filesChanged());
    }
}
