package com.msp.text.profanity;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Evasion-resistant profanity and banned-word Trie filter.
 * <p>
 * Detects obfuscated words where users insert spaces, dots, digits, zero-width characters,
 * or special symbols between characters (e.g. {@code "불.법12도*박"} matching {@code "불법도박"}),
 * supports case-insensitive matching, allow-list (whitelist) false-positive exemptions,
 * exact original-text span reporting, and customizable masking.
 */
public final class ProfanityTrieFilter {

    private static final class TrieNode {
        final Map<Character, TrieNode> children = new HashMap<>();
        String terminalWord;
    }

    private final TrieNode root;
    private final Set<String> allowList;
    private final boolean ignoreObfuscationChars;
    private final boolean ignoreDigits;
    private final char defaultMaskChar;

    private ProfanityTrieFilter(Builder builder) {
        this.root = new TrieNode();
        this.ignoreObfuscationChars = builder.ignoreObfuscationChars;
        this.ignoreDigits = builder.ignoreDigits;
        this.defaultMaskChar = builder.defaultMaskChar;
        this.allowList = Collections.unmodifiableSet(new HashSet<>(builder.allowList));

        for (String rawWord : builder.words) {
            insert(rawWord);
        }
    }

    public static Builder builder() {
        return new Builder();
    }

    public static ProfanityTrieFilter of(Collection<String> bannedWords) {
        return builder().addWords(bannedWords).build();
    }

    private void insert(String rawWord) {
        if (rawWord == null) {
            return;
        }
        String trimmed = rawWord.trim();
        if (trimmed.isEmpty()) {
            return;
        }
        TrieNode node = root;
        for (int i = 0; i < trimmed.length(); i++) {
            char ch = Character.toLowerCase(trimmed.charAt(i));
            if (Character.isWhitespace(ch)) {
                continue;
            }
            node = node.children.computeIfAbsent(ch, k -> new TrieNode());
        }
        if (node != root) {
            node.terminalWord = trimmed;
        }
    }

    /**
     * Returns {@code true} if {@code text} contains at least one banned word (including obfuscated forms).
     */
    public boolean containsProfanity(String text) {
        return !findMatches(text).isEmpty();
    }

    /**
     * Finds all non-overlapping banned-word matches in {@code text}, preferring the longest match
     * at each starting index and returning exact {@code [start, end)} spans in the original string.
     */
    public List<ProfanityMatch> findMatches(String text) {
        Objects.requireNonNull(text, "text must not be null");
        if (text.isEmpty() || root.children.isEmpty()) {
            return List.of();
        }

        List<int[]> allowedSpans = computeAllowedSpans(text);
        List<ProfanityMatch> matches = new ArrayList<>();
        int n = text.length();
        int i = 0;

        while (i < n) {
            char first = Character.toLowerCase(text.charAt(i));
            TrieNode next = root.children.get(first);
            if (next == null) {
                i++;
                continue;
            }

            TrieNode current = next;
            String bestWord = current.terminalWord;
            int bestEnd = (bestWord != null) ? (i + 1) : -1;

            int j = i + 1;
            while (j < n) {
                char rawCh = text.charAt(j);
                char lowerCh = Character.toLowerCase(rawCh);
                TrieNode child = current.children.get(lowerCh);
                if (child != null) {
                    current = child;
                    if (current.terminalWord != null) {
                        bestWord = current.terminalWord;
                        bestEnd = j + 1;
                    }
                    j++;
                } else if (isSkippableObfuscation(rawCh)) {
                    j++;
                } else {
                    break;
                }
            }

            if (bestWord != null && !isCoveredByAllowList(i, bestEnd, allowedSpans)) {
                matches.add(new ProfanityMatch(bestWord, text.substring(i, bestEnd), i, bestEnd));
                i = bestEnd;
            } else {
                i++;
            }
        }
        return Collections.unmodifiableList(matches);
    }

