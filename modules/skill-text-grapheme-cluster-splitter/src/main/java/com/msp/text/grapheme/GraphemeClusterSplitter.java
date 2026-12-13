package com.msp.text.grapheme;

import java.text.BreakIterator;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

/**
 * Unicode grapheme cluster splitter, counter, slicer, truncator, and reverser.
 * <p>
 * Combines {@link BreakIterator#getCharacterInstance(Locale)} with explicit UAX #29
 * extended grapheme cluster rules so that ZWJ emoji sequences (e.g. family, technologist,
 * rainbow flag), regional indicator flag pairs (e.g. 🇰🇷🇺🇸), skin-tone modifiers,
 * keycap sequences (e.g. 1️⃣), combining diacritics (e.g. e + U+0301), Hangul Jamo,
 * and CRLF pairs are never split mid-cluster across JVMs or operating systems.
 */
public final class GraphemeClusterSplitter {

    private static final int ZWJ = 0x200D;
    private static final int VS16 = 0xFE0F;
    private static final int COMBINING_ENCLOSING_KEYCAP = 0x20E3;

    private GraphemeClusterSplitter() {
    }

    /**
     * Splits the given text into an unmodifiable list of Unicode grapheme clusters.
     */
    public static List<String> split(String text) {
        Objects.requireNonNull(text, "text must not be null");
        if (text.isEmpty()) {
            return List.of();
        }

        // Step 1: Collect base clusters using BreakIterator(Locale.ROOT)
        BreakIterator iterator = BreakIterator.getCharacterInstance(Locale.ROOT);
        iterator.setText(text);

        List<String> rawClusters = new ArrayList<>();
        int start = iterator.first();
        for (int end = iterator.next(); end != BreakIterator.DONE; start = end, end = iterator.next()) {
            rawClusters.add(text.substring(start, end));
        }

        // Step 2: Normalize / merge extended grapheme sequences (ZWJ, RI pairs, skin tones, VS, keycaps, combining marks)
        List<String> merged = new ArrayList<>(rawClusters.size());
        int consecutiveRiCount = 0;

        for (String cluster : rawClusters) {
            if (cluster.isEmpty()) {
                continue;
            }
            int firstCp = cluster.codePointAt(0);

            // Handle Regional Indicator sequences deterministically in pairs (e.g. 🇰🇷🇺🇸 -> [🇰🇷, 🇺🇸])
            if (isAllRegionalIndicators(cluster)) {
                int offset = 0;
                while (offset < cluster.length()) {
                    int cp = cluster.codePointAt(offset);
                    int charCount = Character.charCount(cp);
                    String singleRi = cluster.substring(offset, offset + charCount);
                    if (consecutiveRiCount % 2 == 1 && !merged.isEmpty()) {
                        int lastIdx = merged.size() - 1;
                        merged.set(lastIdx, merged.get(lastIdx) + singleRi);
                    } else {
                        merged.add(singleRi);
                    }
                    consecutiveRiCount++;
                    offset += charCount;
                }
                continue;
            }

            consecutiveRiCount = 0;

            if (!merged.isEmpty()) {
                String prev = merged.get(merged.size() - 1);
                int prevLastCp = lastCodePoint(prev);

                // Merge if previous ended with ZWJ, or current starts with ZWJ / extender / skin tone / tag / keycap
                boolean shouldMerge = prevLastCp == ZWJ
                        || firstCp == ZWJ
                        || isExtendOrModifier(firstCp)
                        || (firstCp == COMBINING_ENCLOSING_KEYCAP && isKeycapBase(prev))
                        || (prev.equals("\r") && cluster.equals("\n"));

                if (shouldMerge) {
                    merged.set(merged.size() - 1, prev + cluster);
                    continue;
                }
            }

            merged.add(cluster);
        }

        return Collections.unmodifiableList(merged);
    }

    /**
     * Counts the number of grapheme clusters in {@code text}.
     */
    public static int count(String text) {
        return split(text).size();
    }

    /**
     * Returns the grapheme cluster at the given 0-based grapheme index.
     */
    public static String graphemeAt(String text, int index) {
        List<String> clusters = split(text);
        if (index < 0 || index >= clusters.size()) {
            throw new IndexOutOfBoundsException("Grapheme index out of range: " + index + " (size=" + clusters.size() + ")");
        }
        return clusters.get(index);
    }

