package com.msp.text.cjkwidth;

import java.util.Objects;

/**
 * Terminal East Asian display width ({@code wcwidth}-style) calculator and alignment toolkit.
 * <p>
 * Computes monospace terminal column widths:
 * <ul>
 *   <li>CJK Unified Ideographs, Hangul syllables, Kana, fullwidth forms, and wide emojis: {@code 2}</li>
 *   <li>ASCII, Latin, halfwidth Katakana ({@code U+FF61..U+FFDC}): {@code 1}</li>
 *   <li>Combining marks, zero-width joiners/spaces, variation selectors, control chars, ANSI escapes: {@code 0}</li>
 * </ul>
 */
public final class CjkDisplayWidth {

    private static final int ESC = 0x1B;
    private static final int ZWJ = 0x200D;

    private CjkDisplayWidth() {
    }

    /**
     * Returns the monospace terminal column width ({@code 0}, {@code 1}, or {@code 2})
     * of a single Unicode code point.
     */
    public static int codePointWidth(int cp) {
        if (cp < 0x20 || (cp >= 0x7F && cp < 0xA0)) {
            return 0;
        }
        if (isZeroWidth(cp)) {
            return 0;
        }
        if (isWideCodePoint(cp)) {
            return 2;
        }
        return 1;
    }

    /**
     * Computes the visible terminal display width of {@code text}, ignoring ANSI CSI/OSC escape sequences.
     */
    public static int displayWidth(String text) {
        return computeWidth(text, true);
    }

    /**
     * Computes the terminal display width of {@code text} without stripping ANSI escape sequences.
     */
    public static int rawDisplayWidth(String text) {
        return computeWidth(text, false);
    }

    /**
     * Right-pads {@code text} with spaces to reach {@code targetWidth} display columns.
     */
    public static String padRight(String text, int targetWidth) {
        return padRight(text, targetWidth, ' ');
    }

    /**
     * Right-pads {@code text} with {@code padChar} to reach {@code targetWidth} display columns.
     */
    public static String padRight(String text, int targetWidth, char padChar) {
        Objects.requireNonNull(text, "text must not be null");
        validatePadWidth(targetWidth, padChar);
        int current = displayWidth(text);
        if (current >= targetWidth) {
            return text;
        }
        int padUnit = codePointWidth(padChar);
        int count = (targetWidth - current) / padUnit;
        return text + String.valueOf(padChar).repeat(count);
    }

    /**
     * Left-pads {@code text} with spaces to reach {@code targetWidth} display columns.
     */
    public static String padLeft(String text, int targetWidth) {
        return padLeft(text, targetWidth, ' ');
    }

    /**
     * Left-pads {@code text} with {@code padChar} to reach {@code targetWidth} display columns.
     */
    public static String padLeft(String text, int targetWidth, char padChar) {
        Objects.requireNonNull(text, "text must not be null");
        validatePadWidth(targetWidth, padChar);
        int current = displayWidth(text);
        if (current >= targetWidth) {
            return text;
        }
        int padUnit = codePointWidth(padChar);
        int count = (targetWidth - current) / padUnit;
        return String.valueOf(padChar).repeat(count) + text;
    }

    /**
     * Centers {@code text} with spaces within {@code targetWidth} display columns.
     */
    public static String center(String text, int targetWidth) {
        return center(text, targetWidth, ' ');
    }

    /**
     * Centers {@code text} with {@code padChar} within {@code targetWidth} display columns.
     */
    public static String center(String text, int targetWidth, char padChar) {
        Objects.requireNonNull(text, "text must not be null");
        validatePadWidth(targetWidth, padChar);
        int current = displayWidth(text);
        if (current >= targetWidth) {
            return text;
        }
        int padUnit = codePointWidth(padChar);
        int totalUnits = (targetWidth - current) / padUnit;
        int leftUnits = totalUnits / 2;
        int rightUnits = totalUnits - leftUnits;
        String pad = String.valueOf(padChar);
        return pad.repeat(leftUnits) + text + pad.repeat(rightUnits);
    }

