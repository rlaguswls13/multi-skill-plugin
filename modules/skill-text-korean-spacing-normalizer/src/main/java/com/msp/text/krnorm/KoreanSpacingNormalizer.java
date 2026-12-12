package com.msp.text.krnorm;

import java.text.Normalizer;
import java.util.Objects;

/**
 * Korean/CJK text normalizer that collapses redundant whitespace, converts full-width ASCII
 * ({@code ＡＢＣ１２３}) and ideographic spaces ({@code U+3000}) to half-width equivalents,
 * normalizes typographic smart quotes and dashes, strips invisible control/zero-width characters,
 * and optionally normalizes decomposed Hangul (NFD) to NFC.
 */
public final class KoreanSpacingNormalizer {

    private static final KoreanSpacingNormalizer DEFAULT_INSTANCE = builder().build();

    private final boolean stripInvisibleChars;
    private final boolean fullWidthToHalfWidth;
    private final boolean normalizeQuotesAndDashes;
    private final boolean collapseWhitespace;
    private final boolean preserveNewlines;
    private final boolean normalizeNfc;

    private KoreanSpacingNormalizer(Builder builder) {
        this.stripInvisibleChars = builder.stripInvisibleChars;
        this.fullWidthToHalfWidth = builder.fullWidthToHalfWidth;
        this.normalizeQuotesAndDashes = builder.normalizeQuotesAndDashes;
        this.collapseWhitespace = builder.collapseWhitespace;
        this.preserveNewlines = builder.preserveNewlines;
        this.normalizeNfc = builder.normalizeNfc;
    }

    public static KoreanSpacingNormalizer defaults() {
        return DEFAULT_INSTANCE;
    }

    public static Builder builder() {
        return new Builder();
    }

    /**
     * Normalizes the given text using the default configuration.
     */
    public static String normalize(String text) {
        return DEFAULT_INSTANCE.apply(text);
    }

    /**
     * Converts full-width ASCII characters ({@code U+FF01..U+FF5E}) and ideographic spaces
     * ({@code U+3000}) to their half-width ASCII counterparts.
     */
    public static String toHalfWidth(String text) {
        Objects.requireNonNull(text, "text must not be null");
        StringBuilder out = new StringBuilder(text.length());
        for (int i = 0; i < text.length(); i++) {
            out.append(convertHalfWidth(text.charAt(i)));
        }
        return out.toString();
    }

    /**
     * Removes zero-width characters, soft hyphens, BiDi control characters, and non-whitespace
     * ISO/ASCII control characters.
     */
    public static String stripInvisible(String text) {
        Objects.requireNonNull(text, "text must not be null");
        StringBuilder out = new StringBuilder(text.length());
        for (int i = 0; i < text.length(); i++) {
            char ch = text.charAt(i);
            if (!isInvisibleControl(ch)) {
                out.append(ch);
            }
        }
        return out.toString();
    }

    /**
     * Normalizes curly/smart quotes and Unicode dashes/minus signs into plain ASCII quotes and hyphens.
     */
    public static String normalizeQuotesAndDashes(String text) {
        Objects.requireNonNull(text, "text must not be null");
        StringBuilder out = new StringBuilder(text.length());
        for (int i = 0; i < text.length(); i++) {
            out.append(convertQuoteOrDash(text.charAt(i)));
        }
        return out.toString();
    }

    /**
     * Applies this normalizer's configured pipeline to {@code text}.
     */
    public String apply(String text) {
        Objects.requireNonNull(text, "text must not be null");
        if (text.isEmpty()) {
            return "";
        }

        String working = normalizeNfc ? Normalizer.normalize(text, Normalizer.Form.NFC) : text;

        StringBuilder transformed = new StringBuilder(working.length());
        for (int i = 0; i < working.length(); i++) {
            char ch = working.charAt(i);
            if (stripInvisibleChars && isInvisibleControl(ch)) {
                continue;
            }
            if (fullWidthToHalfWidth) {
                ch = convertHalfWidth(ch);
            }
            if (normalizeQuotesAndDashes) {
                ch = convertQuoteOrDash(ch);
            }
            transformed.append(ch);
        }

        if (!collapseWhitespace) {
            return transformed.toString();
        }
        return preserveNewlines
                ? collapsePreservingNewlines(transformed)
                : collapseAllWhitespace(transformed);
    }

    private static char convertHalfWidth(char ch) {
        if (ch == '\u3000') {
            return ' ';
        }
        if (ch >= '\uFF01' && ch <= '\uFF5E') {
            return (char) (ch - 0xFEE0);
        }
        if (ch == '\uFFE6') {
            return '\u20A9'; // Fullwidth Won -> Won sign
        }
        return ch;
    }

    private static char convertQuoteOrDash(char ch) {
        return switch (ch) {
            case '\u201C', '\u201D', '\u201E', '\u201F', '\u00AB', '\u00BB', '\u301D', '\u301E' -> '"';
            case '\u2018', '\u2019', '\u201A', '\u201B', '\u2039', '\u203A' -> '\'';
            case '\u2010', '\u2011', '\u2012', '\u2013', '\u2014', '\u2015', '\u2212' -> '-';
            default -> ch;
        };
    }

