package com.msp.starter.textsearch;

import com.msp.text.ansi.AnsiEscapeUtils;
import com.msp.text.ansi.AnsiSpan;
import com.msp.text.ansi.AnsiStyler;
import com.msp.text.bktree.BkTree;
import com.msp.text.bktree.LevenshteinDistance;
import com.msp.text.cjkwidth.CjkDisplayWidth;
import com.msp.text.confusable.ConfusableAnalysis;
import com.msp.text.confusable.UnicodeConfusableGuard;
import com.msp.text.emoji.EmojiShortcodeCodec;
import com.msp.text.glob.GlobPattern;
import com.msp.text.grapheme.GraphemeClusterSplitter;
import com.msp.text.hanja.KoreanHanjaMapper;
import com.msp.text.jamo.KoreanJamoDecomposer;
import com.msp.text.krnorm.KoreanSpacingNormalizer;
import com.msp.text.logfmt.LogfmtCodec;
import com.msp.text.naturalsort.NaturalAlphanumComparator;
import com.msp.text.profanity.ProfanityTrieFilter;
import com.msp.text.qwertytypo.KoreanQwertyTypoFixer;
import com.msp.text.wordwrap.KnuthPlassWordWrapper;

import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

/**
 * Unified Facade Kit for {@code starter-text-search} (Group G07 — Text, Search, NLP & Pattern Matching).
 * Exposes zero-dependency Java 21 helpers across all 15 bundled skills:
 * <ul>
 *   <li>Korean Hangul Jamo decomposition, composition, Choseong extraction &amp; partial Jamo search</li>
 *   <li>Gitignore-style Glob pattern compilation &amp; matching (ReDoS-free)</li>
 *   <li>BK-Tree Levenshtein edit distance fuzzy dictionary &amp; spell-checker</li>
 *   <li>Structured {@code logfmt} parser &amp; serializer</li>
 *   <li>Human-friendly natural alphanumeric comparator &amp; sorter</li>
 *   <li>Korean 2-beolsik QWERTY &lt;-&gt; Hangul bidirectional typo converter</li>
 *   <li>Korean/CJK spacing, full-width, smart quotes/dashes &amp; invisible char normalizer</li>
 *   <li>Korean Hanja -&gt; Hangul converter with Dueum-beopchik &amp; custom dictionaries</li>
 *   <li>Evasion-resistant profanity/banned-word Trie filter &amp; masker</li>
 *   <li>Unicode NFKC normalizer &amp; homoglyph/confusable spoofing guard</li>
 *   <li>Emoji (ZWJ) &amp; combining-mark safe Unicode grapheme cluster splitter/slicer</li>
 *   <li>Unicode emoji detector, stripper &amp; bidirectional {@code :shortcode:} codec</li>
 *   <li>Terminal East Asian display width ({@code wcwidth}) calculator, padder &amp; truncator</li>
 *   <li>Knuth-Plass dynamic programming minimum-raggedness word wrapper</li>
 *   <li>ANSI terminal escape sequence stripper (CSI/OSC), SGR span parser &amp; fluent styler</li>
 * </ul>
 */
public final class TextSearchKit {

    private TextSearchKit() {
    }

    // 1. Korean Hangul Jamo Decomposer & Search
    public static String decomposeJamo(String text) {
        return KoreanJamoDecomposer.decompose(text);
    }

    public static String decomposeJamoFully(String text) {
        return KoreanJamoDecomposer.decomposeFully(text);
    }

    public static String composeJamo(String jamoText) {
        return KoreanJamoDecomposer.compose(jamoText);
    }

    public static String extractChoseong(String text) {
        return KoreanJamoDecomposer.extractChoseong(text);
    }

    public static boolean matchesKoreanJamo(String target, String query) {
        return KoreanJamoDecomposer.matchesPartialJamo(target, query);
    }

