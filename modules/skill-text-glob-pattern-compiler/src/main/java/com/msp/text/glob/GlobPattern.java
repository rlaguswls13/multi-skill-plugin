package com.msp.text.glob;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;

/**
 * High-performance gitignore-style glob pattern compiler and matcher supporting:
 * <ul>
 *   <li>{@code *} — zero or more non-separator characters</li>
 *   <li>{@code **} — zero or more directory segments (globstar)</li>
 *   <li>{@code ?} — any single non-separator character</li>
 *   <li>{@code [a-z]}, {@code [!0-9]}, {@code [^0-9]} — positive and negated character classes</li>
 *   <li>{@code {a,b}} — brace expansion (including nested braces)</li>
 * </ul>
 * Uses strictly polynomial-time dynamic programming ({@code O(P * S)}) with zero regex
 * backtracking, making it immune to catastrophic ReDoS attacks.
 */
public final class GlobPattern {

    private static final int MAX_BRACE_EXPANSIONS = 1024;

    private final String rawPattern;
    private final List<String> expandedPatterns;
    private final List<CompiledBranch> branches;

    private GlobPattern(String rawPattern, List<String> expandedPatterns, List<CompiledBranch> branches) {
        this.rawPattern = rawPattern;
        this.expandedPatterns = Collections.unmodifiableList(expandedPatterns);
        this.branches = branches;
    }

    /**
     * Compiles a glob pattern into an immutable, thread-safe {@link GlobPattern}.
     */
    public static GlobPattern compile(String pattern) {
        if (pattern == null || pattern.isEmpty()) {
            throw new IllegalArgumentException("Glob pattern must not be null or empty");
        }
        String normalized = normalizeSlashes(pattern);
        List<String> expanded = expandBraces(normalized);
        List<CompiledBranch> compiled = new ArrayList<>(expanded.size());
        for (String branchPattern : expanded) {
            compiled.add(compileBranch(branchPattern));
        }
        return new GlobPattern(pattern, expanded, compiled);
    }

