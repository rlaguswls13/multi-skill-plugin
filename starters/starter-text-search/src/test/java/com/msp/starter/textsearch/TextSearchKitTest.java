package com.msp.starter.textsearch;

import com.msp.text.ansi.AnsiColor;
import com.msp.text.ansi.AnsiSpan;
import com.msp.text.bktree.BkTree;
import com.msp.text.bktree.BkTreeMatch;
import com.msp.text.confusable.ConfusableAnalysis;
import com.msp.text.emoji.EmojiShortcodeCodec;
import com.msp.text.glob.GlobPattern;
import com.msp.text.hanja.KoreanHanjaMapper;
import com.msp.text.profanity.ProfanityMatch;
import com.msp.text.profanity.ProfanityTrieFilter;
import com.msp.text.wordwrap.KnuthPlassWordWrapper;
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

    @Test
    void graphemeSplitterFacadeHandlesZwjEmojisFlagsAndCombiningMarks() {
        String family = "\uD83D\uDC68\u200D\uD83D\uDC69\u200D\uD83D\uDC67\u200D\uD83D\uDC66";
        String kr = "\uD83C\uDDF0\uD83C\uDDF7";
        String text = "A" + family + kr + "e\u0301";

        assertEquals(4, TextSearchKit.countGraphemes(text));
        assertEquals(List.of("A", family, kr, "e\u0301"), TextSearchKit.splitGraphemes(text));
        assertEquals(family + kr, TextSearchKit.substringGraphemes(text, 1, 3));
        assertEquals("A" + family + "…", TextSearchKit.truncateGraphemes(text, 3, "…"));
        assertEquals("e\u0301" + kr + family + "A", TextSearchKit.reverseGraphemes(text));
    }

    @Test
    void emojiCodecFacadeDetectsStripsAndConvertsShortcodes() {
        String raw = "Deploy \uD83D\uDE80 \u2705";
        assertTrue(TextSearchKit.containsEmoji(raw));
        assertEquals("Deploy  ", TextSearchKit.stripEmojis(raw));
        assertEquals("Deploy :rocket: :check:", TextSearchKit.emojisToShortcodes(raw));
        assertEquals(raw, TextSearchKit.shortcodesToEmojis("Deploy :rocket: :check:"));

        EmojiShortcodeCodec custom = TextSearchKit.emojiCodecBuilder()
                .register("msp", "\uD83E\uDDE9")
                .build();
        assertEquals("\uD83E\uDDE9", custom.fromShortcodes(":msp:"));
    }

    @Test
    void cjkDisplayWidthFacadeMeasuresPadsAndTruncatesTerminalColumns() {
        String colored = TextSearchKit.ansiStyle().bold().fg(AnsiColor.CYAN).apply("한글OK");
        assertEquals(6, TextSearchKit.displayWidth(colored));
        assertEquals("한글    ", TextSearchKit.padRightDisplay("한글", 8));
        assertEquals("    한글", TextSearchKit.padLeftDisplay("한글", 8));
        assertEquals("한..", TextSearchKit.truncateDisplayWidth("한글테스트", 5, ".."));
    }

    @Test
    void knuthPlassWordWrapFacadeBalancesParagraphs() {
        String text = "aaa bbb cc dddddd eeeeeee";
        assertEquals(List.of("aaa bbb", "cc dddddd", "eeeeeee"), TextSearchKit.wordWrapLines(text, 10));
        assertEquals("aaa bbb\ncc dddddd\neeeeeee", TextSearchKit.wordWrap(text, 10));
        assertEquals("aaa bbb cc\ndddddd\neeeeeee", TextSearchKit.wordWrapGreedy(text, 10));
    }

    @Test
    void ansiUtilsFacadeStylesStripsAndParsesSpans() {
        String styled = "Status: " + TextSearchKit.ansiStyle().bold().fg(AnsiColor.GREEN).apply("OK");
        assertTrue(TextSearchKit.containsAnsi(styled));
        assertEquals("Status: OK", TextSearchKit.stripAnsi(styled));

        List<AnsiSpan> spans = TextSearchKit.parseAnsiSpans(styled);
        assertEquals(2, spans.size());
        assertEquals("OK", spans.get(1).text());
        assertTrue(spans.get(1).style().bold());
        assertEquals("32", spans.get(1).style().foregroundCode());
    }

    @Test
    void batch3EndToEndTerminalFormattingPipelineWorksTogether() {
        // 1. Decode emoji shortcodes & wrap using CJK display width inside Knuth-Plass wrapper
        String rawMessage = TextSearchKit.shortcodesToEmojis(":rocket: 한글 터미널 출력 정렬 테스트 :check:");
        KnuthPlassWordWrapper cjkWrapper = TextSearchKit.wordWrapperBuilder()
                .maxWidth(16)
                .widthFunction(TextSearchKit::displayWidth)
                .build();
        List<String> wrapped = cjkWrapper.wrapLines(rawMessage);
        assertTrue(wrapped.size() >= 2);
        assertTrue(wrapped.stream().allMatch(line -> TextSearchKit.displayWidth(line) <= 16));

        // 2. Style wrapped first line with ANSI colors and verify visible display width is unchanged
        String firstLine = wrapped.get(0);
        String styledLine = TextSearchKit.ansiStyle().fgRgb(0, 200, 120).apply(firstLine);
        assertEquals(TextSearchKit.displayWidth(firstLine), TextSearchKit.displayWidth(styledLine));
        assertEquals(firstLine, TextSearchKit.stripAnsi(styledLine));
    }

    @Test
    void batch4TextSkillsThroughFacade() {
        assertTrue(TextSearchKit.matchesWildcard("app-2026.jar", "app-????.*"));
        assertEquals(List.of(0, 2), TextSearchKit.zSearchAll("ababa", "aba"));
        assertEquals("racecar", TextSearchKit.longestPalindrome("xxracecaryy").text());

        var sym = TextSearchKit.newSymSpell(2);
        sym.addWord("search", 100);
        assertEquals("search", sym.lookup("serch", 1).get(0).term());

        var trie = TextSearchKit.buildDoubleArrayTrie(List.of("java", "javac"));
        assertEquals(List.of("java", "javac"), trie.commonPrefixSearch("javacode"));
    }

    @Test
    void batch5TextSkillsThroughFacade() {
        var tst = TextSearchKit.<Integer>newTernarySearchTree();
        tst.put("shell", 1);
        assertEquals(List.of("shell"), tst.keysWithPrefix("sh"));

        var dawg = TextSearchKit.buildDawg(List.of("walking", "talking"));
        assertTrue(dawg.contains("walking"));

        assertEquals("run", TextSearchKit.stemEnglish("running"));
        assertEquals(List.of("java", "engine"), TextSearchKit.filterStopwordsEnKo("The Java and Engine"));

        var tfidf = TextSearchKit.newTfIdfVectorizer();
        tfidf.addDocument("java search");
        assertTrue(tfidf.vectorize("java search").containsKey("java"));
    }

    @Test
    void batch6TextSkillsThroughFacade() {
        var sents = TextSearchKit.splitSentences("Dr. Kim builds Java tools. Java tools improve speed.");
        assertEquals(2, sents.size());
        assertEquals(1, TextSearchKit.summarizeTextRank(sents, 1).size());
        assertFalse(TextSearchKit.extractRakeKeywords("Linear algebra and modular architecture.", 2).isEmpty());
        assertEquals("ko", TextSearchKit.detectLanguage("한글 언어 감지 테스트").languageCode());
        assertTrue(TextSearchKit.analyzeReadability("The cat sat on the mat.").fleschReadingEase() > 50.0);
    }

    @Test
    void batch7TextSkillsThroughFacade() {
        var fm = TextSearchKit.parseMarkdownFrontmatter("---\ntitle: Hi\n---\nBody");
        assertEquals("Hi", fm.metadata().get("title"));
        assertEquals("Hello World", TextSearchKit.stripMarkdownToPlain("# **Hello** [World](https://x)"));
        assertTrue(TextSearchKit.auditMarkdownLinks("# Intro\n[Go](#intro)").isHealthy());
        assertTrue(TextSearchKit.generateHtmlExcerpt("<p>Fast Java engine</p>", "Java", 30).contains("<mark>Java</mark>"));
        assertEquals("mail=[REDACTED:EMAIL]", TextSearchKit.redactPii("mail=a@b.com"));
    }

    @Test
    void batch8TextSkillsThroughFacade() {
        assertTrue(TextSearchKit.redactLeakedSecrets("key=AKIAIOSFODNN7EXAMPLE").contains("[REDACTED:AWS_ACCESS_KEY]"));
        var grok = TextSearchKit.compileGrok("%{IP:ip} %{INT:code}");
        assertEquals("200", grok.match("127.0.0.1 200").orElseThrow().get("code"));

        var drain = TextSearchKit.newDrainTemplateMiner(0.5);
        drain.ingest("Order 100 failed");
        assertEquals("Order <*> failed", drain.ingest("Order 200 failed").templateString());

        assertEquals(';', TextSearchKit.sniffCsvDialect("a;b\n1;2\n").delimiter());
        assertEquals("cities", TextSearchKit.pluralizeEnglish("city"));
        assertEquals("child", TextSearchKit.singularizeEnglish("children"));
    }

    @Test
    void batch9TextSkillsThroughFacade() {
        assertEquals(3500L, TextSearchKit.parseKoreanNumberWords("삼천오백"));
        assertEquals("MMXXVI", TextSearchKit.toRomanNumeral(2026));
        assertEquals("...---...", TextSearchKit.encodeExtendedMorse("<SOS>"));
        assertEquals(List.of("Alfa", "Bravo"), TextSearchKit.encodeNatoPhonetic("AB"));
        assertEquals("hi", com.msp.text.braille.BrailleUnicodeCodec.decode(TextSearchKit.encodeBraille("hi")));
    }

    @Test
    void batch10TextSkillsThroughFacade() {
        var bpe = TextSearchKit.trainBpeTokenizer(List.of("low low lower"), 4);
        assertEquals("low", bpe.decode(bpe.tokenize("low")));
        assertTrue(TextSearchKit.estimateLlmTokens("한글테스트") > TextSearchKit.estimateLlmTokens("hello"));
        assertFalse(TextSearchKit.splitSemanticChunks("Para one.\n\nPara two.", 12, 0).isEmpty());
        assertEquals("Linux", TextSearchKit.longestCommonSubstring("aLinuxb", "xLinuxy").substring());
        assertFalse(TextSearchKit.patienceDiff(List.of("a", "b"), List.of("a", "c")).isEmpty());
    }
}