    // 2. Gitignore-Style Glob Pattern Compiler
    public static GlobPattern compileGlob(String pattern) {
        return GlobPattern.compile(pattern);
    }

    public static boolean matchesGlob(String pattern, String path) {
        return GlobPattern.compile(pattern).matches(path);
    }

    public static List<String> filterGlob(String pattern, Collection<String> paths) {
        return GlobPattern.compile(pattern).filter(paths);
    }

    // 3. BK-Tree Edit Distance Index & Spell-Checker
    public static BkTree newBkTree() {
        return new BkTree(true);
    }

    public static BkTree newBkTree(Collection<String> dictionary) {
        BkTree tree = new BkTree(true);
        tree.addAll(dictionary);
        return tree;
    }

    public static BkTree newCaseInsensitiveBkTree(Collection<String> dictionary) {
        BkTree tree = new BkTree(false);
        tree.addAll(dictionary);
        return tree;
    }

    public static int editDistance(String a, String b) {
        return LevenshteinDistance.compute(a, b);
    }

    // 4. Structured Logfmt Codec
    public static Map<String, String> parseLogfmt(String line) {
        return LogfmtCodec.parse(line);
    }

    public static String formatLogfmt(Map<String, ?> fields) {
        return LogfmtCodec.format(fields);
    }

    // 5. Natural Alphanumeric Comparator & Sorter
    public static Comparator<String> naturalComparator() {
        return NaturalAlphanumComparator.caseSensitive();
    }

    public static Comparator<String> naturalComparatorIgnoreCase() {
        return NaturalAlphanumComparator.caseInsensitive();
    }

    public static List<String> naturalSort(Collection<String> items) {
        return NaturalAlphanumComparator.sort(items, true);
    }

    public static List<String> naturalSortIgnoreCase(Collection<String> items) {
        return NaturalAlphanumComparator.sort(items, false);
    }

    // 6. Korean 2-Beolsik QWERTY <-> Hangul Typo Fixer
    public static String qwertyToHangul(String qwerty) {
        return KoreanQwertyTypoFixer.qwertyToHangul(qwerty);
    }

    public static String hangulToQwerty(String hangul) {
        return KoreanQwertyTypoFixer.hangulToQwerty(hangul);
    }

    // 7. Korean/CJK Spacing, Full-Width & Invisible Character Normalizer
    public static String normalizeKoreanText(String text) {
        return KoreanSpacingNormalizer.normalize(text);
    }

    public static KoreanSpacingNormalizer.Builder koreanNormalizerBuilder() {
        return KoreanSpacingNormalizer.builder();
    }

    // 8. Korean Hanja -> Hangul Reading Mapper (with Dueum-beopchik)
    public static String hanjaToHangul(String text) {
        return KoreanHanjaMapper.convert(text);
    }

    public static boolean containsHanja(String text) {
        return KoreanHanjaMapper.containsHanja(text);
    }

    public static KoreanHanjaMapper.Builder hanjaMapperBuilder() {
        return KoreanHanjaMapper.builder();
    }

    // 9. Evasion-Resistant Profanity / Banned-Word Trie Filter
    public static ProfanityTrieFilter newProfanityFilter(Collection<String> bannedWords) {
        return ProfanityTrieFilter.of(bannedWords);
    }

    public static ProfanityTrieFilter.Builder profanityFilterBuilder() {
        return ProfanityTrieFilter.builder();
    }

    // 10. Unicode NFKC & Confusable Homoglyph Guard
    public static String normalizeNfkc(String text) {
        return UnicodeConfusableGuard.normalizeNfkc(text);
    }

    public static String confusableSkeleton(String text) {
        return UnicodeConfusableGuard.toSkeleton(text);
    }

    public static boolean areConfusable(String a, String b) {
        return UnicodeConfusableGuard.areConfusable(a, b);
    }

    public static ConfusableAnalysis analyzeConfusables(String text) {
        return UnicodeConfusableGuard.analyze(text);
    }

