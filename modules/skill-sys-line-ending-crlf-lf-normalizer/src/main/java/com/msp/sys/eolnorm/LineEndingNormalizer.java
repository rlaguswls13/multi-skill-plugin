package com.msp.sys.eolnorm;

import java.util.Objects;

/**
 * Detects and normalizes CRLF, LF, and CR line endings across text content.
 */
public final class LineEndingNormalizer {

    public enum LineEnding {
        LF("\n"),
        CRLF("\r\n"),
        CR("\r"),
        MIXED("\n"),
        NONE("");

        private final String sequence;

        LineEnding(String sequence) {
            this.sequence = sequence;
        }

        public String sequence() {
            return sequence;
        }
    }

    private LineEndingNormalizer() {
    }

    public static LineEnding detect(String text) {
        Objects.requireNonNull(text, "text must not be null");
        boolean hasCrlf = false, hasLf = false, hasCr = false;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c == '\r') {
                if (i + 1 < text.length() && text.charAt(i + 1) == '\n') {
                    hasCrlf = true;
                    i++;
                } else {
                    hasCr = true;
                }
            } else if (c == '\n') {
                hasLf = true;
            }
        }
        int kinds = (hasCrlf ? 1 : 0) + (hasLf ? 1 : 0) + (hasCr ? 1 : 0);
        if (kinds == 0) return LineEnding.NONE;
        if (kinds > 1) return LineEnding.MIXED;
        if (hasCrlf) return LineEnding.CRLF;
        return hasLf ? LineEnding.LF : LineEnding.CR;
    }

    public static String normalize(String text, LineEnding target) {
        Objects.requireNonNull(text, "text must not be null");
        Objects.requireNonNull(target, "target must not be null");
        if (target == LineEnding.MIXED || target == LineEnding.NONE) {
            throw new IllegalArgumentException("Target must be LF, CRLF, or CR");
        }
        StringBuilder sb = new StringBuilder(text.length());
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c == '\r') {
                if (i + 1 < text.length() && text.charAt(i + 1) == '\n') {
                    i++;
                }
                sb.append(target.sequence());
            } else if (c == '\n') {
                sb.append(target.sequence());
            } else {
                sb.append(c);
            }
        }
        return sb.toString();
    }
}
