package com.msp.http.uritemplate;

import java.nio.charset.StandardCharsets;
import java.util.Collection;
import java.util.Map;
import java.util.Objects;

/**
 * Pure Java 21 RFC 6570 URI Template Expander supporting simple {@code {var}}, reserved {@code {+var}},
 * fragment {@code {#var}}, path segment {@code {/var}}, query {@code {?var}}, continuation {@code {&var}},
 * prefix modifiers ({@code :max}), and explode ({@code *}).
 */
public final class UriTemplateExpander {

    private UriTemplateExpander() {}

    public static String expand(String template, Map<String, Object> variables) {
        Objects.requireNonNull(template, "template");
        Objects.requireNonNull(variables, "variables");
        StringBuilder out = new StringBuilder();
        int i = 0;
        while (i < template.length()) {
            char c = template.charAt(i);
            if (c == '{') {
                int end = template.indexOf('}', i + 1);
                if (end < 0) throw new IllegalArgumentException("Unclosed '{' at index " + i);
                String expr = template.substring(i + 1, end);
                out.append(expandExpression(expr, variables));
                i = end + 1;
            } else {
                out.append(c);
                i++;
            }
        }
        return out.toString();
    }

    private static String expandExpression(String expr, Map<String, Object> vars) {
        if (expr.isEmpty()) return "";
        char op = expr.charAt(0);
        String prefix = "";
        String sep = ",";
        boolean named = false;
        boolean allowReserved = false;
        String varList = expr;

        switch (op) {
            case '+' -> { allowReserved = true; varList = expr.substring(1); }
            case '#' -> { prefix = "#"; allowReserved = true; varList = expr.substring(1); }
            case '.' -> { prefix = "."; sep = "."; varList = expr.substring(1); }
            case '/' -> { prefix = "/"; sep = "/"; varList = expr.substring(1); }
            case ';' -> { prefix = ";"; sep = ";"; named = true; varList = expr.substring(1); }
            case '?' -> { prefix = "?"; sep = "&"; named = true; varList = expr.substring(1); }
            case '&' -> { prefix = "&"; sep = "&"; named = true; varList = expr.substring(1); }
            default -> { /* simple */ }
        }

        StringBuilder sb = new StringBuilder();
        boolean first = true;
        for (String spec : varList.split(",")) {
            boolean explode = spec.endsWith("*");
            String clean = explode ? spec.substring(0, spec.length() - 1) : spec;
            int maxLen = -1;
            int colon = clean.indexOf(':');
            if (colon >= 0) {
                maxLen = Integer.parseInt(clean.substring(colon + 1));
                clean = clean.substring(0, colon);
            }
            Object val = vars.get(clean);
            if (val == null) continue;

            if (val instanceof Collection<?> col) {
                if (col.isEmpty()) continue;
                if (explode) {
                    for (Object item : col) {
                        if (item == null) continue;
                        sb.append(first ? prefix : sep);
                        first = false;
                        if (named) sb.append(clean).append('=');
                        sb.append(encode(String.valueOf(item), allowReserved));
                    }
                } else {
                    sb.append(first ? prefix : sep);
                    first = false;
                    if (named) sb.append(clean).append('=');
                    boolean firstItem = true;
                    for (Object item : col) {
                        if (item == null) continue;
                        if (!firstItem) sb.append(',');
                        firstItem = false;
                        sb.append(encode(String.valueOf(item), allowReserved));
                    }
                }
            } else {
                String str = String.valueOf(val);
                if (maxLen > 0 && str.length() > maxLen) str = str.substring(0, maxLen);
                sb.append(first ? prefix : sep);
                first = false;
                if (named) sb.append(clean).append('=');
                sb.append(encode(str, allowReserved));
            }
        }
        return sb.toString();
    }

    private static String encode(String value, boolean allowReserved) {
        byte[] bytes = value.getBytes(StandardCharsets.UTF_8);
        StringBuilder sb = new StringBuilder(bytes.length);
        for (byte b : bytes) {
            int c = b & 0xff;
            if (isUnreserved(c) || (allowReserved && isReserved(c))) {
                sb.append((char) c);
            } else {
                sb.append('%')
                  .append(Character.toUpperCase(Character.forDigit((c >> 4) & 0xF, 16)))
                  .append(Character.toUpperCase(Character.forDigit(c & 0xF, 16)));
            }
        }
        return sb.toString();
    }

    private static boolean isUnreserved(int c) {
        return (c >= 'A' && c <= 'Z') || (c >= 'a' && c <= 'z') || (c >= '0' && c <= '9')
                || c == '-' || c == '.' || c == '_' || c == '~';
    }

    private static boolean isReserved(int c) {
        return ":/?#[]@!$&'()*+,;=".indexOf(c) >= 0;
    }
}