    public static boolean isSafeLatinIdentifier(String identifier) {
        return UnicodeConfusableGuard.isSafeLatinIdentifier(identifier);
    }

    // 11. Unicode Grapheme Cluster Splitter & Slicer
    public static List<String> splitGraphemes(String text) {
        return GraphemeClusterSplitter.split(text);
    }

    public static int countGraphemes(String text) {
        return GraphemeClusterSplitter.count(text);
    }

    public static String substringGraphemes(String text, int startGrapheme, int endGrapheme) {
        return GraphemeClusterSplitter.substring(text, startGrapheme, endGrapheme);
    }

    public static String truncateGraphemes(String text, int maxGraphemes, String ellipsis) {
        return GraphemeClusterSplitter.truncate(text, maxGraphemes, ellipsis);
    }

    public static String reverseGraphemes(String text) {
        return GraphemeClusterSplitter.reverse(text);
    }

    // 12. Emoji Detector, Stripper & :shortcode: Codec
    public static boolean containsEmoji(String text) {
        return EmojiShortcodeCodec.containsEmoji(text);
    }

    public static String stripEmojis(String text) {
        return EmojiShortcodeCodec.strip(text);
    }

    public static String emojisToShortcodes(String text) {
        return EmojiShortcodeCodec.encodeShortcodes(text);
    }

    public static String shortcodesToEmojis(String text) {
        return EmojiShortcodeCodec.decodeShortcodes(text);
    }

    public static EmojiShortcodeCodec.Builder emojiCodecBuilder() {
        return EmojiShortcodeCodec.builder();
    }

    // 13. CJK / East Asian Terminal Display Width Calculator
    public static int displayWidth(String text) {
        return CjkDisplayWidth.displayWidth(text);
    }

    public static String padRightDisplay(String text, int targetWidth) {
        return CjkDisplayWidth.padRight(text, targetWidth);
    }

    public static String padLeftDisplay(String text, int targetWidth) {
        return CjkDisplayWidth.padLeft(text, targetWidth);
    }

    public static String truncateDisplayWidth(String text, int maxWidth, String ellipsis) {
        return CjkDisplayWidth.truncate(text, maxWidth, ellipsis);
    }

    // 14. Knuth-Plass Balanced Word Wrapper
    public static String wordWrap(String text, int maxWidth) {
        return KnuthPlassWordWrapper.wrap(text, maxWidth);
    }

    public static List<String> wordWrapLines(String text, int maxWidth) {
        return KnuthPlassWordWrapper.wrapLines(text, maxWidth);
    }

    public static String wordWrapGreedy(String text, int maxWidth) {
        return KnuthPlassWordWrapper.wrapGreedy(text, maxWidth);
    }

    public static KnuthPlassWordWrapper.Builder wordWrapperBuilder() {
        return KnuthPlassWordWrapper.builder();
    }

    // 15. ANSI Escape Stripper, Span Parser & Styler
    public static String stripAnsi(String text) {
        return AnsiEscapeUtils.strip(text);
    }

    public static boolean containsAnsi(String text) {
        return AnsiEscapeUtils.containsAnsi(text);
    }

    public static List<AnsiSpan> parseAnsiSpans(String text) {
        return AnsiEscapeUtils.parseSpans(text);
    }

    public static AnsiStyler ansiStyle() {
        return AnsiEscapeUtils.style();
    }

    // 16. ReDoS-safe Wildcard DP Matcher (Batch 4)
    public static boolean matchesWildcard(String text, String pattern) {
        return com.msp.text.wildcard.WildcardDpMatcher.matches(text, pattern);
    }

    // 17. Z-Algorithm Linear Pattern Search (Batch 4)
    public static List<Integer> zSearchAll(String text, String pattern) {
        return com.msp.text.zalgo.ZAlgorithmSearch.findAll(text, pattern);
    }