    private static boolean isInvisibleControl(char ch) {
        if (ch == '\t' || ch == '\n' || ch == '\r') {
            return false;
        }
        if (ch < 0x20 || (ch >= 0x7F && ch <= 0x9F)) {
            return true;
        }
        return switch (ch) {
            case '\u00AD', // Soft hyphen
                 '\u200B', // Zero-width space
                 '\u200C', // Zero-width non-joiner
                 '\u200D', // Zero-width joiner
                 '\u200E', // Left-to-right mark
                 '\u200F', // Right-to-left mark
                 '\u202A', '\u202B', '\u202C', '\u202D', '\u202E', // BiDi overrides
                 '\u2060', // Word joiner
                 '\u2066', '\u2067', '\u2068', '\u2069', // BiDi isolates
                 '\uFEFF'  // BOM / ZWNBSP
                    -> true;
            default -> false;
        };
    }

    private static boolean isHorizontalWhitespace(char ch) {
        return ch == ' '
                || ch == '\t'
                || ch == '\u00A0'
                || ch == '\u1680'
                || (ch >= '\u2000' && ch <= '\u200A')
                || ch == '\u202F'
                || ch == '\u205F'
                || ch == '\u3000';
    }

    private static boolean isAnyWhitespace(char ch) {
        return ch == '\n' || ch == '\r' || ch == '\f' || isHorizontalWhitespace(ch) || Character.isWhitespace(ch);
    }

    private static String collapseAllWhitespace(CharSequence input) {
        StringBuilder out = new StringBuilder(input.length());
        boolean inSpace = false;
        for (int i = 0; i < input.length(); i++) {
            char ch = input.charAt(i);
            if (isAnyWhitespace(ch)) {
                if (!out.isEmpty()) {
                    inSpace = true;
                }
            } else {
                if (inSpace) {
                    out.append(' ');
                    inSpace = false;
                }
                out.append(ch);
            }
        }
        return out.toString();
    }

    private static String collapsePreservingNewlines(CharSequence input) {
        StringBuilder out = new StringBuilder(input.length());
        StringBuilder line = new StringBuilder();
        int consecutiveNewlines = 0;

        for (int i = 0; i < input.length(); i++) {
            char ch = input.charAt(i);
            if (ch == '\r') {
                if (i + 1 < input.length() && input.charAt(i + 1) == '\n') {
                    i++;
                }
                consecutiveNewlines = flushLine(out, line, consecutiveNewlines);
            } else if (ch == '\n') {
                consecutiveNewlines = flushLine(out, line, consecutiveNewlines);
            } else {
                line.append(ch);
            }
        }
        String lastLine = collapseAllWhitespace(line);
        if (!lastLine.isEmpty()) {
            if (!out.isEmpty()) {
                int nl = Math.min(consecutiveNewlines, 2);
                for (int k = 0; k < nl; k++) {
                    out.append('\n');
                }
            }
            out.append(lastLine);
        }
        return out.toString();
    }

    private static int flushLine(StringBuilder out, StringBuilder line, int consecutiveNewlines) {
        String collapsed = collapseAllWhitespace(line);
        line.setLength(0);
        if (!collapsed.isEmpty()) {
            if (!out.isEmpty()) {
                int nl = Math.min(Math.max(consecutiveNewlines, 1), 2);
                for (int k = 0; k < nl; k++) {
                    out.append('\n');
                }
            }
            out.append(collapsed);
            return 1;
        }
        return out.isEmpty() ? 0 : consecutiveNewlines + 1;
    }

    public static final class Builder {
        private boolean stripInvisibleChars = true;
        private boolean fullWidthToHalfWidth = true;
        private boolean normalizeQuotesAndDashes = true;
        private boolean collapseWhitespace = true;
        private boolean preserveNewlines = false;
        private boolean normalizeNfc = true;

        private Builder() {
        }

        public Builder stripInvisibleChars(boolean enabled) {
            this.stripInvisibleChars = enabled;
            return this;
        }

        public Builder fullWidthToHalfWidth(boolean enabled) {
            this.fullWidthToHalfWidth = enabled;
            return this;
        }

        public Builder normalizeQuotesAndDashes(boolean enabled) {
            this.normalizeQuotesAndDashes = enabled;
            return this;
        }

        public Builder collapseWhitespace(boolean enabled) {
            this.collapseWhitespace = enabled;
            return this;
        }

        public Builder preserveNewlines(boolean enabled) {
            this.preserveNewlines = enabled;
            return this;
        }

        public Builder normalizeNfc(boolean enabled) {
            this.normalizeNfc = enabled;
            return this;
        }

        public KoreanSpacingNormalizer build() {
            return new KoreanSpacingNormalizer(this);
        }
    }
}
