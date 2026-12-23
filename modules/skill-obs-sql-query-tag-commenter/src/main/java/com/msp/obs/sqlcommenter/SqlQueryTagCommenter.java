package com.msp.obs.sqlcommenter;

import java.net.URLDecoder;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;

/**
 * SQLCommenter standard SQL trace/service/route/action comment tagger and parser.
 */
public final class SqlQueryTagCommenter {

    private SqlQueryTagCommenter() {
    }

    public static String annotate(String sql, Map<String, String> tags) {
        Objects.requireNonNull(sql, "sql must not be null");
        if (tags == null || tags.isEmpty()) return sql;
        TreeMap<String, String> sorted = new TreeMap<>(tags);
        StringBuilder comment = new StringBuilder("/*");
        boolean first = true;
        for (var e : sorted.entrySet()) {
            if (e.getKey() == null || e.getValue() == null) continue;
            if (!first) comment.append(',');
            first = false;
            comment.append(urlEncode(e.getKey())).append("='").append(urlEncode(e.getValue())).append('\'');
        }
        comment.append("*/");
        if (first) return sql;
        String trimmed = sql.trim();
        if (trimmed.endsWith(";")) {
            return trimmed.substring(0, trimmed.length() - 1) + " " + comment + ";";
        }
        return trimmed + " " + comment;
    }

    public static Map<String, String> parseComment(String annotatedSql) {
        Objects.requireNonNull(annotatedSql, "annotatedSql must not be null");
        int start = annotatedSql.lastIndexOf("/*");
        int end = annotatedSql.lastIndexOf("*/");
        if (start < 0 || end <= start + 2) return Map.of();
        String body = annotatedSql.substring(start + 2, end).trim();
        Map<String, String> out = new LinkedHashMap<>();
        for (String pair : body.split(",")) {
            int eq = pair.indexOf('=');
            if (eq <= 0) continue;
            String k = urlDecode(pair.substring(0, eq).trim());
            String v = pair.substring(eq + 1).trim();
            if (v.startsWith("'") && v.endsWith("'") && v.length() >= 2) {
                v = v.substring(1, v.length() - 1);
            }
            out.put(k, urlDecode(v));
        }
        return Collections.unmodifiableMap(out);
    }

    private static String urlEncode(String s) {
        return URLEncoder.encode(s, StandardCharsets.UTF_8).replace("+", "%20");
    }

    private static String urlDecode(String s) {
        return URLDecoder.decode(s, StandardCharsets.UTF_8);
    }
}
