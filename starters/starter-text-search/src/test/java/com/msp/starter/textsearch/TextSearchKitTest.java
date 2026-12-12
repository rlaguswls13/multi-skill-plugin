package com.msp.starter.textsearch;

import com.msp.text.bktree.BkTree;
import com.msp.text.bktree.BkTreeMatch;
import com.msp.text.confusable.ConfusableAnalysis;
import com.msp.text.glob.GlobPattern;
import com.msp.text.hanja.KoreanHanjaMapper;
import com.msp.text.profanity.ProfanityMatch;
import com.msp.text.profanity.ProfanityTrieFilter;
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

    @Test
    void qwertyTypoFixerFacadeConvertsBidirectionally() {
        assertEquals("한글", TextSearchKit.qwertyToHangul("gksrmf"));
        assertEquals("안녕하세요", TextSearchKit.qwertyToHangul("dkssudgktpdy"));
        assertEquals("hello", TextSearchKit.hangulToQwerty("ㅗ디ㅣㅐ"));
    }

    @Test
    void koreanSpacingNormalizerFacadeCleansFullWidthQuotesAndInvisibleChars() {
        String raw = "\uFEFF　“ＡＢＣ１２３”\u200B  —  한글　테스트　";
        assertEquals("\"ABC123\" - 한글 테스트", TextSearchKit.normalizeKoreanText(raw));
    }

    @Test
    void hanjaMapperFacadeConvertsWithDueumBeopchikAndCustomDictionary() {
        assertEquals("대한민국 역사 노동", TextSearchKit.hanjaToHangul("大韓民國 歷史 勞動"));
        assertTrue(TextSearchKit.containsHanja("서울特別市"));

        KoreanHanjaMapper custom = TextSearchKit.hanjaMapperBuilder()
                .putChar('醫', "의")
                .build();
        assertEquals("한의", custom.toHangul("韓醫"));
    }

    @Test
    void profanityFilterFacadeDetectsAndMasksObfuscatedWords() {
        ProfanityTrieFilter filter = TextSearchKit.profanityFilterBuilder()
                .addWords(List.of("불법도박", "스팸"))
                .allowWord("스팸차단")
                .build();

        String text = "스팸차단 공지: 불.법12도*박 금지";
        List<ProfanityMatch> matches = filter.findMatches(text);
        assertEquals(1, matches.size());
        assertEquals("불법도박", matches.get(0).matchedWord());
        assertEquals("스팸차단 공지: ******** 금지", filter.mask(text));
    }

    @Test
    void unicodeConfusableGuardFacadeDetectsHomoglyphSpoofing() {
        String spoofed = "p\u0430ypal.com";
        assertTrue(TextSearchKit.areConfusable("paypal.com", spoofed));
        assertEquals("paypal.com", TextSearchKit.confusableSkeleton(spoofed));
        assertFalse(TextSearchKit.isSafeLatinIdentifier(spoofed));

        ConfusableAnalysis analysis = TextSearchKit.analyzeConfusables(spoofed);
        assertTrue(analysis.isSuspicious());
        assertTrue(analysis.mixedScript());
    }

    @Test
    void batch2EndToEndKoreanSearchSanitizationPipelineWorksTogether() {
        // 1. Normalize messy user query (full-width + invisible chars + smart quotes)
        String cleaned = TextSearchKit.normalizeKoreanText("\u200B　ｄｋｓｓｕｄｇｋｔｐｄｙ　歷史");
        assertEquals("dkssudgktpdy 歷史", cleaned);

        // 2. Fix QWERTY typo + convert Hanja to Hangul
        String converted = TextSearchKit.hanjaToHangul(TextSearchKit.qwertyToHangul(cleaned));
        assertEquals("안녕하세요 역사", converted);

        // 3. Verify clean against profanity filter and confusable guard
        ProfanityTrieFilter filter = TextSearchKit.newProfanityFilter(List.of("불법도박"));
        assertFalse(filter.containsProfanity(converted));
        assertFalse(TextSearchKit.analyzeConfusables(converted).isSuspicious());
    }
}