    // 18. Manacher O(N) Palindrome Finder (Batch 4)
    public static com.msp.text.manacher.ManacherPalindromeFinder.PalindromeSpan longestPalindrome(String text) {
        return com.msp.text.manacher.ManacherPalindromeFinder.longestPalindrome(text);
    }

    // 19. SymSpell Fast Typo Corrector (Batch 4)
    public static com.msp.text.symspell.SymSpellCorrector newSymSpell(int maxEditDistance) {
        return new com.msp.text.symspell.SymSpellCorrector(maxEditDistance);
    }

    // 20. Compact Double-Array Trie (Batch 4)
    public static com.msp.text.datrie.DoubleArrayTrie buildDoubleArrayTrie(List<String> words) {
        return com.msp.text.datrie.DoubleArrayTrie.build(words);
    }

    // 21. Ternary Search Tree Dictionary (Batch 5)
    public static <V> com.msp.text.tst.TernarySearchTreeDict<V> newTernarySearchTree() {
        return new com.msp.text.tst.TernarySearchTreeDict<>();
    }

    // 22. Minimal DAWG Automaton (Batch 5)
    public static com.msp.text.dawg.DawgMinimalAutomaton buildDawg(java.util.Collection<String> words) {
        return com.msp.text.dawg.DawgMinimalAutomaton.fromWords(words);
    }

    // 23. English Porter Stemmer (Batch 5)
    public static String stemEnglish(String word) {
        return com.msp.text.stemmer.PorterStemmerEnglish.stem(word);
    }

    // 24. Multilingual Stopword Filter (Batch 5)
    public static List<String> filterStopwordsEnKo(String text) {
        return com.msp.text.stopword.MultilangStopwordFilter.defaultEnKo(List.of()).tokenizeAndFilter(text);
    }

    // 25. TF-IDF Document Vectorizer (Batch 5)
    public static com.msp.text.tfidf.TfIdfVectorizer newTfIdfVectorizer() {
        return new com.msp.text.tfidf.TfIdfVectorizer();
    }

    // 26. TextRank Sentence Summarizer (Batch 6)
    public static List<com.msp.text.textrank.TextRankSummarizer.RankedSentence> summarizeTextRank(
            List<String> sentences, int topK) {
        return com.msp.text.textrank.TextRankSummarizer.summarize(sentences, topK);
    }

    // 27. RAKE Keyword Extractor (Batch 6)
    public static List<com.msp.text.rake.RakeKeywordExtractor.KeywordPhrase> extractRakeKeywords(String text, int topK) {
        return new com.msp.text.rake.RakeKeywordExtractor().extract(text, topK);
    }

    // 28. Sentence Boundary Splitter (Batch 6)
    public static List<String> splitSentences(String text) {
        return com.msp.text.sentences.SentenceBoundarySplitter.split(text);
    }

    // 29. Language Trigram Detector (Batch 6)
    public static com.msp.text.langdetect.LanguageTrigramDetector.DetectionResult detectLanguage(String text) {
        return com.msp.text.langdetect.LanguageTrigramDetector.detect(text);
    }

    // 30. Readability Score Analyzer (Batch 6)
    public static com.msp.text.readability.ReadabilityScoreAnalyzer.ReadabilityMetrics analyzeReadability(String text) {
        return com.msp.text.readability.ReadabilityScoreAnalyzer.analyze(text);
    }

    // 31. Markdown Frontmatter Parser (Batch 7)
    public static com.msp.text.frontmatter.MarkdownFrontmatterParser.ParsedDocument parseMarkdownFrontmatter(String markdown) {
        return com.msp.text.frontmatter.MarkdownFrontmatterParser.parse(markdown);
    }

    // 32. Markdown to Plain Stripper (Batch 7)
    public static String stripMarkdownToPlain(String markdown) {
        return com.msp.text.mdstrip.MarkdownToPlainStripper.strip(markdown);
    }

