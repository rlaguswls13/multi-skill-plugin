package com.msp.fmt.jcs;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

/**
 * Pure Java 21 implementation of RFC 8785 JSON Canonicalization Scheme (JCS).
 * <p>
 * Guarantees deterministic byte-for-byte JSON output suitable for cryptographic signing and hashing:
 * <ul>
 *   <li>Object member keys sorted lexicographically by UTF-16 code units (RFC 8785 Section 3.2.3).</li>
 *   <li>No insignificant whitespace.</li>
 *   <li>Canonical string escaping with lowercase hex escapes for control characters and verbatim UTF-8 otherwise.</li>
 *   <li>ECMAScript {@code Number::toString} formatting for IEEE 754 binary64 numbers, with {@code -0.0} normalized to {@code 0}.</li>
 * </ul>
 */
public final class JcsCanonicalizer {

    private static final long MAX_SAFE_INTEGER = 9_007_199_254_740_991L;
    private static final long MIN_SAFE_INTEGER = -9_007_199_254_740_991L;

    private JcsCanonicalizer() {
    }

    public static String canonicalize(Object value) {
        StringBuilder sb = new StringBuilder();
        writeValue(sb, value);
        return sb.toString();
    }

    public static byte[] canonicalizeUtf8(Object value) {
        return canonicalize(value).getBytes(StandardCharsets.UTF_8);
    }

    private static void writeValue(StringBuilder sb, Object value) {
        if (value == null) {
            sb.append("null");
        } else if (value instanceof Boolean b) {
            sb.append(b ? "true" : "false");
        } else if (value instanceof String s) {
            writeString(sb, s);
        } else if (value instanceof Number n) {
            writeNumber(sb, n);
        } else if (value instanceof Map<?, ?> map) {
            writeObject(sb, map);
        } else if (value instanceof List<?> list) {
            writeArray(sb, list);
        } else {
            throw new IllegalArgumentException("Unsupported JSON value type for JCS: " + value.getClass().getName());
        }
    }

    private static void writeObject(StringBuilder sb, Map<?, ?> map) {
        List<Map.Entry<String, Object>> entries = new ArrayList<>(map.size());
        for (Map.Entry<?, ?> entry : map.entrySet()) {
            if (!(entry.getKey() instanceof String key)) {
                throw new IllegalArgumentException("JCS object keys must be strings, found: " + entry.getKey());
            }
            entries.add(new java.util.AbstractMap.SimpleImmutableEntry<>(key, entry.getValue()));
        }
        // Java String::compareTo compares UTF-16 code units directly, matching RFC 8785 Section 3.2.3.
        entries.sort(Comparator.comparing(Map.Entry::getKey));

        sb.append('{');
        for (int i = 0; i < entries.size(); i++) {
            if (i > 0) {
                sb.append(',');
            }
            writeString(sb, entries.get(i).getKey());
            sb.append(':');
            writeValue(sb, entries.get(i).getValue());
        }
        sb.append('}');
    }

    private static void writeArray(StringBuilder sb, List<?> list) {
        sb.append('[');
        for (int i = 0; i < list.size(); i++) {
            if (i > 0) {
                sb.append(',');
            }
            writeValue(sb, list.get(i));
        }
        sb.append(']');
    }

    private static void writeString(StringBuilder sb, String s) {
        sb.append('"');
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case '\b' -> sb.append("\\b");
                case '\t' -> sb.append("\\t");
                case '\n' -> sb.append("\\n");
                case '\f' -> sb.append("\\f");
                case '\r' -> sb.append("\\r");
                case '"' -> sb.append("\\\"");
                case '\\' -> sb.append("\\\\");
                default -> {
                    if (c < 0x20) {
                        sb.append(String.format("\\u%04x", (int) c));
                    } else {
                        sb.append(c);
                    }
                }
            }
        }
        sb.append('"');
    }

    private static void writeNumber(StringBuilder sb, Number number) {
        if (number instanceof Integer || number instanceof Short || number instanceof Byte) {
            sb.append(number.longValue());
            return;
        }
        if (number instanceof Long l) {
            long v = l;
            if (v >= MIN_SAFE_INTEGER && v <= MAX_SAFE_INTEGER) {
                sb.append(v);
            } else {
                sb.append(formatEcmaDouble((double) v));
            }
            return;
        }
        if (number instanceof BigInteger bi) {
            sb.append(formatEcmaDouble(bi.doubleValue()));
            return;
        }
        if (number instanceof BigDecimal bd) {
            sb.append(formatEcmaDouble(bd.doubleValue()));
            return;
        }
        sb.append(formatEcmaDouble(number.doubleValue()));
    }

    /**
     * Formats an IEEE 754 binary64 value according to ECMAScript {@code Number::toString(m, 10)}
     * as mandated by RFC 8785 Section 3.2.2.3.
     */
    static String formatEcmaDouble(double value) {
        if (Double.isNaN(value) || Double.isInfinite(value)) {
            throw new IllegalArgumentException("JCS does not allow NaN or Infinity: " + value);
        }
        if (value == 0.0) {
            return "0"; // normalizes -0.0 to "0"
        }
        StringBuilder out = new StringBuilder();
        double abs = value;
        if (value < 0.0) {
            out.append('-');
            abs = -value;
        }

        // Java 21 Double.toString implements the shortest round-trip decimal representation.
        BigDecimal bd = new BigDecimal(Double.toString(abs)).stripTrailingZeros();
        String digits = bd.unscaledValue().toString();
        int k = digits.length();
        // v = unscaled * 10^(-scale) = (digits * 10^(-k)) * 10^n => n = k - scale
        int n = k - bd.scale();

        if (k <= n && n <= 21) {
            out.append(digits);
            for (int i = 0; i < n - k; i++) {
                out.append('0');
            }
        } else if (0 < n && n <= 21) {
            out.append(digits, 0, n).append('.').append(digits, n, k);
        } else if (-6 < n && n <= 0) {
            out.append("0.");
            for (int i = 0; i < -n; i++) {
                out.append('0');
            }
            out.append(digits);
        } else {
            if (k == 1) {
                out.append(digits);
            } else {
                out.append(digits.charAt(0)).append('.').append(digits, 1, k);
            }
            int exp = n - 1;
            out.append('e').append(exp >= 0 ? '+' : '-').append(Math.abs(exp));
        }
        return out.toString();
    }
}
