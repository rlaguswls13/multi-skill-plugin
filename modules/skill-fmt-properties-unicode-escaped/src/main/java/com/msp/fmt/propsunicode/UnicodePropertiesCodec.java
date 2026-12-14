package com.msp.fmt.propsunicode;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/**
 * Deterministic order-preserving Java .properties encoder/decoder with Unicode hex escaping (Pure Java 21).
 */
public final class UnicodePropertiesCodec {

    private UnicodePropertiesCodec() {
    }

    public static String encode(Map<String, String> entries, boolean escapeNonAscii) {
        Objects.requireNonNull(entries, "entries");
        StringBuilder sb = new StringBuilder();
        for (Map.Entry<String, String> e : entries.entrySet()) {
            sb.append(escapeKey(e.getKey(), escapeNonAscii))
                    .append('=')
                    .append(escapeValue(e.getValue() == null ? "" : e.getValue(), escapeNonAscii))
                    .append('\n');
        }
        return sb.toString();
    }

    public static Map<String, String> decode(String propertiesText) {
        Objects.requireNonNull(propertiesText, "propertiesText");
        Map<String, String> out = new LinkedHashMap<>();
        for (String rawLine : propertiesText.split("\\r?\\n")) {
            String line = rawLine.trim();
            if (line.isEmpty() || line.startsWith("#") || line.startsWith("!")) continue;
            int sep = findSeparator(line);
            String rawKey = sep < 0 ? line : line.substring(0, sep).stripTrailing();
            String rawVal = sep < 0 ? "" : line.substring(sep + 1).stripLeading();
            out.put(unescape(rawKey), unescape(rawVal));
        }
        return out;
    }

    public static String escapeUnicode(String s) {
        return escapeValue(Objects.requireNonNull(s, "s"), true);
    }

    public static String unescape(String s) {
        Objects.requireNonNull(s, "s");
        StringBuilder sb = new StringBuilder(s.length());
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '\\' && i + 1 < s.length()) {
                char next = s.charAt(++i);
                switch (next) {
                    case 'n' -> sb.append('\n');
                    case 'r' -> sb.append('\r');
                    case 't' -> sb.append('\t');
                    case 'f' -> sb.append('\f');
                    case 'u' -> {
                        if (i + 4 >= s.length()) throw new IllegalArgumentException("Incomplete \\u escape");
                        String hex = s.substring(i + 1, i + 5);
                        sb.append((char) Integer.parseInt(hex, 16));
                        i += 4;
                    }
                    default -> sb.append(next);
                }
            } else {
                sb.append(c);
            }
        }
        return sb.toString();
    }

    private static int findSeparator(String line) {
        for (int i = 0; i < line.length(); i++) {
            char c = line.charAt(i);
            if (c == '\\') { i++; continue; }
            if (c == '=' || c == ':') return i;
        }
        return -1;
    }

    private static String escapeKey(String key, boolean escapeNonAscii) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < key.length(); i++) {
            char c = key.charAt(i);
            if (c == '=' || c == ':' || c == ' ') {
                sb.append('\\').append(c);
            } else {
                appendEscapedChar(sb, c, escapeNonAscii);
            }
        }
        return sb.toString();
    }

    private static String escapeValue(String val, boolean escapeNonAscii) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < val.length(); i++) {
            char c = val.charAt(i);
            if (i == 0 && c == ' ') {
                sb.append("\\ ");
            } else {
                appendEscapedChar(sb, c, escapeNonAscii);
            }
        }
        return sb.toString();
    }

    private static void appendEscapedChar(StringBuilder sb, char c, boolean escapeNonAscii) {
        switch (c) {
            case '\\' -> sb.append("\\\\");
            case '\n' -> sb.append("\\n");
            case '\r' -> sb.append("\\r");
            case '\t' -> sb.append("\\t");
            default -> {
                if (escapeNonAscii && (c < 0x20 || c > 0x7E)) {
                    sb.append(String.format("\\u%04x", (int) c));
                } else {
                    sb.append(c);
                }
            }
        }
    }
}
