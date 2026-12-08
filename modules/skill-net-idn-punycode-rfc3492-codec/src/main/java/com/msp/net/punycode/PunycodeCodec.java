package com.msp.net.punycode;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Pure Java 21 implementation of RFC 3492 Punycode (Bootstring) and IDNA domain label
 * conversion ({@code toAscii} / {@code toUnicode}).
 *
 * <p>Handles BMP and supplementary Unicode code points (Korean, German, Japanese, Arabic,
 * emoji, etc.) without any external dependencies.</p>
 */
public final class PunycodeCodec {

    private static final int BASE = 36;
    private static final int TMIN = 1;
    private static final int TMAX = 26;
    private static final int SKEW = 38;
    private static final int DAMP = 700;
    private static final int INITIAL_BIAS = 72;
    private static final int INITIAL_N = 128;
    private static final char DELIMITER = '-';
    public static final String ACE_PREFIX = "xn--";

    private PunycodeCodec() {
    }

    /**
     * Encodes a single Unicode label into raw RFC 3492 Punycode (without the {@code xn--} prefix).
     *
     * @param unicodeLabel label to encode (must not be null)
     * @return Punycode ASCII representation
     */
    public static String encode(String unicodeLabel) {
        if (unicodeLabel == null) {
            throw new IllegalArgumentException("Input label must not be null");
        }
        int[] codePoints = unicodeLabel.codePoints().toArray();
        StringBuilder output = new StringBuilder(codePoints.length * 2);

        int basicCount = 0;
        for (int cp : codePoints) {
            if (cp < 0x80) {
                output.append((char) cp);
                basicCount++;
            }
        }

        int handled = basicCount;
        if (basicCount > 0 && handled < codePoints.length) {
            output.append(DELIMITER);
        }

        int n = INITIAL_N;
        int delta = 0;
        int bias = INITIAL_BIAS;

        while (handled < codePoints.length) {
            int minCodePoint = Integer.MAX_VALUE;
            for (int cp : codePoints) {
                if (cp >= n && cp < minCodePoint) {
                    minCodePoint = cp;
                }
            }

            if ((minCodePoint - n) > (Integer.MAX_VALUE - delta) / (handled + 1)) {
                throw new IllegalArgumentException("Punycode encoding overflow");
            }
            delta += (minCodePoint - n) * (handled + 1);
            n = minCodePoint;

            for (int cp : codePoints) {
                if (cp < n) {
                    if (++delta < 0) {
                        throw new IllegalArgumentException("Punycode encoding overflow");
                    }
                } else if (cp == n) {
                    int q = delta;
                    for (int k = BASE; ; k += BASE) {
                        int t = threshold(k, bias);
                        if (q < t) {
                            break;
                        }
                        output.append(encodeDigit(t + ((q - t) % (BASE - t))));
                        q = (q - t) / (BASE - t);
                    }
                    output.append(encodeDigit(q));
                    bias = adapt(delta, handled + 1, handled == basicCount);
                    delta = 0;
                    handled++;
                }
            }
            delta++;
            n++;
        }

        return output.toString();
    }

    /**
     * Decodes a single raw RFC 3492 Punycode label (without the {@code xn--} prefix)
     * back into its original Unicode string.
     *
     * @param punycodeLabel ASCII Punycode string
     * @return decoded Unicode string
     * @throws IllegalArgumentException if the input contains invalid Punycode syntax or overflows
     */
    public static String decode(String punycodeLabel) {
        if (punycodeLabel == null) {
            throw new IllegalArgumentException("Input Punycode must not be null");
        }
        int len = punycodeLabel.length();
        int delim = punycodeLabel.lastIndexOf(DELIMITER);

        List<Integer> output = new ArrayList<>(len);
        if (delim >= 0) {
            for (int j = 0; j < delim; j++) {
                char c = punycodeLabel.charAt(j);
                if (c >= 0x80) {
                    throw new IllegalArgumentException("Non-ASCII character in Punycode input: " + punycodeLabel);
                }
                output.add((int) c);
            }
        }

        int n = INITIAL_N;
        int i = 0;
        int bias = INITIAL_BIAS;
        int index = (delim >= 0) ? delim + 1 : 0;

        while (index < len) {
            int oldi = i;
            int w = 1;
            for (int k = BASE; ; k += BASE) {
                if (index >= len) {
                    throw new IllegalArgumentException("Truncated Punycode sequence: " + punycodeLabel);
                }
                int digit = decodeDigit(punycodeLabel.charAt(index++));
                if (digit > (Integer.MAX_VALUE - i) / w) {
                    throw new IllegalArgumentException("Punycode decoding overflow");
                }
                i += digit * w;
                int t = threshold(k, bias);
                if (digit < t) {
                    break;
                }
                if (w > Integer.MAX_VALUE / (BASE - t)) {
                    throw new IllegalArgumentException("Punycode decoding overflow");
                }
                w *= (BASE - t);
            }

            int outSize = output.size() + 1;
            bias = adapt(i - oldi, outSize, oldi == 0);
            if (i / outSize > Integer.MAX_VALUE - n) {
                throw new IllegalArgumentException("Punycode decoding overflow");
            }
            n += i / outSize;
            i %= outSize;

            if (n > Character.MAX_CODE_POINT || (n >= 0xD800 && n <= 0xDFFF)) {
                throw new IllegalArgumentException("Decoded invalid Unicode code point: U+" + Integer.toHexString(n));
            }
            output.add(i, n);
            i++;
        }

        StringBuilder sb = new StringBuilder(output.size());
        for (int cp : output) {
            sb.appendCodePoint(cp);
        }
        return sb.toString();
    }