    /**
     * Returns a substring starting at {@code startGrapheme} (inclusive) to the end of {@code text}.
     */
    public static String substring(String text, int startGrapheme) {
        List<String> clusters = split(text);
        return sliceClusters(clusters, startGrapheme, clusters.size());
    }

    /**
     * Returns a substring from {@code startGrapheme} (inclusive) to {@code endGrapheme} (exclusive).
     */
    public static String substring(String text, int startGrapheme, int endGrapheme) {
        List<String> clusters = split(text);
        return sliceClusters(clusters, startGrapheme, endGrapheme);
    }

    /**
     * Truncates {@code text} to at most {@code maxGraphemes} grapheme clusters without ellipsis.
     */
    public static String truncate(String text, int maxGraphemes) {
        return truncate(text, maxGraphemes, "");
    }

    /**
     * Truncates {@code text} to at most {@code maxGraphemes} grapheme clusters, appending
     * {@code ellipsis} when truncation occurs so the total grapheme count never exceeds {@code maxGraphemes}.
     */
    public static String truncate(String text, int maxGraphemes, String ellipsis) {
        Objects.requireNonNull(text, "text must not be null");
        Objects.requireNonNull(ellipsis, "ellipsis must not be null");
        if (maxGraphemes < 0) {
            throw new IllegalArgumentException("maxGraphemes must be >= 0: " + maxGraphemes);
        }
        if (maxGraphemes == 0) {
            return "";
        }

        List<String> clusters = split(text);
        if (clusters.size() <= maxGraphemes) {
            return text;
        }

        List<String> ellipsisClusters = split(ellipsis);
        if (ellipsisClusters.size() >= maxGraphemes) {
            return sliceClusters(ellipsisClusters, 0, maxGraphemes);
        }

        int keep = maxGraphemes - ellipsisClusters.size();
        return sliceClusters(clusters, 0, keep) + ellipsis;
    }

    /**
     * Reverses {@code text} by grapheme clusters, preserving multi-code-point emojis,
     * combining diacritics, and flags intact.
     */
    public static String reverse(String text) {
        List<String> clusters = split(text);
        if (clusters.size() <= 1) {
            return text;
        }
        StringBuilder sb = new StringBuilder(text.length());
        for (int i = clusters.size() - 1; i >= 0; i--) {
            sb.append(clusters.get(i));
        }
        return sb.toString();
    }

    private static String sliceClusters(List<String> clusters, int start, int end) {
        if (start < 0 || end < start || end > clusters.size()) {
            throw new IndexOutOfBoundsException(
                    "Invalid grapheme range [" + start + ", " + end + ") for size " + clusters.size());
        }
        if (start == end) {
            return "";
        }
        StringBuilder sb = new StringBuilder();
        for (int i = start; i < end; i++) {
            sb.append(clusters.get(i));
        }
        return sb.toString();
    }

    private static boolean isRegionalIndicator(int cp) {
        return cp >= 0x1F1E6 && cp <= 0x1F1FF;
    }

    private static boolean isAllRegionalIndicators(String cluster) {
        int offset = 0;
        while (offset < cluster.length()) {
            int cp = cluster.codePointAt(offset);
            if (!isRegionalIndicator(cp)) {
                return false;
            }
            offset += Character.charCount(cp);
        }
        return true;
    }

    private static boolean isExtendOrModifier(int cp) {
        int type = Character.getType(cp);
        if (type == Character.NON_SPACING_MARK
                || type == Character.COMBINING_SPACING_MARK
                || type == Character.ENCLOSING_MARK) {
            return true;
        }
        // Variation selectors (VS1..VS16 and VS17..VS256)
        if ((cp >= 0xFE00 && cp <= 0xFE0F) || (cp >= 0xE0100 && cp <= 0xE01EF)) {
            return true;
        }
        // Emoji Fitzpatrick skin tone modifiers
        if (cp >= 0x1F3FB && cp <= 0x1F3FF) {
            return true;
        }
        // Emoji tag characters (used in subdivision flags like England/Scotland/Wales)
        return cp >= 0xE0020 && cp <= 0xE007F;
    }

    private static boolean isKeycapBase(String prev) {
        int cp = prev.codePointAt(0);
        boolean validBase = (cp >= '0' && cp <= '9') || cp == '#' || cp == '*';
        if (!validBase) {
            return false;
        }
        if (prev.length() == 1) {
            return true;
        }
        return prev.length() == 2 && prev.charAt(1) == VS16;
    }

    private static int lastCodePoint(String s) {
        return Character.codePointBefore(s, s.length());
    }
}
