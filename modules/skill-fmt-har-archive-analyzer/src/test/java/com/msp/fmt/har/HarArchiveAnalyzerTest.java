package com.msp.fmt.har;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class HarArchiveAnalyzerTest {

    @Test
    void parsesEntriesAndComputesSummary() {
        String har = """
                {"log":{"version":"1.2","entries":[
                  {"method":"GET","url":"https://api.example.com/a","status":200,"time":45.5,"bodySize":1200},
                  {"method":"POST","url":"https://api.example.com/b","status":502,"time":320.0,"bodySize":400}
                ]}}
                """;
        var entries = HarArchiveAnalyzer.parseEntries(har);
        assertEquals(2, entries.size());
        var summary = HarArchiveAnalyzer.analyze(entries, 1);
        assertEquals(2, summary.totalRequests());
        assertEquals(1, summary.errorCount());
        assertEquals(1600L, summary.totalBytes());
        assertEquals("https://api.example.com/b", summary.slowestRequests().get(0).url());
    }

    @Test
    void handlesEmptyHarInput() {
        assertTrue(HarArchiveAnalyzer.parseEntries("").isEmpty());
        assertEquals(0, HarArchiveAnalyzer.analyze(List.of(), 3).totalRequests());
    }

    @Test
    void rejectsNonPositiveTopSlowest() {
        assertThrows(IllegalArgumentException.class, () -> HarArchiveAnalyzer.analyze(List.of(), 0));
    }
}
