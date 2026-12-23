package com.msp.sql.compcursor;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Encodes and decodes multi-column keyset pagination cursors in URL-safe Base64
 * and builds SQL row-value tuple comparison predicates.
 */
public final class CompositeKeyCursorCodec {

    private static final Base64.Encoder B64U = Base64.getUrlEncoder().withoutPadding();
    private static final Base64.Decoder B64U_DEC = Base64.getUrlDecoder();

    private CompositeKeyCursorCodec() {
    }

    public static String encode(Map<String, String> keyValues) {
        Objects.requireNonNull(keyValues, "keyValues must not be null");
        if (keyValues.isEmpty()) {
            throw new IllegalArgumentException("keyValues must not be empty");
        }
        StringBuilder sb = new StringBuilder();
        for (var e : keyValues.entrySet()) {
            String k = e.getKey();
            String v = e.getValue() == null ? "" : e.getValue();
            sb.append(k.length()).append(':').append(k).append('=')
                    .append(v.length()).append(':').append(v).append(';');
        }
        return B64U.encodeToString(sb.toString().getBytes(StandardCharsets.UTF_8));
    }

    public static Map<String, String> decode(String cursor) {
        Objects.requireNonNull(cursor, "cursor must not be null");
        String raw = new String(B64U_DEC.decode(cursor), StandardCharsets.UTF_8);
        Map<String, String> map = new LinkedHashMap<>();
        int i = 0;
        while (i < raw.length()) {
            int c1 = raw.indexOf(':', i);
            if (c1 < 0) throw new IllegalArgumentException("Malformed cursor");
            int kLen = Integer.parseInt(raw.substring(i, c1));
            int kStart = c1 + 1;
            String key = raw.substring(kStart, kStart + kLen);
            int eq = kStart + kLen;
            if (eq >= raw.length() || raw.charAt(eq) != '=') throw new IllegalArgumentException("Malformed cursor");
            int c2 = raw.indexOf(':', eq + 1);
            if (c2 < 0) throw new IllegalArgumentException("Malformed cursor");
            int vLen = Integer.parseInt(raw.substring(eq + 1, c2));
            int vStart = c2 + 1;
            String val = raw.substring(vStart, vStart + vLen);
            int semi = vStart + vLen;
            if (semi >= raw.length() || raw.charAt(semi) != ';') throw new IllegalArgumentException("Malformed cursor");
            map.put(key, val);
            i = semi + 1;
        }
        return Map.copyOf(map);
    }

    public static String buildTupleComparisonSql(List<String> columns, boolean descending) {
        if (columns == null || columns.isEmpty()) {
            throw new IllegalArgumentException("columns must not be empty");
        }
        for (String col : columns) {
            if (!col.matches("[A-Za-z_][A-Za-z0-9_.]*")) {
                throw new IllegalArgumentException("Invalid SQL column identifier: " + col);
            }
        }
        String op = descending ? "<" : ">";
        String placeholders = String.join(", ", columns.stream().map(c -> "?").toList());
        return "(" + String.join(", ", columns) + ") " + op + " (" + placeholders + ")";
    }
}
