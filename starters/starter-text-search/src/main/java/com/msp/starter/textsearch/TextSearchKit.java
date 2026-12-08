package com.msp.starter.textsearch;

import com.msp.text.bktree.BkTree;
import com.msp.text.bktree.LevenshteinDistance;
import com.msp.text.glob.GlobPattern;
import com.msp.text.jamo.KoreanJamoDecomposer;
import com.msp.text.logfmt.LogfmtCodec;
import com.msp.text.naturalsort.NaturalAlphanumComparator;

import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

/**
 * Unified Facade Kit for {@code starter-text-search} (Group G07 — Text, Search, NLP & Pattern Matching).
 * Exposes zero-dependency Java 21 helpers across all 5 bundled skills:
 * <ul>
 *   <li>Korean Hangul Jamo decomposition, composition, Choseong extraction &amp; partial Jamo search</li>
 *   <li>Gitignore-style Glob pattern compilation &amp; matching (ReDoS-free)</li>
 *   <li>BK-Tree Levenshtein edit distance fuzzy dictionary &amp; spell-checker</li>
 *   <li>Structured {@code logfmt} parser &amp; serializer</li>
 *   <li>Human-friendly natural alphanumeric comparator &amp; sorter</li>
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
}
