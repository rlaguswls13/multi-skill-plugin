package com.msp.text.wordwrap;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.function.ToIntFunction;

/**
 * Balanced word-wrap formatter implementing Knuth-Plass minimum-raggedness dynamic programming
 * (minimizing the sum of squared trailing slack across non-final lines), with greedy fallback,
 * optional long-word breaking, paragraph preservation, and pluggable width measurement.
 * <p>
 * Thread-safe and immutable once built.
 */
public final class KnuthPlassWordWrapper {

    private final int maxWidth;
    private final WordWrapMode mode;
    private final boolean breakLongWords;
    private final String lineSeparator;
    private final ToIntFunction<String> widthFunction;

    private KnuthPlassWordWrapper(Builder builder) {
        this.maxWidth = builder.maxWidth;
        this.mode = builder.mode;
        this.breakLongWords = builder.breakLongWords;
        this.lineSeparator = builder.lineSeparator;
        this.widthFunction = builder.widthFunction;
    }

    public static Builder builder() {
        return new Builder();
    }

    /**
     * Wraps {@code text} to {@code maxWidth} using optimal Knuth-Plass DP.
     */
    public static String wrap(String text, int maxWidth) {
        return builder().maxWidth(maxWidth).build().wrap(text);
    }

    /**
     * Wraps {@code text} into a list of lines using optimal Knuth-Plass DP.
     */
    public static List<String> wrapLines(String text, int maxWidth) {
        return builder().maxWidth(maxWidth).build().wrapLines(text);
    }

    /**
     * Wraps {@code text} to {@code maxWidth} using the greedy fallback strategy.
     */
    public static String wrapGreedy(String text, int maxWidth) {
        return builder().maxWidth(maxWidth).mode(WordWrapMode.GREEDY).build().wrap(text);
    }

    public int maxWidth() {
        return maxWidth;
    }

    public WordWrapMode mode() {
        return mode;
    }

    public boolean breakLongWords() {
        return breakLongWords;
    }

    /**
     * Wraps {@code text} and joins resulting lines with the configured line separator.
     */
    public String wrap(String text) {
        List<String> lines = wrapLines(text);
        return String.join(lineSeparator, lines);
    }

    /**
     * Wraps {@code text} into an unmodifiable list of lines, preserving explicit newline paragraph breaks.
     */
    public List<String> wrapLines(String text) {
        Objects.requireNonNull(text, "text must not be null");
        if (text.isEmpty()) {
            return List.of();
        }

        String normalized = text.replace("\r\n", "\n").replace("\r", "\n");
        String[] paragraphs = normalized.split("\n", -1);
        List<String> result = new ArrayList<>();

        for (String paragraph : paragraphs) {
            List<String> words = tokenizeParagraph(paragraph);
            if (words.isEmpty()) {
                result.add("");
            } else if (mode == WordWrapMode.GREEDY) {
                result.addAll(wrapParagraphGreedy(words));
            } else {
                result.addAll(wrapParagraphKnuthPlass(words));
            }
        }
        return Collections.unmodifiableList(result);
    }

    /**
     * Computes the total squared-slack raggedness penalty for a paragraph's wrapped lines
     * (excluding the final line, matching Knuth-Plass ragged-right scoring).
     */
    public long computeRaggednessCost(List<String> lines) {
        Objects.requireNonNull(lines, "lines must not be null");
        if (lines.size() <= 1) {
            return 0L;
        }
        long cost = 0L;
        for (int i = 0; i < lines.size() - 1; i++) {
            int used = widthFunction.applyAsInt(lines.get(i));
            int slack = Math.max(0, maxWidth - used);
            cost += (long) slack * slack;
        }
        return cost;
    }

    private List<String> tokenizeParagraph(String paragraph) {
        String trimmed = paragraph.trim();
        if (trimmed.isEmpty()) {
            return List.of();
        }
        String[] rawWords = trimmed.split("\\s+");
        List<String> words = new ArrayList<>(rawWords.length);
        for (String w : rawWords) {
            if (breakLongWords && widthFunction.applyAsInt(w) > maxWidth) {
                words.addAll(splitLongWord(w));
            } else {
                words.add(w);
            }
        }
        return words;
    }

