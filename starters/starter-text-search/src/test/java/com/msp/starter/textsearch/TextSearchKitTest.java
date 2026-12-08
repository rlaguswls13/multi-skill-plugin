package com.msp.starter.textsearch;

import com.msp.text.bktree.BkTree;
import com.msp.text.bktree.BkTreeMatch;
import com.msp.text.glob.GlobPattern;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class TextSearchKitTest {

    @Test
    void koreanJamoFacadeSupportsDecomposeComposeAndPartialSearch() {
        String jamo = TextSearchKit.decomposeJamo("한글검색");
        assertEquals("ㅎㅏㄴㄱㅡㄹㄱㅓㅁㅅㅐㄱ", jamo);
        assertEquals("한글검색", TextSearchKit.composeJamo(jamo));
        assertEquals("ㅎㄱㄱㅅ", TextSearchKit.extractChoseong("한글검색"));
        assertTrue(TextSearchKit.matchesKoreanJamo("한글검색엔진", "ㅎㄱㄱ"));
        assertTrue(TextSearchKit.matchesKoreanJamo("한글검색엔진", "한글ㄱ"));
    }

    @Test
    void globFacadeCompilesAndFiltersPaths() {
        GlobPattern pattern = TextSearchKit.compileGlob("services/**/{app,worker}-[0-9].{yml,yaml}");
        assertTrue(pattern.matches("services/auth/app-1.yml"));
        assertTrue(TextSearchKit.matchesGlob("logs/**/[!0-9]*.log", "logs/2026/error.log"));

        List<String> matched = TextSearchKit.filterGlob("src/**/*.{java,kt}", List.of(
                "src/Main.java", "src/sub/Util.kt", "docs/readme.md"
        ));
        assertEquals(List.of("src/Main.java", "src/sub/Util.kt"), matched);
    }

    @Test
    void bkTreeFacadeIndexesAndFindsFuzzySuggestions() {
        BkTree dictionary = TextSearchKit.newCaseInsensitiveBkTree(List.of(
                "Elasticsearch", "Postgres", "Redis", "Kafka", "Kubernetes"
        ));
        List<BkTreeMatch> suggestions = dictionary.search("kubernetis", 2);
        assertEquals(1, suggestions.size());
        assertEquals("Kubernetes", suggestions.get(0).term());
        assertEquals(1, suggestions.get(0).distance());
        assertEquals(3, TextSearchKit.editDistance("kitten", "sitting"));
    }

    @Test
    void logfmtFacadeParsesAndFormatsStructuredLogs() {
        Map<String, Object> fields = new LinkedHashMap<>();
        fields.put("level", "info");
        fields.put("msg", "search completed");
        fields.put("hits", 42);

        String formatted = TextSearchKit.formatLogfmt(fields);
        assertEquals("level=info msg=\"search completed\" hits=42", formatted);

        Map<String, String> parsed = TextSearchKit.parseLogfmt(formatted);
        assertEquals(List.of("level", "msg", "hits"), new ArrayList<>(parsed.keySet()));
        assertEquals("search completed", parsed.get("msg"));
        assertEquals("42", parsed.get("hits"));
    }

    @Test
    void naturalSortFacadeOrdersVersionsAndItemsNaturally() {
        List<String> sortedVersions = TextSearchKit.naturalSort(List.of("v1.10.0", "v1.2.0", "v1.9.1"));
        assertEquals(List.of("v1.2.0", "v1.9.1", "v1.10.0"), sortedVersions);

        List<String> sortedFiles = TextSearchKit.naturalSortIgnoreCase(List.of("Report10", "report2", "REPORT1"));
        assertEquals(List.of("REPORT1", "report2", "Report10"), sortedFiles);
    }

    @Test
    void endToEndSearchAndLoggingPipelineWorksTogether() {
        // 1. Filter log files with glob and sort them naturally
        List<String> logFiles = TextSearchKit.naturalSort(
                TextSearchKit.filterGlob("logs/**/search-*.log", List.of(
                        "logs/2026/search-10.log",
                        "logs/2026/search-2.log",
                        "logs/2026/metrics-1.json",
                        "logs/2026/search-1.log"
                ))
        );
        assertEquals(List.of("logs/2026/search-1.log", "logs/2026/search-2.log", "logs/2026/search-10.log"), logFiles);

        // 2. Parse a logfmt search event and run Korean Jamo + BK-Tree fallback
        Map<String, String> event = TextSearchKit.parseLogfmt("level=info query=\"ㅎㄱㄱ\" typo=elsticsearch latency_ms=8");
        assertTrue(TextSearchKit.matchesKoreanJamo("한글검색", event.get("query")));

        BkTree index = TextSearchKit.newBkTree(List.of("elasticsearch", "opensearch", "lucene"));
        assertEquals("elasticsearch", index.findClosest(event.get("typo"), 1).orElseThrow().term());
    }
}