    /**
     * Masks all detected banned-word spans in {@code text} using the filter's default mask character.
     */
    public String mask(String text) {
        return mask(text, defaultMaskChar);
    }

    /**
     * Masks all detected banned-word spans in {@code text} using {@code maskChar}.
     */
    public String mask(String text, char maskChar) {
        Objects.requireNonNull(text, "text must not be null");
        List<ProfanityMatch> matches = findMatches(text);
        if (matches.isEmpty()) {
            return text;
        }
        char[] chars = text.toCharArray();
        for (ProfanityMatch match : matches) {
            for (int idx = match.start(); idx < match.end(); idx++) {
                chars[idx] = maskChar;
            }
        }
        return new String(chars);
    }

    private boolean isSkippableObfuscation(char ch) {
        if (!ignoreObfuscationChars) {
            return false;
        }
        if (Character.isWhitespace(ch) || ch == '\u200B' || ch == '\u200C' || ch == '\u200D' || ch == '\uFEFF') {
            return true;
        }
        if (ignoreDigits && Character.isDigit(ch)) {
            return true;
        }
        int type = Character.getType(ch);
        return type == Character.CONNECTOR_PUNCTUATION
                || type == Character.DASH_PUNCTUATION
                || type == Character.START_PUNCTUATION
                || type == Character.END_PUNCTUATION
                || type == Character.OTHER_PUNCTUATION
                || type == Character.MATH_SYMBOL
                || type == Character.CURRENCY_SYMBOL
                || type == Character.MODIFIER_SYMBOL
                || type == Character.OTHER_SYMBOL
                || type == Character.FORMAT;
    }

    private List<int[]> computeAllowedSpans(String text) {
        if (allowList.isEmpty()) {
            return List.of();
        }
        String lower = text.toLowerCase(Locale.ROOT);
        List<int[]> spans = new ArrayList<>();
        for (String allowed : allowList) {
            int from = 0;
            while (true) {
                int idx = lower.indexOf(allowed, from);
                if (idx < 0) {
                    break;
                }
                spans.add(new int[]{idx, idx + allowed.length()});
                from = idx + 1;
            }
        }
        return spans;
    }

    private static boolean isCoveredByAllowList(int start, int end, List<int[]> allowedSpans) {
        for (int[] span : allowedSpans) {
            if (start >= span[0] && end <= span[1]) {
                return true;
            }
        }
        return false;
    }

    public static final class Builder {
        private final List<String> words = new ArrayList<>();
        private final Set<String> allowList = new HashSet<>();
        private boolean ignoreObfuscationChars = true;
        private boolean ignoreDigits = true;
        private char defaultMaskChar = '*';

        private Builder() {
        }

        public Builder addWord(String word) {
            Objects.requireNonNull(word, "word must not be null");
            this.words.add(word);
            return this;
        }

        public Builder addWords(Collection<String> words) {
            Objects.requireNonNull(words, "words must not be null");
            for (String w : words) {
                addWord(w);
            }
            return this;
        }

        public Builder allowWord(String allowedWord) {
            Objects.requireNonNull(allowedWord, "allowedWord must not be null");
            String normalized = allowedWord.trim().toLowerCase(Locale.ROOT);
            if (!normalized.isEmpty()) {
                this.allowList.add(normalized);
            }
            return this;
        }

        public Builder allowWords(Collection<String> allowedWords) {
            Objects.requireNonNull(allowedWords, "allowedWords must not be null");
            for (String w : allowedWords) {
                allowWord(w);
            }
            return this;
        }

        public Builder ignoreObfuscationChars(boolean enabled) {
            this.ignoreObfuscationChars = enabled;
            return this;
        }

        public Builder ignoreDigits(boolean enabled) {
            this.ignoreDigits = enabled;
            return this;
        }

        public Builder defaultMaskChar(char maskChar) {
            this.defaultMaskChar = maskChar;
            return this;
        }

        public ProfanityTrieFilter build() {
            return new ProfanityTrieFilter(this);
        }
    }
}