    private List<String> splitLongWord(String word) {
        List<String> chunks = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        int currentWidth = 0;

        int i = 0;
        while (i < word.length()) {
            int cp = word.codePointAt(i);
            int charCount = Character.charCount(cp);
            String piece = word.substring(i, i + charCount);
            int pieceWidth = Math.max(0, widthFunction.applyAsInt(piece));

            if (current.length() > 0 && currentWidth + pieceWidth > maxWidth) {
                chunks.add(current.toString());
                current.setLength(0);
                currentWidth = 0;
            }
            current.append(piece);
            currentWidth += pieceWidth;
            i += charCount;
        }
        if (current.length() > 0) {
            chunks.add(current.toString());
        }
        return chunks;
    }

    private List<String> wrapParagraphKnuthPlass(List<String> words) {
        int n = words.size();
        int[] widths = new int[n];
        for (int i = 0; i < n; i++) {
            widths[i] = Math.max(0, widthFunction.applyAsInt(words.get(i)));
        }

        long[] dp = new long[n + 1];
        int[] nextBreak = new int[n];
        dp[n] = 0L;

        for (int i = n - 1; i >= 0; i--) {
            dp[i] = Long.MAX_VALUE;
            int lineWidth = 0;

            for (int j = i; j < n; j++) {
                lineWidth += widths[j];
                if (j > i) {
                    lineWidth += 1; // single space between words
                }
                if (j > i && lineWidth > maxWidth) {
                    break;
                }

                long penalty;
                if (j == n - 1) {
                    penalty = 0L; // last line has zero raggedness penalty
                } else {
                    int slack = Math.max(0, maxWidth - lineWidth);
                    penalty = (long) slack * slack;
                }

                long total = (dp[j + 1] == Long.MAX_VALUE) ? Long.MAX_VALUE : penalty + dp[j + 1];
                if (total < dp[i]) {
                    dp[i] = total;
                    nextBreak[i] = j + 1;
                }
            }
        }

        List<String> lines = new ArrayList<>();
        int idx = 0;
        while (idx < n) {
            int end = nextBreak[idx];
            if (end <= idx) {
                end = idx + 1;
            }
            lines.add(String.join(" ", words.subList(idx, end)));
            idx = end;
        }
        return lines;
    }

    private List<String> wrapParagraphGreedy(List<String> words) {
        List<String> lines = new ArrayList<>();
        StringBuilder line = new StringBuilder();
        int currentWidth = 0;

        for (String word : words) {
            int w = Math.max(0, widthFunction.applyAsInt(word));
            if (line.length() == 0) {
                line.append(word);
                currentWidth = w;
            } else if (currentWidth + 1 + w <= maxWidth) {
                line.append(' ').append(word);
                currentWidth += 1 + w;
            } else {
                lines.add(line.toString());
                line.setLength(0);
                line.append(word);
                currentWidth = w;
            }
        }
        if (line.length() > 0) {
            lines.add(line.toString());
        }
        return lines;
    }

    public static final class Builder {
        private int maxWidth = 80;
        private WordWrapMode mode = WordWrapMode.KNUTH_PLASS;
        private boolean breakLongWords = false;
        private String lineSeparator = "\n";
        private ToIntFunction<String> widthFunction = String::length;

        public Builder maxWidth(int maxWidth) {
            if (maxWidth <= 0) {
                throw new IllegalArgumentException("maxWidth must be > 0: " + maxWidth);
            }
            this.maxWidth = maxWidth;
            return this;
        }

        public Builder mode(WordWrapMode mode) {
            this.mode = Objects.requireNonNull(mode, "mode must not be null");
            return this;
        }

        public Builder breakLongWords(boolean breakLongWords) {
            this.breakLongWords = breakLongWords;
            return this;
        }

        public Builder lineSeparator(String lineSeparator) {
            this.lineSeparator = Objects.requireNonNull(lineSeparator, "lineSeparator must not be null");
            return this;
        }

        public Builder widthFunction(ToIntFunction<String> widthFunction) {
            this.widthFunction = Objects.requireNonNull(widthFunction, "widthFunction must not be null");
            return this;
        }

        public KnuthPlassWordWrapper build() {
            return new KnuthPlassWordWrapper(this);
        }
    }
}