    /**
     * Truncates {@code text} so its visible display width does not exceed {@code maxWidth}.
     * Never splits a 2-column CJK/emoji character across the column boundary and preserves
     * ANSI reset if an ANSI escape sequence was active.
     */
    public static String truncate(String text, int maxWidth, String ellipsis) {
        Objects.requireNonNull(text, "text must not be null");
        Objects.requireNonNull(ellipsis, "ellipsis must not be null");
        if (maxWidth < 0) {
            throw new IllegalArgumentException("maxWidth must be >= 0: " + maxWidth);
        }
        if (maxWidth == 0) {
            return "";
        }
        if (displayWidth(text) <= maxWidth) {
            return text;
        }

        int ellipsisWidth = displayWidth(ellipsis);
        if (ellipsisWidth >= maxWidth) {
            return truncateRaw(ellipsis, maxWidth);
        }

        int budget = maxWidth - ellipsisWidth;
        StringBuilder out = new StringBuilder();
        int width = 0;
        boolean sawAnsi = false;
        int i = 0;
        int len = text.length();

        while (i < len) {
            if (text.charAt(i) == ESC) {
                int next = skipAnsiSequence(text, i);
                if (next > i) {
                    out.append(text, i, next);
                    sawAnsi = true;
                    i = next;
                    continue;
                }
            }

            int cp = text.codePointAt(i);
            int charCount = Character.charCount(cp);

            // Handle Regional Indicator pair as a single 2-column unit
            if (isRegionalIndicator(cp) && i + charCount < len) {
                int nextCp = text.codePointAt(i + charCount);
                if (isRegionalIndicator(nextCp)) {
                    if (width + 2 > budget) {
                        break;
                    }
                    int pairLen = charCount + Character.charCount(nextCp);
                    out.append(text, i, i + pairLen);
                    width += 2;
                    i += pairLen;
                    continue;
                }
            }

            int w = codePointWidth(cp);
            if (width + w > budget) {
                break;
            }
            out.append(text, i, i + charCount);
            width += w;
            i += charCount;

            // Attach trailing zero-width combining marks / ZWJ followers so clusters stay intact
            while (i < len) {
                int trailCp = text.codePointAt(i);
                int trailLen = Character.charCount(trailCp);
                if (trailCp == ZWJ) {
                    out.append(text, i, i + trailLen);
                    i += trailLen;
                    if (i < len) {
                        int joinedCp = text.codePointAt(i);
                        int joinedLen = Character.charCount(joinedCp);
                        out.append(text, i, i + joinedLen);
                        i += joinedLen;
                    }
                } else if (isZeroWidth(trailCp)) {
                    out.append(text, i, i + trailLen);
                    i += trailLen;
                } else {
                    break;
                }
            }
        }

        if (sawAnsi) {
            out.append("\u001B[0m");
        }
        out.append(ellipsis);
        return out.toString();
    }

    private static String truncateRaw(String text, int maxWidth) {
        StringBuilder out = new StringBuilder();
        int width = 0;
        int i = 0;
        while (i < text.length()) {
            int cp = text.codePointAt(i);
            int charCount = Character.charCount(cp);
            int w = codePointWidth(cp);
            if (width + w > maxWidth) {
                break;
            }
            out.append(text, i, i + charCount);
            width += w;
            i += charCount;
        }
        return out.toString();
    }

    private static int computeWidth(String text, boolean stripAnsi) {
        Objects.requireNonNull(text, "text must not be null");
        int width = 0;
        int len = text.length();
        int i = 0;
        boolean prevWasZwj = false;

        while (i < len) {
            if (stripAnsi && text.charAt(i) == ESC) {
                int next = skipAnsiSequence(text, i);
                if (next > i) {
                    i = next;
                    continue;
                }
            }

            int cp = text.codePointAt(i);
            int charCount = Character.charCount(cp);

            if (cp == ZWJ) {
                prevWasZwj = true;
                i += charCount;
                continue;
            }

            if (prevWasZwj) {
                // The emoji immediately following ZWJ merges into the previous glyph
                prevWasZwj = false;
                i += charCount;
                continue;
            }

            // Regional Indicator pair (flag) occupies 2 columns total
            if (isRegionalIndicator(cp) && i + charCount < len) {
                int nextCp = text.codePointAt(i + charCount);
                if (isRegionalIndicator(nextCp)) {
                    width += 2;
                    i += charCount + Character.charCount(nextCp);
                    continue;
                }
            }

            width += codePointWidth(cp);
            i += charCount;
        }
        return width;
    }