    /**
     * Tests whether {@code path} matches this compiled glob pattern.
     */
    public boolean matches(String path) {
        if (path == null) {
            throw new IllegalArgumentException("Path must not be null");
        }
        String normalized = normalizeSlashes(path);
        String[] pathSegments = splitSegments(normalized);
        boolean trailingSlash = normalized.endsWith("/");
        for (CompiledBranch branch : branches) {
            if (branch.matches(pathSegments, trailingSlash)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Returns all paths from {@code paths} that match this glob pattern, preserving input order.
     */
    public List<String> filter(Collection<String> paths) {
        if (paths == null) {
            throw new IllegalArgumentException("Paths collection must not be null");
        }
        List<String> matched = new ArrayList<>();
        for (String p : paths) {
            if (p != null && matches(p)) {
                matched.add(p);
            }
        }
        return matched;
    }

    public String pattern() {
        return rawPattern;
    }

    public List<String> expandedPatterns() {
        return expandedPatterns;
    }

    private static String normalizeSlashes(String input) {
        return input.indexOf('\\') >= 0 ? normalizePathSeparators(input) : input;
    }

    private static String normalizePathSeparators(String input) {
        // Keep backslash escapes intact for glob meta-characters, convert path separators
        StringBuilder sb = new StringBuilder(input.length());
        for (int i = 0; i < input.length(); i++) {
            char ch = input.charAt(i);
            if (ch == '\\' && i + 1 < input.length()) {
                char next = input.charAt(i + 1);
                if (isGlobMeta(next) || next == '\\') {
                    sb.append('\\').append(next);
                    i++;
                } else {
                    sb.append('/');
                }
            } else if (ch == '\\') {
                sb.append('/');
            } else {
                sb.append(ch);
            }
        }
        return sb.toString();
    }

    private static boolean isGlobMeta(char ch) {
        return ch == '*' || ch == '?' || ch == '[' || ch == ']' || ch == '{' || ch == '}' || ch == ',';
    }

    private static List<String> expandBraces(String pattern) {
        List<String> results = new ArrayList<>();
        expandBracesRecursive(pattern, results);
        return results;
    }

    private static void expandBracesRecursive(String pattern, List<String> out) {
        if (out.size() >= MAX_BRACE_EXPANSIONS) {
            throw new IllegalArgumentException("Brace expansion exceeded limit of " + MAX_BRACE_EXPANSIONS);
        }

        int openIdx = -1;
        int closeIdx = -1;
        int depth = 0;
        boolean inClass = false;

        for (int i = 0; i < pattern.length(); i++) {
            char ch = pattern.charAt(i);
            if (ch == '\\' && i + 1 < pattern.length()) {
                i++;
                continue;
            }
            if (ch == '[' && !inClass) {
                inClass = true;
                continue;
            }
            if (ch == ']' && inClass) {
                inClass = false;
                continue;
            }
            if (inClass) {
                continue;
            }
            if (ch == '{') {
                if (depth == 0) {
                    openIdx = i;
                }
                depth++;
            } else if (ch == '}') {
                depth--;
                if (depth < 0) {
                    throw new IllegalArgumentException("Unmatched '}' in glob pattern: " + pattern);
                }
                if (depth == 0) {
                    closeIdx = i;
                    break;
                }
            }
        }

        if (depth != 0) {
            throw new IllegalArgumentException("Unclosed '{' in glob pattern: " + pattern);
        }
        if (openIdx == -1) {
            out.add(pattern);
            return;
        }

        String prefix = pattern.substring(0, openIdx);
        String body = pattern.substring(openIdx + 1, closeIdx);
        String suffix = pattern.substring(closeIdx + 1);

        List<String> options = splitTopLevelCommas(body);
        for (String option : options) {
            expandBracesRecursive(prefix + option + suffix, out);
        }
    }

    private static List<String> splitTopLevelCommas(String body) {
        List<String> parts = new ArrayList<>();
        int depth = 0;
        boolean inClass = false;
        int start = 0;

        for (int i = 0; i < body.length(); i++) {
            char ch = body.charAt(i);
            if (ch == '\\' && i + 1 < body.length()) {
                i++;
                continue;
            }
            if (ch == '[' && !inClass) {
                inClass = true;
            } else if (ch == ']' && inClass) {
                inClass = false;
            } else if (!inClass) {
                if (ch == '{') {
                    depth++;
                } else if (ch == '}') {
                    depth--;
                } else if (ch == ',' && depth == 0) {
                    parts.add(body.substring(start, i));
                    start = i + 1;
                }
            }
        }
        parts.add(body.substring(start));
        return parts;
    }

    private static String[] splitSegments(String path) {
        if (path.isEmpty()) {
            return new String[0];
        }
        List<String> segs = new ArrayList<>();
        int start = 0;
        for (int i = 0; i < path.length(); i++) {
            if (path.charAt(i) == '/') {
                if (i > start) {
                    segs.add(path.substring(start, i));
                }
                start = i + 1;
            }
        }
        if (start < path.length()) {
            segs.add(path.substring(start));
        }
        return segs.toArray(String[]::new);
    }

    private static CompiledBranch compileBranch(String pattern) {
        boolean trailingGlobstar = pattern.endsWith("/**") && !pattern.equals("**");
        String[] rawSegs = splitSegments(pattern);
        List<SegmentMatcher> matchers = new ArrayList<>(rawSegs.length);
        for (String seg : rawSegs) {
            if (seg.equals("**")) {
                matchers.add(SegmentMatcher.GLOBSTAR);
            } else {
                matchers.add(SegmentMatcher.compile(seg));
            }
        }
        return new CompiledBranch(matchers, trailingGlobstar);
    }

    private record CompiledBranch(List<SegmentMatcher> segments, boolean trailingGlobstar) {

        boolean matches(String[] pathSegments, boolean pathHasTrailingSlash) {
            int pLen = segments.size();
            int tLen = pathSegments.length;

            // If pattern ends with "/**" (e.g. "build/**"), require at least one child segment or trailing slash
            if (trailingGlobstar && pLen >= 2) {
                int prefixLen = pLen - 1;
                if (tLen < prefixLen || (tLen == prefixLen && !pathHasTrailingSlash)) {
                    return false;
                }
            }

            boolean[] prev = new boolean[tLen + 1];
            prev[0] = true;

            for (int pi = 0; pi < pLen; pi++) {
                SegmentMatcher matcher = segments.get(pi);
                boolean[] curr = new boolean[tLen + 1];
                if (matcher.isGlobstar()) {
                    curr[0] = prev[0];
                    for (int ti = 1; ti <= tLen; ti++) {
                        curr[ti] = prev[ti] || curr[ti - 1];
                    }
                } else {
                    for (int ti = 1; ti <= tLen; ti++) {
                        if (prev[ti - 1] && matcher.matchesSegment(pathSegments[ti - 1])) {
                            curr[ti] = true;
                        }
                    }
                }
                prev = curr;
            }
            return prev[tLen];
        }
    }

    private static final class SegmentMatcher {
        static final SegmentMatcher GLOBSTAR = new SegmentMatcher(null, true);

        private final List<Token> tokens;
        private final boolean globstar;

        private SegmentMatcher(List<Token> tokens, boolean globstar) {
            this.tokens = tokens;
            this.globstar = globstar;
        }

        boolean isGlobstar() {
            return globstar;
        }

        static SegmentMatcher compile(String segment) {
            List<Token> tokens = new ArrayList<>();
            int i = 0;
            while (i < segment.length()) {
                char ch = segment.charAt(i);
                if (ch == '\\' && i + 1 < segment.length()) {
                    tokens.add(new LiteralToken(segment.charAt(i + 1)));
                    i += 2;
                } else if (ch == '*') {
                    // Collapse consecutive '*' into a single STAR token
                    while (i + 1 < segment.length() && segment.charAt(i + 1) == '*') {
                        i++;
                    }
                    tokens.add(StarToken.INSTANCE);
                    i++;
                } else if (ch == '?') {
                    tokens.add(QuestionToken.INSTANCE);
                    i++;
                } else if (ch == '[') {
                    int close = findClosingBracket(segment, i + 1);
                    if (close == -1) {
                        throw new IllegalArgumentException("Unclosed character class '[' in glob segment: " + segment);
                    }
                    tokens.add(CharClassToken.parse(segment.substring(i + 1, close)));
                    i = close + 1;
                } else {
                    tokens.add(new LiteralToken(ch));
                    i++;
                }
            }
            return new SegmentMatcher(tokens, false);
        }

        private static int findClosingBracket(String seg, int start) {
            int i = start;
            if (i < seg.length() && (seg.charAt(i) == '!' || seg.charAt(i) == '^')) {
                i++;
            }
            if (i < seg.length() && seg.charAt(i) == ']') {
                i++; // literal ']' as first char in class
            }
            while (i < seg.length()) {
                if (seg.charAt(i) == '\\' && i + 1 < seg.length()) {
                    i += 2;
                    continue;
                }
                if (seg.charAt(i) == ']') {
                    return i;
                }
                i++;
            }
            return -1;
        }

        /**
         * Polynomial-time {@code O(P * S)} DP matching over segment tokens.
         */
        boolean matchesSegment(String text) {
            int pLen = tokens.size();
            int tLen = text.length();
            boolean[] prev = new boolean[tLen + 1];
            prev[0] = true;

            for (int pi = 0; pi < pLen; pi++) {
                Token token = tokens.get(pi);
                boolean[] curr = new boolean[tLen + 1];
                if (token == StarToken.INSTANCE) {
                    curr[0] = prev[0];
                    for (int ti = 1; ti <= tLen; ti++) {
                        curr[ti] = prev[ti] || curr[ti - 1];
                    }
                } else {
                    for (int ti = 1; ti <= tLen; ti++) {
                        if (prev[ti - 1] && token.matchesChar(text.charAt(ti - 1))) {
                            curr[ti] = true;
                        }
                    }
                }
                prev = curr;
            }
            return prev[tLen];
        }
    }

    private sealed interface Token permits StarToken, QuestionToken, LiteralToken, CharClassToken {
        default boolean matchesChar(char ch) {
            return false;
        }
    }

    private static final class StarToken implements Token {
        static final StarToken INSTANCE = new StarToken();
    }

    private static final class QuestionToken implements Token {
        static final QuestionToken INSTANCE = new QuestionToken();

        @Override
        public boolean matchesChar(char ch) {
            return true;
        }
    }

    private record LiteralToken(char expected) implements Token {
        @Override
        public boolean matchesChar(char ch) {
            return ch == expected;
        }
    }

    private static final class CharClassToken implements Token {
        private final boolean negated;
        private final List<CharRange> ranges;

        private CharClassToken(boolean negated, List<CharRange> ranges) {
            this.negated = negated;
            this.ranges = ranges;
        }

        static CharClassToken parse(String body) {
            if (body.isEmpty()) {
                throw new IllegalArgumentException("Empty character class '[]' in glob pattern");
            }
            boolean negated = false;
            int i = 0;
            if (body.charAt(0) == '!' || body.charAt(0) == '^') {
                negated = true;
                i = 1;
            }
            List<CharRange> ranges = new ArrayList<>();
            while (i < body.length()) {
                char start = body.charAt(i);
                if (start == '\\' && i + 1 < body.length()) {
                    start = body.charAt(i + 1);
                    i += 2;
                } else {
                    i++;
                }
                if (i + 1 < body.length() && body.charAt(i) == '-') {
                    i++; // skip '-'
                    char end = body.charAt(i);
                    if (end == '\\' && i + 1 < body.length()) {
                        end = body.charAt(i + 1);
                        i += 2;
                    } else {
                        i++;
                    }
                    if (start > end) {
                        throw new IllegalArgumentException("Invalid character range: " + start + "-" + end);
                    }
                    ranges.add(new CharRange(start, end));
                } else {
                    ranges.add(new CharRange(start, start));
                }
            }
            return new CharClassToken(negated, ranges);
        }

        @Override
        public boolean matchesChar(char ch) {
            boolean matched = false;
            for (CharRange range : ranges) {
                if (ch >= range.start && ch <= range.end) {
                    matched = true;
                    break;
                }
            }
            return negated != matched;
        }

        private record CharRange(char start, char end) {
        }
    }
}