    // 33. Markdown Link Auditor (Batch 7)
    public static com.msp.text.mdlinks.MarkdownLinkAuditor.AuditReport auditMarkdownLinks(String markdown) {
        return com.msp.text.mdlinks.MarkdownLinkAuditor.audit(markdown);
    }

    // 34. HTML Text Excerpt Generator (Batch 7)
    public static String generateHtmlExcerpt(String html, String query, int maxLength) {
        return com.msp.text.htmlexcerpt.HtmlTextExcerptGenerator.generateExcerpt(html, query, maxLength);
    }

    // 35. PII Regex Scanner & Redactor (Batch 7)
    public static String redactPii(String text) {
        return com.msp.text.piiredactor.PiiRegexScannerRedactor.redact(text);
    }

    // 36–40. Batch 8 Expansion
    public static String redactLeakedSecrets(String text) {
        return com.msp.text.secretscan.SecretTokenLeakScanner.redactAll(text);
    }

    public static com.msp.text.grok.LogGrokPatternMatcher compileGrok(String grokExpression) {
        return com.msp.text.grok.LogGrokPatternMatcher.compile(grokExpression);
    }

    public static com.msp.text.drain.LogDrainTemplateMiner newDrainTemplateMiner(double similarityThreshold) {
        return new com.msp.text.drain.LogDrainTemplateMiner(similarityThreshold);
    }

    public static com.msp.text.csvsniff.CsvDialectAutoSniffer.CsvDialect sniffCsvDialect(String sample) {
        return com.msp.text.csvsniff.CsvDialectAutoSniffer.sniff(sample);
    }

    public static String pluralizeEnglish(String word) {
        return com.msp.text.pluralize.EnglishPluralizer.pluralize(word);
    }

    public static String singularizeEnglish(String word) {
        return com.msp.text.pluralize.EnglishPluralizer.singularize(word);
    }

    // 41–45. Batch 9 Expansion
    public static long parseKoreanNumberWords(String koreanNumberWords) {
        return com.msp.text.numwords.HumanNumberWordParser.parseKorean(koreanNumberWords);
    }

    public static String toRomanNumeral(int value) {
        return com.msp.text.roman.RomanNumeralCodec.toRoman(value);
    }

    public static String encodeExtendedMorse(String text) {
        return com.msp.text.morseext.ExtendedMorseProsignCodec.encode(text);
    }

    public static List<String> encodeNatoPhonetic(String text) {
        return com.msp.text.nato.NatoPhoneticAlphabetCodec.encode(text);
    }

    public static String encodeBraille(String text) {
        return com.msp.text.braille.BrailleUnicodeCodec.encode(text);
    }

    // 46–50. Batch 10 Expansion
    public static com.msp.text.bpe.BpeSubwordTokenizerLite trainBpeTokenizer(List<String> corpus, int numMerges) {
        return com.msp.text.bpe.BpeSubwordTokenizerLite.train(corpus, numMerges);
    }

    public static int estimateLlmTokens(String text) {
        return com.msp.text.llmtoken.LlmTokenBudgetEstimator.estimateTokens(text);
    }

    public static List<com.msp.text.semchunk.SemanticChunkSplitter.TextChunk> splitSemanticChunks(
            String text, int maxChunkChars, int overlapChars) {
        return com.msp.text.semchunk.SemanticChunkSplitter.split(text, maxChunkChars, overlapChars);
    }

    public static com.msp.text.lcsubstr.LongestCommonSubstringMatcher.MatchResult longestCommonSubstring(
            String a, String b) {
        return com.msp.text.lcsubstr.LongestCommonSubstringMatcher.find(a, b);
    }

    public static List<com.msp.text.patiencediff.PatienceDiffAlgorithm.DiffLine> patienceDiff(
            List<String> a, List<String> b) {
        return com.msp.text.patiencediff.PatienceDiffAlgorithm.diff(a, b);
    }
}