    private static int skipAnsiSequence(String text, int start) {
        int len = text.length();
        if (start + 1 >= len || text.charAt(start) != ESC) {
            return start;
        }
        char second = text.charAt(start + 1);
        if (second == '[') {
            // CSI: ESC [ params intermediates final(@..~)
            int i = start + 2;
            while (i < len) {
                char c = text.charAt(i);
                if (c >= 0x40 && c <= 0x7E) {
                    return i + 1;
                }
                i++;
            }
            return len;
        }
        if (second == ']') {
            // OSC: ESC ] ... (BEL | ESC \)
            int i = start + 2;
            while (i < len) {
                char c = text.charAt(i);
                if (c == '\u0007') {
                    return i + 1;
                }
                if (c == ESC && i + 1 < len && text.charAt(i + 1) == '\\') {
                    return i + 2;
                }
                i++;
            }
            return len;
        }
        return start;
    }

    private static void validatePadWidth(int targetWidth, char padChar) {
        if (targetWidth < 0) {
            throw new IllegalArgumentException("targetWidth must be >= 0: " + targetWidth);
        }
        if (codePointWidth(padChar) <= 0) {
            throw new IllegalArgumentException("padChar must have positive display width");
        }
    }

    private static boolean isRegionalIndicator(int cp) {
        return cp >= 0x1F1E6 && cp <= 0x1F1FF;
    }

    private static boolean isZeroWidth(int cp) {
        int type = Character.getType(cp);
        if (type == Character.NON_SPACING_MARK
                || type == Character.ENCLOSING_MARK
                || type == Character.FORMAT) {
            return true;
        }
        // Soft hyphen, variation selectors, Hangul combining Jungseong/Jongseong, Fitzpatrick skin tone modifiers
        return cp == 0x00AD
                || (cp >= 0x1160 && cp <= 0x11FF)
                || (cp >= 0xD7B0 && cp <= 0xD7FF)
                || (cp >= 0xFE00 && cp <= 0xFE0F)
                || (cp >= 0xE0100 && cp <= 0xE01EF)
                || (cp >= 0x1F3FB && cp <= 0x1F3FF);
    }

    private static boolean isWideCodePoint(int cp) {
        return (cp >= 0x1100 && cp <= 0x115F)     // Hangul Jamo init. consonants
                || cp == 0x2329 || cp == 0x232A
                || (cp >= 0x231A && cp <= 0x231B) // Watch, Hourglass
                || (cp >= 0x23E9 && cp <= 0x23F3)
                || (cp >= 0x23F8 && cp <= 0x23FA)
                || (cp >= 0x25FD && cp <= 0x25FE)
                || (cp >= 0x2600 && cp <= 0x26FF) // Misc Symbols (emoji)
                || (cp >= 0x2700 && cp <= 0x27BF) // Dingbats (emoji)
                || cp == 0x2B50 || cp == 0x2B55
                || (cp >= 0x2E80 && cp <= 0x303E) // CJK Radicals & Symbols
                || (cp >= 0x3040 && cp <= 0xA4CF) // Kana, Hangul Compat Jamo, CJK Unified Ideographs
                || (cp >= 0xA960 && cp <= 0xA97F) // Hangul Jamo Extended-A
                || (cp >= 0xAC00 && cp <= 0xD7A3) // Hangul Syllables
                || (cp >= 0xF900 && cp <= 0xFAFF) // CJK Compatibility Ideographs
                || (cp >= 0xFE10 && cp <= 0xFE19) // Vertical Forms
                || (cp >= 0xFE30 && cp <= 0xFE6F) // CJK Compatibility Forms
                || (cp >= 0xFF01 && cp <= 0xFF60) // Fullwidth ASCII & Punctuation
                || (cp >= 0xFFE0 && cp <= 0xFFE6) // Fullwidth Currency/Symbols
                || (cp >= 0x1F1E6 && cp <= 0x1F1FF)
                || (cp >= 0x1F300 && cp <= 0x1F64F)
                || (cp >= 0x1F680 && cp <= 0x1F6FF)
                || (cp >= 0x1F900 && cp <= 0x1F9FF)
                || (cp >= 0x1FA70 && cp <= 0x1FAFF)
                || (cp >= 0x20000 && cp <= 0x2FFFD) // CJK Ext B-F
                || (cp >= 0x30000 && cp <= 0x3FFFD); // CJK Ext G+
    }
}