    /**
     * Converts an internationalized domain name (IDN) into its ASCII Compatible Encoding (ACE)
     * representation (e.g., {@code "한국.kr"} -> {@code "xn--3e0b707e.kr"}).
     *
     * <p>Recognizes standard dot {@code '.'} as well as IDNA full-width label separators
     * ({@code '\u3002'}, {@code '\uFF0E'}, {@code '\uFF61'}).</p>
     */
    public static String toAscii(String domain) {
        if (domain == null || domain.isBlank()) {
            throw new IllegalArgumentException("Domain must not be null or blank");
        }
        String normalized = normalizeSeparators(domain.trim());
        boolean trailingDot = normalized.endsWith(".");
        String body = trailingDot ? normalized.substring(0, normalized.length() - 1) : normalized;
        if (body.isEmpty()) {
            throw new IllegalArgumentException("Domain must not be empty");
        }

        String[] labels = body.split("\\.", -1);
        StringBuilder sb = new StringBuilder(body.length() + 16);
        for (int idx = 0; idx < labels.length; idx++) {
            String label = labels[idx];
            if (label.isEmpty()) {
                throw new IllegalArgumentException("Empty label in domain: " + domain);
            }
            if (idx > 0) {
                sb.append('.');
            }
            if (isAllAscii(label)) {
                sb.append(label.toLowerCase(Locale.ROOT));
            } else {
                String lower = label.toLowerCase(Locale.ROOT);
                String encoded = ACE_PREFIX + encode(lower);
                if (encoded.length() > 63) {
                    throw new IllegalArgumentException("Encoded DNS label exceeds 63 bytes: " + encoded);
                }
                sb.append(encoded);
            }
        }
        if (trailingDot) {
            sb.append('.');
        }
        return sb.toString();
    }

    /**
     * Converts an ASCII/Punycode domain name back into its Unicode IDN form
     * (e.g., {@code "xn--3e0b707e.kr"} -> {@code "한국.kr"}).
     */
    public static String toUnicode(String domain) {
        if (domain == null || domain.isBlank()) {
            throw new IllegalArgumentException("Domain must not be null or blank");
        }
        String normalized = normalizeSeparators(domain.trim());
        boolean trailingDot = normalized.endsWith(".");
        String body = trailingDot ? normalized.substring(0, normalized.length() - 1) : normalized;
        if (body.isEmpty()) {
            throw new IllegalArgumentException("Domain must not be empty");
        }

        String[] labels = body.split("\\.", -1);
        StringBuilder sb = new StringBuilder(body.length());
        for (int idx = 0; idx < labels.length; idx++) {
            String label = labels[idx];
            if (label.isEmpty()) {
                throw new IllegalArgumentException("Empty label in domain: " + domain);
            }
            if (idx > 0) {
                sb.append('.');
            }
            if (label.length() >= 4 && label.regionMatches(true, 0, ACE_PREFIX, 0, 4)) {
                sb.append(decode(label.substring(4)));
            } else {
                sb.append(label);
            }
        }
        if (trailingDot) {
            sb.append('.');
        }
        return sb.toString();
    }

    private static int adapt(int delta, int numPoints, boolean firstTime) {
        delta = firstTime ? (delta / DAMP) : (delta >>> 1);
        delta += delta / numPoints;
        int k = 0;
        while (delta > ((BASE - TMIN) * TMAX) / 2) {
            delta /= (BASE - TMIN);
            k += BASE;
        }
        return k + (((BASE - TMIN + 1) * delta) / (delta + SKEW));
    }

    private static int threshold(int k, int bias) {
        if (k <= bias) {
            return TMIN;
        }
        if (k >= bias + TMAX) {
            return TMAX;
        }
        return k - bias;
    }

    private static char encodeDigit(int d) {
        if (d < 26) {
            return (char) ('a' + d);
        }
        if (d < 36) {
            return (char) ('0' + (d - 26));
        }
        throw new IllegalArgumentException("Invalid Punycode digit value: " + d);
    }

    private static int decodeDigit(char c) {
        if (c >= 'a' && c <= 'z') {
            return c - 'a';
        }
        if (c >= 'A' && c <= 'Z') {
            return c - 'A';
        }
        if (c >= '0' && c <= '9') {
            return c - '0' + 26;
        }
        throw new IllegalArgumentException("Invalid Punycode digit character: '" + c + "'");
    }

    private static boolean isAllAscii(String s) {
        for (int i = 0; i < s.length(); i++) {
            if (s.charAt(i) >= 0x80) {
                return false;
            }
        }
        return true;
    }

    private static String normalizeSeparators(String domain) {
        return domain
                .replace('\u3002', '.')
                .replace('\uFF0E', '.')
                .replace('\uFF61', '.');
    }
}
